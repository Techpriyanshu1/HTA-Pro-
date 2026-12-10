package com.example.model

import com.squareup.moshi.JsonClass

enum class SourceType(val label: String, val subtitle: String) {
    WEBSITE_URL("Website URL", "Wrap any live responsive website"),
    ZIP_ARCHIVE("ZIP File", "HTML, CSS, JS, React, Vue or Vite dist"),
    HTML_FILES("HTML Files", "Pick multiple local HTML, CSS & JS files"),
    HTML_CODE("HTML Code", "Write HTML, CSS & JS with live preview"),
    FOLDER_UPLOAD("Folder Upload", "Select an entire local website directory"),
    TEMPLATE("Templates", "Start from pre-built native-ready apps")
}

enum class BuildFormat(val label: String) {
    APK("Signed APK"),
    AAB("Signed AAB"),
    BOTH("APK + AAB")
}

enum class IconShape(val label: String) {
    ROUNDED_SQUARE("Rounded"),
    CIRCLE("Circle"),
    SQUARE("Square"),
    ORIGINAL("Original")
}

enum class ScreenOrientation(val label: String) {
    AUTO("Auto Rotate"),
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape")
}

enum class ExternalLinkPolicy(val label: String) {
    IN_APP("Open In-App"),
    EXTERNAL_BROWSER("Open External Browser"),
    PROMPT("Ask User")
}

enum class SplashLoadingStyle(val label: String) {
    PULSE("Pulse Glow"),
    SPINNER("Circular Spinner"),
    PROGRESS_BAR("Progress Bar"),
    NONE("No Indicator")
}

enum class BuildStatus(val label: String) {
    QUEUED("Queued"),
    BUILDING("Building"),
    SUCCESS("APK Ready"),
    FAILED("Build Failed"),
    BUNDLE_EXPORTED("Gradle Bundle Ready")
}

@JsonClass(generateAdapter = true)
data class NavItemConfig(
    val label: String,
    val iconKey: String,
    val target: String
)

@JsonClass(generateAdapter = true)
data class NativeFeaturesConfig(
    val vibration: Boolean = true,
    val notifications: Boolean = true,
    val reminders: Boolean = false,
    val camera: Boolean = false,
    val qrScanner: Boolean = false,
    val barcodeScanner: Boolean = false,
    val biometric: Boolean = false,
    val location: Boolean = false,
    val nfc: Boolean = false,
    val fileSaving: Boolean = true,
    val fileSharing: Boolean = true,
    val deviceInfo: Boolean = true
)

@JsonClass(generateAdapter = true)
data class SigningConfig(
    val mode: String = "AUTO_GENERATED",
    val keyAlias: String = "htapro_release",
    val storePasswordSet: Boolean = true,
    val keyPasswordSet: Boolean = true,
    val validityYears: Int = 25,
    val organization: String = "AppForge Studio",
    val countryCode: String = "US",
    val fingerprintSha256: String = "",
    val isValidated: Boolean = true
)

@JsonClass(generateAdapter = true)
data class ProjectConfig(
    val id: String = "",
    val appName: String = "My Application",
    val packageName: String = "com.appforge.myapplication",
    val versionName: String = "1.0.0",
    val versionCode: Int = 1,
    val developerName: String = "AppForge Developer",
    val description: String = "Built with HTA Pro Web-to-Android Studio.",
    val sourceType: SourceType = SourceType.HTML_CODE,
    val websiteUrl: String = "https://example.com",
    val htmlCode: String = DEFAULT_SAMPLE_HTML,
    val cssCode: String = DEFAULT_SAMPLE_CSS,
    val jsCode: String = DEFAULT_SAMPLE_JS,
    val attachedFiles: List<String> = emptyList(),
    val localBundlePath: String = "",
    val detectedFramework: String = "Static HTML5",
    val indexFileFound: Boolean = true,
    val jsEnabled: Boolean = true,
    val webViewNavEnabled: Boolean = true,
    val externalLinkPolicy: ExternalLinkPolicy = ExternalLinkPolicy.EXTERNAL_BROWSER,
    val fullscreen: Boolean = false,
    val statusBarVisible: Boolean = true,
    val statusBarColorHex: String = "#FF6D00",
    val navBarColorHex: String = "#FFFFFF",
    val orientation: ScreenOrientation = ScreenOrientation.PORTRAIT,
    val keepScreenAwake: Boolean = false,
    val pullToRefresh: Boolean = true,
    val zoomControls: Boolean = false,
    val backNavigation: Boolean = true,
    val loadingIndicator: Boolean = true,
    val customErrorPage: Boolean = true,
    val splashBgHex: String = "#FF6D00",
    val splashLogoUri: String = "",
    val splashLogoSizeDp: Int = 96,
    val splashShowAppName: Boolean = true,
    val splashTextColorHex: String = "#FFFFFF",
    val splashBgImageUri: String = "",
    val splashLoadingStyle: SplashLoadingStyle = SplashLoadingStyle.PULSE,
    val splashDurationMs: Int = 1800,
    val topToolbarEnabled: Boolean = false,
    val bottomNavEnabled: Boolean = false,
    val sideDrawerEnabled: Boolean = false,
    val navBackEnabled: Boolean = true,
    val navHomeEnabled: Boolean = true,
    val navRefreshEnabled: Boolean = true,
    val navShareEnabled: Boolean = true,
    val customNavItems: List<NavItemConfig> = listOf(
        NavItemConfig("Home", "home", "#home"),
        NavItemConfig("Explore", "explore", "#explore"),
        NavItemConfig("Profile", "person", "#profile")
    ),
    val offlineErrorPage: Boolean = true,
    val loadingScreen: Boolean = true,
    val downloadHandling: Boolean = true,
    val fileUploadHandling: Boolean = true,
    val deepLinksEnabled: Boolean = false,
    val deepLinkScheme: String = "htapro",
    val connectivityCheck: Boolean = true,
    val webViewCache: Boolean = true,
    val nativeFeatures: NativeFeaturesConfig = NativeFeaturesConfig(),
    val iconUri: String = "",
    val iconInitials: String = "MA",
    val iconBgHex: String = "#FF6D00",
    val iconShape: IconShape = IconShape.ROUNDED_SQUARE,
    val signingConfig: SigningConfig = SigningConfig(),
    val buildFormat: BuildFormat = BuildFormat.APK,
    val updatedAt: Long = System.currentTimeMillis()
)

data class TemplatePreset(
    val id: String,
    val title: String,
    val category: String,
    val summary: String,
    val accentHex: String,
    val project: ProjectConfig
)

data class FreeAppApiDoc(
    val name: String,
    val signature: String,
    val description: String,
    val permissionNote: String,
    val exampleCode: String
)

object PackageValidator {
    private val pkgRegex = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")
    private val reservedSegments = setOf(
        "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char",
        "class", "const", "continue", "default", "do", "double", "else", "enum",
        "extends", "final", "finally", "float", "for", "goto", "if", "implements",
        "import", "instanceof", "int", "interface", "long", "native", "new", "package",
        "private", "protected", "public", "return", "short", "static", "strictfp",
        "super", "switch", "synchronized", "this", "throw", "throws", "transient",
        "try", "void", "volatile", "while"
    )

    fun suggestPackageName(appName: String, developerName: String): String {
        val devSlug = sanitizeSegment(developerName, fallback = "studio")
        val appSlug = sanitizeSegment(appName, fallback = "myapp")
        return "com.$devSlug.$appSlug"
    }

    fun suggestInitials(appName: String): String {
        val words = appName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            words.isEmpty() -> "HT"
            words.size == 1 -> words[0].take(2).uppercase()
            else -> "${words[0].first()}${words[1].first()}".uppercase()
        }
    }

    private fun sanitizeSegment(raw: String, fallback: String): String {
        val cleaned = raw.lowercase().replace(Regex("[^a-z0-9]"), "")
        val base = when {
            cleaned.isEmpty() -> fallback
            cleaned.first().isDigit() -> "a$cleaned"
            else -> cleaned
        }
        return if (base in reservedSegments) "${base}app" else base
    }

    fun isValidPackageName(pkg: String): Boolean {
        if (!pkgRegex.matches(pkg)) return false
        return pkg.split('.').none { it in reservedSegments }
    }

    fun isValidVersionCode(raw: String): Boolean {
        val code = raw.toIntOrNull() ?: return false
        return code in 1..2_100_000_000
    }

    fun isValidHttpUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) return false
        return runCatching {
            val uri = java.net.URI(trimmed)
            val host = uri.host ?: return false
            host.contains('.') || host == "localhost"
        }.getOrDefault(false)
    }

    fun isSafeExternalUrl(url: String): Boolean {
        if (!isValidHttpUrl(url)) return false
        val host = runCatching { java.net.URI(url.trim()).host?.lowercase() }.getOrNull() ?: return false
        if (host == "169.254.169.254" || host == "metadata.google.internal") return false
        return true
    }
}

const val DEFAULT_SAMPLE_HTML = """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>HTA Pro Starter</title>
</head>
<body>
  <main class="card">
    <span class="badge">window.FreeApp Ready</span>
    <h1>Hello from HTA Pro</h1>
    <p>Edit this HTML, CSS, and JavaScript or test real native Android hardware calls right inside the Live Runner.</p>
    <div class="actions">
      <button onclick="triggerVibrate()">Vibrate Device</button>
      <button class="secondary" onclick="showDeviceInfo()">Device Info</button>
      <button class="secondary" onclick="shareApp()">Share Native</button>
    </div>
    <pre id="output">Tap a button to invoke window.FreeApp</pre>
  </main>
</body>
</html>"""

const val DEFAULT_SAMPLE_CSS = """body {
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif;
  margin: 0;
  padding: 20px;
  background: linear-gradient(160deg, #fff7ed 0%, #ffffff 100%);
  color: #111827;
}
.card {
  background: #ffffff;
  border: 1px solid #fed7aa;
  border-radius: 20px;
  padding: 22px;
  box-shadow: 0 12px 30px rgba(255, 109, 0, 0.08);
}
.badge {
  display: inline-block;
  background: #d1fae5;
  color: #065f46;
  font-weight: 700;
  font-size: 12px;
  padding: 5px 10px;
  border-radius: 999px;
}
h1 { margin: 12px 0 8px; font-size: 24px; }
p { color: #4b5563; line-height: 1.5; }
.actions { display: flex; flex-wrap: wrap; gap: 10px; margin: 18px 0; }
button {
  background: #ff6d00;
  color: #fff;
  border: none;
  border-radius: 12px;
  padding: 12px 16px;
  font-weight: 600;
  cursor: pointer;
}
button.secondary { background: #111827; }
pre {
  background: #f3f4f6;
  border-radius: 12px;
  padding: 12px;
  font-size: 12px;
  overflow-x: auto;
}"""

const val DEFAULT_SAMPLE_JS = """function triggerVibrate() {
  if (window.FreeApp) {
    window.FreeApp.vibrate(140);
    document.getElementById('output').textContent = 'Vibrated via Android Vibrator service!';
  }
}
function showDeviceInfo() {
  if (window.FreeApp) {
    const info = window.FreeApp.getDeviceInfo();
    document.getElementById('output').textContent = info;
  }
}
function shareApp() {
  if (window.FreeApp) {
    window.FreeApp.share(JSON.stringify({
      title: 'HTA Pro App',
      text: 'Built with HTA Pro AppForge Studio!'
    }));
  }
}"""
