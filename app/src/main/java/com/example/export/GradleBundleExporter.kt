package com.example.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.model.IconShape
import com.example.model.ProjectConfig
import com.example.model.SourceType
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object GradleBundleExporter {

    fun exportGradleProjectZip(context: Context, config: ProjectConfig): File {
        val outDir = File(context.cacheDir, "bundles").apply { mkdirs() }
        val safeSlug = config.appName.lowercase().replace(Regex("[^a-z0-9]"), "_").ifBlank { "htapro_app" }
        val zipFile = File(outDir, "${safeSlug}_android_project.zip")

        val pkgPath = config.packageName.replace('.', '/')

        ZipOutputStream(zipFile.outputStream().buffered()).use { zos ->
            fun addText(path: String, text: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(text.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            fun addBytes(path: String, bytes: ByteArray) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(bytes)
                zos.closeEntry()
            }

            addText("settings.gradle", "rootProject.name = \"${escapeXml(config.appName)}\"\ninclude ':app'\n")
            addText("build.gradle", rootBuildGradle())
            addText("gradle.properties", "org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8\nandroid.useAndroidX=true\n")
            addText("app/build.gradle", appBuildGradle(config))
            addText("app/src/main/AndroidManifest.xml", manifestXml(config))
            addText("app/src/main/res/values/strings.xml", stringsXml(config))
            addText("app/src/main/res/values/colors.xml", colorsXml(config))
            addText("app/src/main/res/values/styles.xml", stylesXml(config))

            addText("app/src/main/java/$pkgPath/MainActivity.java", mainActivityJava(config))
            addText("app/src/main/java/$pkgPath/FreeAppBridge.java", freeAppBridgeJava(config))

            // Render real launcher icon PNGs for all densities
            val densities = listOf("mdpi" to 48, "hdpi" to 72, "xhdpi" to 96, "xxhdpi" to 144, "xxxhdpi" to 192)
            densities.forEach { (density, px) ->
                addBytes("app/src/main/res/mipmap-$density/ic_launcher.png", renderLauncherPng(config, px, round = false))
                addBytes("app/src/main/res/mipmap-$density/ic_launcher_round.png", renderLauncherPng(config, px, round = true))
            }

            // Include web assets
            if (config.sourceType == SourceType.HTML_CODE || config.sourceType == SourceType.TEMPLATE) {
                val combined = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>${escapeXml(config.appName)}</title>
<style>
${config.cssCode}
</style>
</head>
<body>
${extractBody(config.htmlCode)}
<script>
${config.jsCode}
</script>
</body>
</html>"""
                addText("app/src/main/assets/www/index.html", combined)
            } else {
                val webDir = File(context.filesDir, "projects/${config.id}/web")
                if (webDir.exists()) {
                    webDir.walkTopDown().filter { it.isFile }.forEach { f ->
                        val rel = f.relativeTo(webDir).path.replace('\\', '/')
                        addBytes("app/src/main/assets/www/$rel", f.readBytes())
                    }
                }
            }

            addText(
                "BUILD_INSTRUCTIONS.md",
                """# ${config.appName} — Generated Android Wrapper Project
Package: `${config.packageName}`
Version: `${config.versionName}` (${config.versionCode})

## Build Signed APK or AAB
1. Ensure Android SDK (Platform 35) and JDK 17 are installed.
2. Generate or supply your upload keystore (`keystore.jks`).
3. Run:
   - APK: `./gradlew assembleRelease`
   - AAB: `./gradlew bundleRelease`
"""
            )
        }
        return zipFile
    }

    private fun extractBody(html: String): String {
        val match = Regex("<body[^>]*>([\\s\\S]*?)</body>", RegexOption.IGNORE_CASE).find(html)
        return match?.groupValues?.getOrNull(1)?.trim() ?: html
    }

    private fun renderLauncherPng(config: ProjectConfig, size: Int, round: Boolean): ByteArray {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgColor = runCatching { Color.parseColor(config.iconBgHex) }.getOrDefault(Color.parseColor("#FF6D00"))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        val rect = RectF(0f, 0f, size.toFloat(), size.toFloat())
        when {
            round || config.iconShape == IconShape.CIRCLE -> canvas.drawOval(rect, paint)
            config.iconShape == IconShape.ROUNDED_SQUARE -> {
                val r = size * 0.22f
                canvas.drawRoundRect(rect, r, r, paint)
            }
            else -> canvas.drawRect(rect, paint)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            textSize = size * 0.42f
        }
        val yOffset = (size / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
        canvas.drawText(config.iconInitials.take(2).ifBlank { "HT" }, size / 2f, yOffset, textPaint)

        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
        return baos.toByteArray()
    }

    private fun escapeXml(raw: String): String =
        raw.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun rootBuildGradle() = """buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath 'com.android.tools.build:gradle:8.5.2'
    }
}
allprojects {
    repositories {
        google()
        mavenCentral()
    }
}
"""

    private fun appBuildGradle(config: ProjectConfig) = """plugins {
    id 'com.android.application'
}
android {
    namespace '${config.packageName}'
    compileSdk 35
    defaultConfig {
        applicationId '${config.packageName}'
        minSdk 24
        targetSdk 35
        versionCode ${config.versionCode}
        versionName '${config.versionName}'
    }
    buildTypes {
        release {
            minifyEnabled false
        }
    }
    compileOptions {
        sourceCompatibility JavaVersion.VERSION_17
        targetCompatibility JavaVersion.VERSION_17
    }
}
dependencies {
    implementation 'androidx.appcompat:appcompat:1.7.0'
    implementation 'androidx.swiperefreshlayout:swiperefreshlayout:1.1.0'
    implementation 'androidx.biometric:biometric:1.1.0'
}
"""

    private fun manifestXml(config: ProjectConfig): String {
        val perms = buildString {
            appendLine("    <uses-permission android:name=\"android.permission.INTERNET\" />")
            if (config.connectivityCheck) appendLine("    <uses-permission android:name=\"android.permission.ACCESS_NETWORK_STATE\" />")
            if (config.nativeFeatures.vibration) appendLine("    <uses-permission android:name=\"android.permission.VIBRATE\" />")
            if (config.nativeFeatures.camera || config.nativeFeatures.qrScanner || config.nativeFeatures.barcodeScanner) {
                appendLine("    <uses-permission android:name=\"android.permission.CAMERA\" />")
            }
            if (config.nativeFeatures.location) {
                appendLine("    <uses-permission android:name=\"android.permission.ACCESS_COARSE_LOCATION\" />")
                appendLine("    <uses-permission android:name=\"android.permission.ACCESS_FINE_LOCATION\" />")
            }
            if (config.nativeFeatures.notifications || config.nativeFeatures.reminders) {
                appendLine("    <uses-permission android:name=\"android.permission.POST_NOTIFICATIONS\" />")
            }
            if (config.nativeFeatures.nfc) appendLine("    <uses-permission android:name=\"android.permission.NFC\" />")
            if (config.nativeFeatures.biometric) appendLine("    <uses-permission android:name=\"android.permission.USE_BIOMETRIC\" />")
        }
        return """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
$perms
    <application
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:label="@string/app_name"
        android:usesCleartextTraffic="true"
        android:theme="@style/AppTheme">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
"""
    }

    private fun stringsXml(config: ProjectConfig) = """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">${escapeXml(config.appName)}</string>
</resources>
"""

    private fun colorsXml(config: ProjectConfig) = """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="status_bar_color">${config.statusBarColorHex}</color>
    <color name="nav_bar_color">${config.navBarColorHex}</color>
    <color name="splash_bg">${config.splashBgHex}</color>
</resources>
"""

    private fun stylesXml(config: ProjectConfig) = """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="AppTheme" parent="Theme.AppCompat.Light.NoActionBar">
        <item name="android:statusBarColor">@color/status_bar_color</item>
        <item name="android:navigationBarColor">@color/nav_bar_color</item>
    </style>
</resources>
"""

    private fun mainActivityJava(config: ProjectConfig): String {
        val startUrl = if (config.sourceType == SourceType.WEBSITE_URL) config.websiteUrl else "file:///android_asset/www/index.html"
        return """package ${config.packageName};

import android.os.Bundle;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        webView = new WebView(this);
        setContentView(webView);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(${config.jsEnabled});
        settings.setDomStorageEnabled(true);
        settings.setBuiltInZoomControls(${config.zoomControls});
        settings.setDisplayZoomControls(false);
        webView.addJavascriptInterface(new FreeAppBridge(this, "${escapeXml(config.appName)}"), "FreeApp");
        webView.setWebViewClient(new WebViewClient());
        webView.loadUrl("$startUrl");
    }

    @Override
    public void onBackPressed() {
        if (${config.backNavigation} && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
"""
    }

    private fun freeAppBridgeJava(config: ProjectConfig) = """package ${config.packageName};

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Vibrator;
import android.webkit.JavascriptInterface;
import org.json.JSONObject;

public class FreeAppBridge {
    private final Context context;
    private final String appName;

    public FreeAppBridge(Context context, String appName) {
        this.context = context;
        this.appName = appName;
    }

    @JavascriptInterface
    public void vibrate(long durationMs) {
        Vibrator v = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        if (v != null && v.hasVibrator()) v.vibrate(Math.max(20, Math.min(durationMs, 1500)));
    }

    @JavascriptInterface
    public void share(String payload) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, payload);
        context.startActivity(Intent.createChooser(i, appName));
    }

    @JavascriptInterface
    public String getDeviceInfo() {
        try {
            return new JSONObject()
                .put("manufacturer", Build.MANUFACTURER)
                .put("model", Build.MODEL)
                .put("sdkInt", Build.VERSION.SDK_INT)
                .toString();
        } catch (Exception e) {
            return "{}";
        }
    }
}
"""
}
