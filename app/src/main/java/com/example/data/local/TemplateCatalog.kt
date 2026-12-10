package com.example.data.local

import com.example.model.ExternalLinkPolicy
import com.example.model.FreeAppApiDoc
import com.example.model.IconShape
import com.example.model.NativeFeaturesConfig
import com.example.model.ProjectConfig
import com.example.model.SourceType
import com.example.model.SplashLoadingStyle
import com.example.model.TemplatePreset

object TemplateCatalog {
    val freeAppDocs: List<FreeAppApiDoc> = listOf(
        FreeAppApiDoc(
            name = "1. Device Vibration",
            signature = "window.FreeApp.vibrate(durationMs?: number)",
            description = "Triggers tactile device vibration using Android VibratorManager / Vibrator.",
            permissionNote = "Uses install-time VIBRATE permission.",
            exampleCode = "window.FreeApp.vibrate(150);"
        ),
        FreeAppApiDoc(
            name = "2. Local Notifications",
            signature = "window.FreeApp.showNotification(title, body)",
            description = "Posts an Android system notification on the app notification channel.",
            permissionNote = "Requests POST_NOTIFICATIONS at runtime on Android 13+.",
            exampleCode = "window.FreeApp.showNotification('Order Ready', 'Tap to view details');"
        ),
        FreeAppApiDoc(
            name = "3. Scheduled Reminders",
            signature = "window.FreeApp.scheduleReminder(title, delaySeconds)",
            description = "Schedules a delayed local reminder alert via Handler/AlarmManager.",
            permissionNote = "Uses POST_NOTIFICATIONS when firing.",
            exampleCode = "window.FreeApp.scheduleReminder('Hydrate', 60);"
        ),
        FreeAppApiDoc(
            name = "4. Camera Access",
            signature = "window.FreeApp.openCamera()",
            description = "Launches native camera capture flow after verifying CAMERA permission.",
            permissionNote = "Requests CAMERA runtime permission.",
            exampleCode = "window.FreeApp.openCamera();"
        ),
        FreeAppApiDoc(
            name = "5. QR Code Scanner",
            signature = "window.FreeApp.scanQrCode()",
            description = "Checks camera availability and launches QR scanning activity.",
            permissionNote = "Requests CAMERA runtime permission.",
            exampleCode = "window.FreeApp.scanQrCode();"
        ),
        FreeAppApiDoc(
            name = "6. Barcode Scanner",
            signature = "window.FreeApp.scanBarcode()",
            description = "Checks camera availability and opens 1D/2D barcode scanning flow.",
            permissionNote = "Requests CAMERA runtime permission.",
            exampleCode = "window.FreeApp.scanBarcode();"
        ),
        FreeAppApiDoc(
            name = "7. Biometric Authentication",
            signature = "window.FreeApp.authenticateBiometric(reason)",
            description = "Verifies hardware via BiometricManager and opens Android BiometricPrompt.",
            permissionNote = "Uses USE_BIOMETRIC and checks hardware enrollment first.",
            exampleCode = "window.FreeApp.authenticateBiometric('Confirm wallet transfer');"
        ),
        FreeAppApiDoc(
            name = "8. Location Access",
            signature = "window.FreeApp.getLocation()",
            description = "Queries LocationManager last known coordinates if location permission is granted.",
            permissionNote = "Requests ACCESS_FINE_LOCATION / ACCESS_COARSE_LOCATION.",
            exampleCode = "const loc = JSON.parse(window.FreeApp.getLocation());"
        ),
        FreeAppApiDoc(
            name = "9. NFC Hardware & Status",
            signature = "window.FreeApp.getNfcStatus()",
            description = "Checks NfcAdapter availability and enabled state before NFC operations.",
            permissionNote = "Uses NFC permission; gracefully reports unsupported devices.",
            exampleCode = "const nfc = JSON.parse(window.FreeApp.getNfcStatus());"
        ),
        FreeAppApiDoc(
            name = "10. File Saving",
            signature = "window.FreeApp.saveFile(fileName, content)",
            description = "Saves UTF-8 files securely inside app-scoped storage without broad permissions.",
            permissionNote = "Zero storage permissions required (scoped storage).",
            exampleCode = "window.FreeApp.saveFile('report.txt', 'Export complete');"
        ),
        FreeAppApiDoc(
            name = "11. File & Text Sharing",
            signature = "window.FreeApp.share(jsonPayload)",
            description = "Opens the native Android ShareSheet using Intent.ACTION_SEND.",
            permissionNote = "No special permissions required.",
            exampleCode = "window.FreeApp.share({title: 'My App', text: 'Hello from my application'});"
        ),
        FreeAppApiDoc(
            name = "12. Device Information",
            signature = "window.FreeApp.getDeviceInfo()",
            description = "Returns manufacturer, model, Android SDK version, and app build metadata.",
            permissionNote = "No sensitive identifiers collected.",
            exampleCode = "const info = JSON.parse(window.FreeApp.getDeviceInfo());"
        )
    )

    val templates: List<TemplatePreset> = listOf(
        TemplatePreset(
            id = "tpl_saas_portal",
            title = "SaaS Client Portal",
            category = "Business",
            summary = "Bottom navigation, biometric lock check, pull-to-refresh & offline fallback.",
            accentHex = "#FF6D00",
            project = ProjectConfig(
                appName = "Pulse Desk",
                packageName = "com.appforge.pulsedesk",
                developerName = "AppForge Studio",
                description = "Mobile client portal with native biometric check and quick actions.",
                sourceType = SourceType.HTML_CODE,
                htmlCode = """<!DOCTYPE html>
<html><head><meta name="viewport" content="width=device-width,initial-scale=1"/>
<title>Pulse Desk</title></head>
<body>
  <header><h1>Pulse Desk</h1><span class="pill">Live</span></header>
  <section class="metric"><h3>Active Tickets</h3><p class="num">14</p></section>
  <section class="metric"><h3>Response SLA</h3><p class="num">99.4%</p></section>
  <button onclick="verifyAgent()">Verify Biometric Session</button>
  <button class="alt" onclick="notifyTeam()">Send Status Alert</button>
  <pre id="status">Ready for native bridge calls</pre>
</body></html>""",
                cssCode = """body{font-family:system-ui;margin:0;padding:18px;background:#fff7ed;color:#111827}
header{display:flex;justify-content:space-between;align-items:center;margin-bottom:16px}
.pill{background:#10b981;color:#fff;padding:4px 10px;border-radius:999px;font-size:12px;font-weight:700}
.metric{background:#fff;border-radius:16px;padding:16px;margin-bottom:12px;border:1px solid #fed7aa}
.num{font-size:28px;font-weight:800;margin:6px 0 0;color:#ff6d00}
button{width:100%;padding:14px;border:none;border-radius:12px;background:#ff6d00;color:#fff;font-weight:700;margin-top:8px}
button.alt{background:#111827}
pre{background:#fff;padding:12px;border-radius:12px;font-size:12px;border:1px solid #e5e7eb}""",
                jsCode = """function verifyAgent(){
  if(window.FreeApp){
    window.FreeApp.authenticateBiometric('Verify operator identity');
    document.getElementById('status').textContent='Biometric prompt invoked';
  }
}
function notifyTeam(){
  if(window.FreeApp){
    window.FreeApp.showNotification('Pulse Desk','All queues operating normally');
    window.FreeApp.vibrate(90);
  }
}""",
                bottomNavEnabled = true,
                topToolbarEnabled = true,
                nativeFeatures = NativeFeaturesConfig(
                    vibration = true,
                    notifications = true,
                    biometric = true,
                    fileSharing = true,
                    deviceInfo = true
                ),
                iconInitials = "PD",
                iconBgHex = "#FF6D00",
                iconShape = IconShape.ROUNDED_SQUARE
            )
        ),
        TemplatePreset(
            id = "tpl_storefront",
            title = "Commerce Storefront",
            category = "E-Commerce",
            summary = "Web URL wrapper with external checkout handling, QR scanner & share.",
            accentHex = "#10B981",
            project = ProjectConfig(
                appName = "ShopSwift",
                packageName = "com.appforge.shopswift",
                developerName = "Commerce Lab",
                description = "Fast mobile storefront wrapper with QR coupon scanning and share sheet.",
                sourceType = SourceType.WEBSITE_URL,
                websiteUrl = "https://example.com",
                externalLinkPolicy = ExternalLinkPolicy.PROMPT,
                pullToRefresh = true,
                topToolbarEnabled = true,
                navBackEnabled = true,
                navHomeEnabled = true,
                navRefreshEnabled = true,
                navShareEnabled = true,
                splashBgHex = "#10B981",
                splashLoadingStyle = SplashLoadingStyle.PROGRESS_BAR,
                nativeFeatures = NativeFeaturesConfig(
                    vibration = true,
                    qrScanner = true,
                    barcodeScanner = true,
                    fileSharing = true,
                    deviceInfo = true
                ),
                iconInitials = "SS",
                iconBgHex = "#10B981",
                iconShape = IconShape.CIRCLE
            )
        ),
        TemplatePreset(
            id = "tpl_field_scanner",
            title = "Field QR & NFC Kit",
            category = "Utilities",
            summary = "Hardware-first HTML5 utility using Camera, QR, Location, and NFC check.",
            accentHex = "#F59E0B",
            project = ProjectConfig(
                appName = "FieldScan",
                packageName = "com.appforge.fieldscan",
                developerName = "Ops Tools",
                description = "Field inspection app with native QR, GPS location, and NFC diagnostics.",
                sourceType = SourceType.HTML_CODE,
                htmlCode = """<!DOCTYPE html>
<html><head><meta name="viewport" content="width=device-width,initial-scale=1"/></head>
<body>
  <h2>FieldScan Diagnostics</h2>
  <p>Inspect real Android hardware capabilities via window.FreeApp.</p>
  <button onclick="checkNfc()">Check NFC Hardware</button>
  <button onclick="readLoc()">Read GPS Location</button>
  <button onclick="openQr()">Scan Asset QR</button>
  <pre id="diag">Waiting for hardware check...</pre>
</body></html>""",
                cssCode = """body{font-family:system-ui;padding:18px;background:#fffbeb;color:#1f2937}
button{display:block;width:100%;padding:13px;margin:8px 0;border:none;border-radius:12px;background:#f59e0b;color:#111827;font-weight:700}
pre{background:#111827;color:#10b981;padding:14px;border-radius:12px;font-size:12px;white-space:pre-wrap}""",
                jsCode = """function checkNfc(){
  const res = window.FreeApp ? window.FreeApp.getNfcStatus() : '{}';
  document.getElementById('diag').textContent = 'NFC: ' + res;
}
function readLoc(){
  const res = window.FreeApp ? window.FreeApp.getLocation() : '{}';
  document.getElementById('diag').textContent = 'Location: ' + res;
}
function openQr(){
  if(window.FreeApp) window.FreeApp.scanQrCode();
}""",
                nativeFeatures = NativeFeaturesConfig(
                    vibration = true,
                    camera = true,
                    qrScanner = true,
                    barcodeScanner = true,
                    location = true,
                    nfc = true,
                    fileSaving = true,
                    deviceInfo = true
                ),
                iconInitials = "FS",
                iconBgHex = "#F59E0B",
                splashBgHex = "#111827"
            )
        ),
        TemplatePreset(
            id = "tpl_docs_reader",
            title = "Offline Docs Reader",
            category = "Education",
            summary = "Keep-screen-awake reading app with zoom controls and file saving.",
            accentHex = "#0EA5E9",
            project = ProjectConfig(
                appName = "DevHandbook",
                packageName = "com.appforge.devhandbook",
                developerName = "Docs Team",
                description = "Offline-ready HTML reference book with zoom controls and export.",
                sourceType = SourceType.HTML_CODE,
                keepScreenAwake = true,
                zoomControls = true,
                offlineErrorPage = true,
                webViewCache = true,
                splashBgHex = "#0EA5E9",
                iconInitials = "DH",
                iconBgHex = "#0EA5E9",
                nativeFeatures = NativeFeaturesConfig(
                    fileSaving = true,
                    fileSharing = true,
                    deviceInfo = true
                )
            )
        )
    )
}
