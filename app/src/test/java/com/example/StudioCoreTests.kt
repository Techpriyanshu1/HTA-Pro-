package com.example

import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import com.example.apk.AxmlPatcher
import com.example.data.local.TemplateCatalog
import com.example.model.PackageValidator
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FilterOutputStream
import java.io.OutputStream
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.Security
import java.util.Date
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class StudioCoreTests {

    @Test
    fun `package validator suggests valid package and rejects invalid names`() {
        val suggested = PackageValidator.suggestPackageName("My Cool App!", "Priyanshu")
        assertEquals("com.priyanshu.mycoolapp", suggested)
        assertTrue(PackageValidator.isValidPackageName(suggested))
        assertFalse(PackageValidator.isValidPackageName("invalid_single_segment"))
        assertFalse(PackageValidator.isValidPackageName("com.class.app"))
        assertTrue(PackageValidator.isValidVersionCode("12"))
        assertFalse(PackageValidator.isValidVersionCode("0"))
    }

    @Test
    fun `url validator accepts https and blocks metadata ssrf`() {
        assertTrue(PackageValidator.isSafeExternalUrl("https://example.com/app"))
        assertFalse(PackageValidator.isSafeExternalUrl("http://169.254.169.254/latest/meta-data"))
        assertFalse(PackageValidator.isValidHttpUrl("javascript:alert(1)"))
    }

    @Test
    fun `template catalog provides all 12 documented window FreeApp bridge APIs`() {
        assertEquals(12, TemplateCatalog.freeAppDocs.size)
        assertTrue(TemplateCatalog.freeAppDocs.any { it.signature.contains("vibrate") })
        assertTrue(TemplateCatalog.freeAppDocs.any { it.signature.contains("authenticateBiometric") })
        assertTrue(TemplateCatalog.freeAppDocs.any { it.signature.contains("getNfcStatus") })
        assertTrue(TemplateCatalog.templates.size >= 4)
    }

    @Test
    fun `end to end axml patch and apksig produces verified signed apk`() {
        val baseApk = File("src/main/assets/template/base_wrapper.apk")
        assertTrue("base_wrapper.apk must exist", baseApk.exists())

        val unsignedApk = File.createTempFile("unsigned_", ".apk")
        val signedApk = File("/tmp/htapro_test_verified.apk")
        signedApk.delete()

        class CountingOut(private val delegate: OutputStream) : FilterOutputStream(delegate) {
            var count: Long = 0L
                private set
            override fun write(b: Int) { delegate.write(b); count++ }
            override fun write(b: ByteArray, off: Int, len: Int) { delegate.write(b, off, len); count += len }
        }
        val countingOut = CountingOut(unsignedApk.outputStream().buffered())

        baseApk.inputStream().buffered().use { rawIn ->
            ZipInputStream(rawIn).use { zis ->
                ZipOutputStream(countingOut).use { zos ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val name = entry.name
                        if (!name.startsWith("META-INF/")) {
                            val raw = zis.readBytes()
                            val outBytes = when (name) {
                                "AndroidManifest.xml" -> AxmlPatcher.patchManifest(
                                    raw,
                                    mapOf(
                                        "com.htapro.pkgplaceholder" to "com.test.verifiedapp",
                                        "HTA_TEMPLATE_APP" to "Verified Test App",
                                        "1.0.0" to "2.1.0"
                                    ),
                                    7
                                )
                                "resources.arsc" -> AxmlPatcher.patchResourcesArscPackageName(
                                    raw,
                                    "com.htapro.pkgplaceholder",
                                    "com.test.verifiedapp"
                                )
                                else -> raw
                            }
                            if (name == "resources.arsc") {
                                zos.flush()
                                val hdr = 30L + name.toByteArray().size
                                val pad = ((4L - ((countingOut.count + hdr) % 4L)) % 4L).toInt()
                                val crc = CRC32().apply { update(outBytes) }.value
                                val ze = ZipEntry(name).apply {
                                    method = ZipEntry.STORED
                                    size = outBytes.size.toLong()
                                    compressedSize = outBytes.size.toLong()
                                    this.crc = crc
                                    if (pad > 0) extra = ByteArray(pad)
                                }
                                zos.putNextEntry(ze)
                                zos.write(outBytes)
                                zos.closeEntry()
                            } else {
                                zos.putNextEntry(ZipEntry(name))
                                zos.write(outBytes)
                                zos.closeEntry()
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
        }

        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(BouncyCastleProvider())
        }
        val kpg = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val kp = kpg.generateKeyPair()
        val now = System.currentTimeMillis()
        val subject = X500Name("CN=HTA Pro Test, O=AppForge, C=US")
        val cert = JcaX509CertificateConverter().getCertificate(
            JcaX509v3CertificateBuilder(
                subject, BigInteger.valueOf(now), Date(now - 60000), Date(now + 86400_000L * 365),
                subject, kp.public
            ).build(JcaContentSignerBuilder("SHA256withRSA").build(kp.private))
        )

        val signerConfig = ApkSigner.SignerConfig.Builder("test", kp.private, listOf(cert)).build()
        ApkSigner.Builder(listOf(signerConfig))
            .setInputApk(unsignedApk)
            .setOutputApk(signedApk)
            .setMinSdkVersion(24)
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .build()
            .sign()

        val verified = ApkVerifier.Builder(signedApk).setMinCheckedPlatformVersion(24).build().verify()
        assertTrue("Generated APK must pass ApkVerifier", verified.isVerified)
        assertTrue(verified.isVerifiedUsingV2Scheme)
        assertTrue(verified.isVerifiedUsingV3Scheme)

        ZipFile(signedApk).use { zf ->
            assertTrue(zf.getEntry("classes.dex") != null)
            assertTrue(zf.getEntry("AndroidManifest.xml") != null)
            assertTrue(zf.getEntry("resources.arsc") != null)
        }
        unsignedApk.delete()
        signedApk.delete()
    }
}
