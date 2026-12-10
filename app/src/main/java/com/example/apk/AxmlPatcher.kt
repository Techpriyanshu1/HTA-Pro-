package com.example.apk

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object AxmlPatcher {

    fun patchManifest(
        axmlBytes: ByteArray,
        replacements: Map<String, String>,
        newVersionCode: Int
    ): ByteArray {
        val buf = ByteBuffer.wrap(axmlBytes).order(ByteOrder.LITTLE_ENDIAN)
        val fileType = buf.getShort(0).toInt() and 0xFFFF
        val fileHeaderSize = buf.getShort(2).toInt() and 0xFFFF
        require(fileType == 0x0003) { "Invalid AXML header type: $fileType" }

        val spOffset = fileHeaderSize
        val spType = buf.getShort(spOffset).toInt() and 0xFFFF
        val spHeaderSize = buf.getShort(spOffset + 2).toInt() and 0xFFFF
        val spChunkSize = buf.getInt(spOffset + 4)
        require(spType == 0x0001) { "Expected StringPool chunk at $spOffset" }

        val stringCount = buf.getInt(spOffset + 8)
        val styleCount = buf.getInt(spOffset + 12)
        val flags = buf.getInt(spOffset + 16)
        val stringsStart = buf.getInt(spOffset + 20)
        val stylesStart = buf.getInt(spOffset + 24)
        val isUtf8 = (flags and 0x100) != 0

        val decodedStrings = ArrayList<String>(stringCount)
        val strDataBase = spOffset + stringsStart
        for (i in 0 until stringCount) {
            val entryOff = buf.getInt(spOffset + spHeaderSize + i * 4)
            var pos = strDataBase + entryOff
            val str = if (isUtf8) {
                if ((axmlBytes[pos].toInt() and 0x80) != 0) pos += 2 else pos += 1
                val len = if ((axmlBytes[pos].toInt() and 0x80) != 0) {
                    val hi = axmlBytes[pos].toInt() and 0x7F
                    val lo = axmlBytes[pos + 1].toInt() and 0xFF
                    pos += 2
                    (hi shl 8) or lo
                } else {
                    val l = axmlBytes[pos].toInt() and 0x7F
                    pos += 1
                    l
                }
                String(axmlBytes, pos, len, Charsets.UTF_8)
            } else {
                var len = buf.getShort(pos).toInt() and 0xFFFF
                pos += 2
                if ((len and 0x8000) != 0) {
                    val low = buf.getShort(pos).toInt() and 0xFFFF
                    pos += 2
                    len = ((len and 0x7FFF) shl 16) or low
                }
                String(axmlBytes, pos, len * 2, Charsets.UTF_16LE)
            }
            decodedStrings.add(replacements[str] ?: str)
        }

        // Re-encode string pool in UTF-16LE (or UTF-8 preserving flag)
        val encodedPool = ByteArrayOutputStream()
        val newOffsets = IntArray(stringCount)
        for (i in 0 until stringCount) {
            newOffsets[i] = encodedPool.size()
            val s = decodedStrings[i]
            if (isUtf8) {
                val utf16Len = s.length
                val utf8Bytes = s.toByteArray(Charsets.UTF_8)
                writeLen8(encodedPool, utf16Len)
                writeLen8(encodedPool, utf8Bytes.size)
                encodedPool.write(utf8Bytes)
                encodedPool.write(0)
            } else {
                val utf16Bytes = s.toByteArray(Charsets.UTF_16LE)
                val charCount = utf16Bytes.size / 2
                if (charCount > 0x7FFF) {
                    val hi = ((charCount shr 16) and 0x7FFF) or 0x8000
                    val lo = charCount and 0xFFFF
                    writeShortLE(encodedPool, hi)
                    writeShortLE(encodedPool, lo)
                } else {
                    writeShortLE(encodedPool, charCount)
                }
                encodedPool.write(utf16Bytes)
                encodedPool.write(0)
                encodedPool.write(0)
            }
        }
        while ((encodedPool.size() % 4) != 0) encodedPool.write(0)

        val styleOffsetsBytes = if (styleCount > 0) {
            axmlBytes.copyOfRange(spOffset + spHeaderSize + stringCount * 4, spOffset + spHeaderSize + (stringCount + styleCount) * 4)
        } else ByteArray(0)

        val styleDataBytes = if (styleCount > 0 && stylesStart > 0) {
            axmlBytes.copyOfRange(spOffset + stylesStart, spOffset + spChunkSize)
        } else ByteArray(0)

        val newStringsStart = spHeaderSize + (stringCount + styleCount) * 4
        val newStylesStart = if (styleCount > 0 && stylesStart > 0) newStringsStart + encodedPool.size() else 0
        val newSpChunkSize = newStringsStart + encodedPool.size() + styleDataBytes.size

        val restOfXml = axmlBytes.copyOfRange(spOffset + spChunkSize, axmlBytes.size)
        patchVersionCodeInXmlChunks(restOfXml, decodedStrings, newVersionCode)

        val newFileSize = fileHeaderSize + newSpChunkSize + restOfXml.size
        val out = ByteBuffer.allocate(newFileSize).order(ByteOrder.LITTLE_ENDIAN)

        // File header
        out.putShort(0x0003)
        out.putShort(fileHeaderSize.toShort())
        out.putInt(newFileSize)

        // StringPool header
        out.putShort(0x0001)
        out.putShort(spHeaderSize.toShort())
        out.putInt(newSpChunkSize)
        out.putInt(stringCount)
        out.putInt(styleCount)
        out.putInt(flags)
        out.putInt(newStringsStart)
        out.putInt(newStylesStart)
        newOffsets.forEach { out.putInt(it) }
        out.put(styleOffsetsBytes)
        out.put(encodedPool.toByteArray())
        out.put(styleDataBytes)
        out.put(restOfXml)

        return out.array()
    }

    private fun patchVersionCodeInXmlChunks(xmlChunks: ByteArray, strings: List<String>, versionCode: Int) {
        val buf = ByteBuffer.wrap(xmlChunks).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 0
        while (pos + 8 <= xmlChunks.size) {
            val type = buf.getShort(pos).toInt() and 0xFFFF
            val headerSize = buf.getShort(pos + 2).toInt() and 0xFFFF
            val chunkSize = buf.getInt(pos + 4)
            if (chunkSize <= 0 || pos + chunkSize > xmlChunks.size) break

            if (type == 0x0102 && pos + headerSize + 20 <= xmlChunks.size) {
                val attrExtOff = pos + headerSize
                val attrStart = buf.getShort(attrExtOff + 8).toInt() and 0xFFFF
                val attrSize = buf.getShort(attrExtOff + 10).toInt() and 0xFFFF
                val attrCount = buf.getShort(attrExtOff + 12).toInt() and 0xFFFF
                val attrsBase = attrExtOff + attrStart
                for (i in 0 until attrCount) {
                    val aOff = attrsBase + i * attrSize
                    if (aOff + 20 > pos + chunkSize) break
                    val nameIdx = buf.getInt(aOff + 4)
                    val dataType = xmlChunks[aOff + 15].toInt() and 0xFF
                    if (nameIdx in strings.indices && strings[nameIdx] == "versionCode" && (dataType == 0x10 || dataType == 0x11)) {
                        buf.putInt(aOff + 16, versionCode)
                    }
                }
            }
            pos += chunkSize
        }
    }

    fun patchResourcesArscPackageName(arscBytes: ByteArray, oldPackage: String, newPackage: String): ByteArray {
        val copy = arscBytes.copyOf()
        val needle = oldPackage.toByteArray(Charsets.UTF_16LE)
        val idx = indexOfBytes(copy, needle)
        if (idx >= 0 && idx + 256 <= copy.size) {
            for (i in 0 until 256) copy[idx + i] = 0
            val replacement = newPackage.take(127).toByteArray(Charsets.UTF_16LE)
            System.arraycopy(replacement, 0, copy, idx, replacement.size)
        }
        return copy
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
        outer@ for (i in 0..(haystack.size - needle.size)) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun writeShortLE(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    private fun writeLen8(out: ByteArrayOutputStream, len: Int) {
        if (len > 0x7F) {
            out.write(((len ushr 8) and 0x7F) or 0x80)
            out.write(len and 0xFF)
        } else {
            out.write(len and 0x7F)
        }
    }
}
