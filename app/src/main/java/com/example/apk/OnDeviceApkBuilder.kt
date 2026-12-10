package com.example.apk

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import com.example.model.IconShape
import com.example.model.ProjectConfig
import com.example.model.SourceType
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Security
import java.security.cert.X509Certificate
import java.util.Date
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class LocalApkBuildResult(
    val apkFile: File,
    val logs: List<String>,
    val signingSummary: String,
    val durationMs: Long
)

object OnDeviceApkBuilder {

    private const val TEMPLATE_ASSET = "template/base_wrapper.apk"
    private const val TEMPLATE_PKG = "com.htapro.pkgplaceholder"
    private const val TEMPLATE_LABEL = "HTA_TEMPLATE_APP"
    private const val TEMPLATE_VERSION = "1.0.0"

    init {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(BouncyCastleProvider())
        }
    }

    fun buildSignedApk(
        context: Context,
        config: ProjectConfig,
        onLog: (String) -> Unit
    ): LocalApkBuildResult {
        val start = System.currentTimeMillis()
        val logs = mutableListOf<String>()
        fun log(msg: String) {
            logs.add(msg)
            onLog(msg)
        }

        log("[1/6] Loading pre-compiled WebView wrapper base APK...")
        val tempDir = File(context.cacheDir, "apk_build_${config.id}").apply {
            deleteRecursively()
            mkdirs()
        }
        val unsignedApk = File(tempDir, "unsigned.apk")
        val buildsDir = File(context.filesDir, "builds").apply { mkdirs() }
        val safeSlug = config.appName.lowercase().replace(Regex("[^a-z0-9]"), "_").ifBlank { "htapro_app" }
        val signedApk = File(buildsDir, "${safeSlug}-v${config.versionName}.apk")

        // Pre-render launcher icons for all densities
        log("[2/6] Rendering custom adaptive mipmap launcher PNGs...")
        val iconDensityMap = mapOf(
            "res/mipmap-mdpi-v4/ic_launcher.png" to renderIconPng(context, config, 48, round = false),
            "res/mipmap-mdpi-v4/ic_launcher_round.png" to renderIconPng(context, config, 48, round = true),
            "res/mipmap-hdpi-v4/ic_launcher.png" to renderIconPng(context, config, 72, round = false),
            "res/mipmap-hdpi-v4/ic_launcher_round.png" to renderIconPng(context, config, 72, round = true),
            "res/mipmap-xhdpi-v4/ic_launcher.png" to renderIconPng(context, config, 96, round = false),
            "res/mipmap-xhdpi-v4/ic_launcher_round.png" to renderIconPng(context, config, 96, round = true),
            "res/mipmap-xxhdpi-v4/ic_launcher.png" to renderIconPng(context, config, 144, round = false),
            "res/mipmap-xxhdpi-v4/ic_launcher_round.png" to renderIconPng(context, config, 144, round = true),
            "res/mipmap-xxxhdpi-v4/ic_launcher.png" to renderIconPng(context, config, 192, round = false),
            "res/mipmap-xxxhdpi-v4/ic_launcher_round.png" to renderIconPng(context, config, 192, round = true)
        )

        log("[3/6] Patching binary AndroidManifest.xml & resources.arsc...")
        class CountingOut(private val delegate: java.io.OutputStream) : java.io.FilterOutputStream(delegate) {
            var count: Long = 0L
                private set
            override fun write(b: Int) { delegate.write(b); count++ }
            override fun write(b: ByteArray, off: Int, len: Int) { delegate.write(b, off, len); count += len }
        }
        val countingOut = CountingOut(unsignedApk.outputStream().buffered())

        context.assets.open(TEMPLATE_ASSET).use { templateStream ->
            ZipInputStream(templateStream.buffered()).use { zis ->
                ZipOutputStream(countingOut).use { zos ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val name = entry.name
                        if (name.startsWith("META-INF/")) {
                            zis.closeEntry()
                            entry = zis.nextEntry
                            continue
                        }
                        if (name == "assets/app_config.json" || name.startsWith("assets/www/")) {
                            zis.closeEntry()
                            entry = zis.nextEntry
                            continue
                        }

                        val rawBytes = zis.readBytes()
                        val outBytes = when {
                            name == "AndroidManifest.xml" -> AxmlPatcher.patchManifest(
                                axmlBytes = rawBytes,
                                replacements = mapOf(
                                    TEMPLATE_PKG to config.packageName,
                                    TEMPLATE_LABEL to config.appName,
                                    TEMPLATE_VERSION to config.versionName
                                ),
                                newVersionCode = config.versionCode
                            )
                            name == "resources.arsc" -> AxmlPatcher.patchResourcesArscPackageName(
                                arscBytes = rawBytes,
                                oldPackage = TEMPLATE_PKG,
                                newPackage = config.packageName
                            )
                            iconDensityMap.containsKey(name) -> iconDensityMap.getValue(name)
                            else -> rawBytes
                        }

                        if (name == "resources.arsc") {
                            zos.flush()
                            val headerWithoutExtra = 30L + name.toByteArray(Charsets.UTF_8).size
                            val pad = ((4L - ((countingOut.count + headerWithoutExtra) % 4L)) % 4L).toInt()
                            val crc = CRC32().apply { update(outBytes) }.value
                            val storedEntry = ZipEntry(name).apply {
                                method = ZipEntry.STORED
                                size = outBytes.size.toLong()
                                compressedSize = outBytes.size.toLong()
                                this.crc = crc
                                if (pad > 0) extra = ByteArray(pad)
                            }
                            zos.putNextEntry(storedEntry)
                            zos.write(outBytes)
                            zos.closeEntry()
                        } else {
                            val ze = ZipEntry(name)
                            zos.putNextEntry(ze)
                            zos.write(outBytes)
                            zos.closeEntry()
                        }

                        zis.closeEntry()
                        entry = zis.nextEntry
                    }

                    log("[4/6] Embedding web assets & app_config.json...")
                    val configBytes = buildEmbeddedAppConfig(config).toByteArray(Charsets.UTF_8)
                    zos.putNextEntry(ZipEntry("assets/app_config.json"))
                    zos.write(configBytes)
                    zos.closeEntry()

                    embedWebAssets(context, config, zos, ::log)
                }
            }
        }

        log("[5/6] Generating/loading app RSA-2048 signing keystore (${config.signingConfig.keyAlias})...")
        val (privateKey, cert) = loadOrCreateKeyPair(context, config)

        log("[6/6] Signing APK with v1 + v2 + v3 APK Signature Scheme (apksig)...")
        val signerConfig = ApkSigner.SignerConfig.Builder(
            config.signingConfig.keyAlias.ifBlank { "htapro_release" },
            privateKey,
            listOf(cert)
        ).build()

        ApkSigner.Builder(listOf(signerConfig))
            .setInputApk(unsignedApk)
            .setOutputApk(signedApk)
            .setMinSdkVersion(24)
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .setCreatedBy("HTA Pro AppForge Studio")
            .build()
            .sign()

        val verifyResult = ApkVerifier.Builder(signedApk).setMinCheckedPlatformVersion(24).build().verify()
        if (!verifyResult.isVerified) {
            val errs = verifyResult.errors.joinToString("; ") { it.toString() }
            error("APK signature verification failed: $errs")
        }

        tempDir.deleteRecursively()
        val duration = System.currentTimeMillis() - start
        val summary = "RSA-2048 v1+v2+v3 Verified (${config.signingConfig.keyAlias})"
        log("[DONE] Built & verified ${signedApk.name} (${signedApk.length() / 1024} KB) in ${duration}ms")

        return LocalApkBuildResult(
            apkFile = signedApk,
            logs = logs,
            signingSummary = summary,
            durationMs = duration
        )
    }

    private fun embedWebAssets(
        context: Context,
        config: ProjectConfig,
        zos: ZipOutputStream,
        log: (String) -> Unit
    ) {
        if (config.sourceType == SourceType.ZIP_ARCHIVE || config.sourceType == SourceType.HTML_FILES) {
            val webDir = File(context.filesDir, "projects/${config.id}/web")
            if (webDir.exists()) {
                var count = 0
                webDir.walkTopDown().filter { it.isFile }.forEach { file ->
                    val rel = file.relativeTo(webDir).path.replace('\\', '/')
                    zos.putNextEntry(ZipEntry("assets/www/$rel"))
                    zos.write(file.readBytes())
                    zos.closeEntry()
                    count++
                }
                log("Embedded $count asset files into assets/www/")
                return
            }
        }

        val combinedHtml = """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>${config.appName}</title>
  <style>${config.cssCode}</style>
</head>
<body>
${extractBody(config.htmlCode)}
<script>${config.jsCode}</script>
</body>
</html>"""
        zos.putNextEntry(ZipEntry("assets/www/index.html"))
        zos.write(combinedHtml.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun extractBody(html: String): String {
        val m = Regex("<body[^>]*>([\\s\\S]*?)</body>", RegexOption.IGNORE_CASE).find(html)
        return m?.groupValues?.getOrNull(1)?.trim() ?: html
    }

    private fun buildEmbeddedAppConfig(config: ProjectConfig): String {
        val startUrl = if (config.sourceType == SourceType.WEBSITE_URL) {
            config.websiteUrl
        } else {
            "file:///android_asset/www/index.html"
        }
        val navArray = JSONArray().apply {
            config.customNavItems.forEach { item ->
                put(JSONObject().put("label", item.label).put("iconKey", item.iconKey).put("target", item.target))
            }
        }
        val f = config.nativeFeatures
        val featuresObj = JSONObject()
            .put("vibration", f.vibration)
            .put("notifications", f.notifications)
            .put("reminders", f.reminders)
            .put("camera", f.camera)
            .put("qrScanner", f.qrScanner)
            .put("barcodeScanner", f.barcodeScanner)
            .put("biometric", f.biometric)
            .put("location", f.location)
            .put("nfc", f.nfc)
            .put("fileSaving", f.fileSaving)
            .put("fileSharing", f.fileSharing)
            .put("deviceInfo", f.deviceInfo)

        return JSONObject()
            .put("appName", config.appName)
            .put("packageName", config.packageName)
            .put("startUrl", startUrl)
            .put("jsEnabled", config.jsEnabled)
            .put("externalLinkPolicy", config.externalLinkPolicy.name)
            .put("fullscreen", config.fullscreen)
            .put("statusBarVisible", config.statusBarVisible)
            .put("statusBarColorHex", config.statusBarColorHex)
            .put("navBarColorHex", config.navBarColorHex)
            .put("orientation", config.orientation.name)
            .put("keepScreenAwake", config.keepScreenAwake)
            .put("pullToRefresh", config.pullToRefresh)
            .put("zoomControls", config.zoomControls)
            .put("backNavigation", config.backNavigation)
            .put("loadingIndicator", config.loadingIndicator)
            .put("offlineErrorPage", config.offlineErrorPage)
            .put("splashBgHex", config.splashBgHex)
            .put("splashLogoSizeDp", config.splashLogoSizeDp)
            .put("splashShowAppName", config.splashShowAppName)
            .put("splashTextColorHex", config.splashTextColorHex)
            .put("splashDurationMs", config.splashDurationMs)
            .put("topToolbarEnabled", config.topToolbarEnabled)
            .put("bottomNavEnabled", config.bottomNavEnabled)
            .put("navRefreshEnabled", config.navRefreshEnabled)
            .put("customNavItems", navArray)
            .put("webViewCache", config.webViewCache)
            .put("fileUploadHandling", config.fileUploadHandling)
            .put("nativeFeatures", featuresObj)
            .toString()
    }

    private fun renderIconPng(context: Context, config: ProjectConfig, size: Int, round: Boolean): ByteArray {
        val outBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBmp)
        val rect = RectF(0f, 0f, size.toFloat(), size.toFloat())
        val clipPath = Path().apply {
            when {
                round || config.iconShape == IconShape.CIRCLE -> addOval(rect, Path.Direction.CW)
                config.iconShape == IconShape.ROUNDED_SQUARE -> {
                    val r = size * 0.22f
                    addRoundRect(rect, r, r, Path.Direction.CW)
                }
                else -> addRect(rect, Path.Direction.CW)
            }
        }
        canvas.clipPath(clipPath)

        val bgColor = runCatching { Color.parseColor(config.iconBgHex) }.getOrDefault(Color.parseColor("#FF6D00"))
        canvas.drawColor(bgColor)

        var drewCustomImage = false
        if (config.iconUri.isNotBlank()) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(config.iconUri))?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.let { src ->
                        val scaled = Bitmap.createScaledBitmap(src, size, size, true)
                        canvas.drawBitmap(scaled, 0f, 0f, null)
                        drewCustomImage = true
                    }
                }
            }
        }

        if (!drewCustomImage) {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
                textSize = size * 0.42f
            }
            val yOff = (size / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
            canvas.drawText(config.iconInitials.take(2).ifBlank { "HT" }, size / 2f, yOff, textPaint)
        }

        val baos = ByteArrayOutputStream()
        outBmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
        return baos.toByteArray()
    }

    private fun loadOrCreateKeyPair(context: Context, config: ProjectConfig): Pair<PrivateKey, X509Certificate> {
        val ksDir = File(context.filesDir, "keystores").apply { mkdirs() }
        val ksFile = File(ksDir, "${config.id.ifBlank { "default" }}.p12")
        val alias = config.signingConfig.keyAlias.ifBlank { "htapro_release" }
        val pass = "htapro-local-keystore-2026".toCharArray()

        val ks = KeyStore.getInstance("PKCS12")
        if (ksFile.exists()) {
            runCatching {
                ksFile.inputStream().use { ks.load(it, pass) }
                val key = ks.getKey(alias, pass) as PrivateKey
                val cert = ks.getCertificate(alias) as X509Certificate
                return key to cert
            }
        }

        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048)
        val kp = kpg.generateKeyPair()

        val now = System.currentTimeMillis()
        val yearsMs = config.signingConfig.validityYears.coerceIn(1, 50) * 365L * 24L * 3600L * 1000L
        val org = config.signingConfig.organization.ifBlank { "AppForge Studio" }
        val cc = config.signingConfig.countryCode.ifBlank { "US" }
        val subject = X500Name("CN=$org, O=$org, C=$cc")

        val certBuilder = JcaX509v3CertificateBuilder(
            subject,
            BigInteger.valueOf(now),
            Date(now - 86400_000L),
            Date(now + yearsMs),
            subject,
            kp.public
        )
        val signer = JcaContentSignerBuilder("SHA256withRSA").build(kp.private)
        val certHolder = certBuilder.build(signer)
        val cert = JcaX509CertificateConverter().getCertificate(certHolder)

        ks.load(null, null)
        ks.setKeyEntry(alias, kp.private, pass, arrayOf(cert))
        ksFile.outputStream().use { ks.store(it, pass) }
        return kp.private to cert
    }
}
