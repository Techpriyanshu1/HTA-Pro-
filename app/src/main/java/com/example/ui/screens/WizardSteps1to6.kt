package com.example.ui.screens

import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.remote.UrlProbeResult
import com.example.model.ExternalLinkPolicy
import com.example.model.NavItemConfig
import com.example.model.PackageValidator
import com.example.model.ProjectConfig
import com.example.model.ScreenOrientation
import com.example.model.SourceType
import com.example.model.SplashLoadingStyle
import com.example.ui.components.AppIconBadge
import com.example.ui.components.ColorSwatchRow
import com.example.ui.components.StudioPillBadge
import com.example.ui.components.parseHexColor
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun WizardStep1AppInfo(
    config: ProjectConfig,
    onUpdate: ((ProjectConfig) -> ProjectConfig) -> Unit
) {
    val pkgValid = PackageValidator.isValidPackageName(config.packageName)
    val verCodeValid = PackageValidator.isValidVersionCode(config.versionCode.toString())

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Application Identity", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "Define your Android app name, unique package ID, and release versioning.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = config.appName,
            onValueChange = { newName ->
                onUpdate { cur ->
                    val autoPkg = PackageValidator.suggestPackageName(newName, cur.developerName)
                    val shouldAutoSuggest = cur.packageName == PackageValidator.suggestPackageName(cur.appName, cur.developerName)
                    cur.copy(
                        appName = newName,
                        packageName = if (shouldAutoSuggest) autoPkg else cur.packageName,
                        iconInitials = PackageValidator.suggestInitials(newName)
                    )
                }
            },
            label = { Text("Application Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("input_app_name")
        )

        OutlinedTextField(
            value = config.developerName,
            onValueChange = { dev ->
                onUpdate { it.copy(developerName = dev) }
            },
            label = { Text("Developer / Organization Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("input_developer_name")
        )

        OutlinedTextField(
            value = config.packageName,
            onValueChange = { pkg -> onUpdate { it.copy(packageName = pkg.trim().lowercase()) } },
            label = { Text("Package Name (Application ID)") },
            supportingText = {
                Text(
                    if (pkgValid) "Valid Android applicationId"
                    else "Format: com.developer.appname (lowercase letters, digits, underscores)",
                    color = if (pkgValid) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                )
            },
            isError = !pkgValid,
            textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 14.sp),
            singleLine = true,
            trailingIcon = {
                if (pkgValid) Icon(Icons.Rounded.CheckCircle, "Valid package", tint = MaterialTheme.colorScheme.tertiary)
            },
            modifier = Modifier.fillMaxWidth().testTag("input_package_name")
        )

        OutlinedButton(
            onClick = {
                onUpdate {
                    it.copy(packageName = PackageValidator.suggestPackageName(it.appName, it.developerName))
                }
            },
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Auto-Suggest Package Name")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = config.versionName,
                onValueChange = { v -> onUpdate { it.copy(versionName = v.trim()) } },
                label = { Text("Version Name") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("input_version_name")
            )
            OutlinedTextField(
                value = config.versionCode.toString(),
                onValueChange = { raw ->
                    val parsed = raw.filter { it.isDigit() }.toIntOrNull() ?: 1
                    onUpdate { it.copy(versionCode = parsed) }
                },
                label = { Text("Version Code") },
                isError = !verCodeValid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("input_version_code")
            )
        }

        OutlinedTextField(
            value = config.description,
            onValueChange = { d -> onUpdate { it.copy(description = d) } },
            label = { Text("Application Description") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth().testTag("input_description")
        )
    }
}

@Composable
fun WizardStep2ContentSource(
    config: ProjectConfig,
    urlProbe: UrlProbeResult?,
    isProbingUrl: Boolean,
    onUpdate: ((ProjectConfig) -> ProjectConfig) -> Unit,
    onProbeUrl: (String) -> Unit,
    onImportZip: (Uri) -> Unit,
    onImportFiles: (List<Uri>) -> Unit
) {
    val zipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onImportZip) }
    )
    val multiFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris -> if (uris.isNotEmpty()) onImportFiles(uris) }
    )
    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri ->
            uri?.let {
                onUpdate { cur ->
                    cur.copy(
                        sourceType = SourceType.FOLDER_UPLOAD,
                        localBundlePath = it.toString(),
                        detectedFramework = "SAF Directory Tree",
                        indexFileFound = true
                    )
                }
            }
        }
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Content Source", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        // Source switcher chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                SourceType.WEBSITE_URL,
                SourceType.HTML_CODE,
                SourceType.ZIP_ARCHIVE
            ).forEach { src ->
                FilterChip(
                    selected = config.sourceType == src,
                    onClick = { onUpdate { it.copy(sourceType = src) } },
                    label = { Text(src.label) }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(SourceType.HTML_FILES, SourceType.FOLDER_UPLOAD).forEach { src ->
                FilterChip(
                    selected = config.sourceType == src,
                    onClick = { onUpdate { it.copy(sourceType = src) } },
                    label = { Text(src.label) }
                )
            }
        }

        when (config.sourceType) {
            SourceType.WEBSITE_URL -> {
                val urlValid = PackageValidator.isValidHttpUrl(config.websiteUrl)
                var showWebPreview by remember { mutableStateOf(false) }

                OutlinedTextField(
                    value = config.websiteUrl,
                    onValueChange = { u -> onUpdate { it.copy(websiteUrl = u.trim()) } },
                    label = { Text("Website URL (https://...)") },
                    isError = !urlValid,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_website_url")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onProbeUrl(config.websiteUrl) },
                        enabled = urlValid && !isProbingUrl,
                        modifier = Modifier.testTag("test_url_button")
                    ) {
                        if (isProbingUrl) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.Rounded.Public, null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Test Accessibility")
                    }
                    OutlinedButton(
                        onClick = { showWebPreview = !showWebPreview },
                        enabled = urlValid
                    ) {
                        Text(if (showWebPreview) "Hide Preview" else "Live Preview")
                    }
                }

                urlProbe?.let { probe ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (probe.reachable) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (probe.reachable) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    if (probe.reachable) "Reachable (${probe.latencyMs}ms)" else "Unreachable",
                                    fontWeight = FontWeight.Bold
                                )
                                Text(probe.titleOrMessage, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showWebPreview && urlValid) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = config.jsEnabled
                                    settings.domStorageEnabled = true
                                    webViewClient = WebViewClient()
                                    loadUrl(config.websiteUrl)
                                }
                            },
                            update = { wv -> wv.settings.javaScriptEnabled = config.jsEnabled },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                ToggleOptionRow("Enable JavaScript", "Required for modern web apps", config.jsEnabled) { v ->
                    onUpdate { it.copy(jsEnabled = v) }
                }
                ToggleOptionRow("In-App WebView Navigation", "Keep internal page links inside app", config.webViewNavEnabled) { v ->
                    onUpdate { it.copy(webViewNavEnabled = v) }
                }
                Text("External Link Handling", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExternalLinkPolicy.entries.forEach { policy ->
                        FilterChip(
                            selected = config.externalLinkPolicy == policy,
                            onClick = { onUpdate { it.copy(externalLinkPolicy = policy) } },
                            label = { Text(policy.label) }
                        )
                    }
                }
            }

            SourceType.HTML_CODE, SourceType.TEMPLATE -> {
                var editorTab by remember { mutableIntStateOf(0) }
                val tabs = listOf("HTML", "CSS", "JS", "Preview")
                TabRow(selectedTabIndex = editorTab) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(selected = editorTab == idx, onClick = { editorTab = idx }, text = { Text(label) })
                    }
                }
                when (editorTab) {
                    0 -> OutlinedTextField(
                        value = config.htmlCode,
                        onValueChange = { h -> onUpdate { it.copy(htmlCode = h) } },
                        label = { Text("index.html") },
                        textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 12.sp),
                        minLines = 10,
                        maxLines = 14,
                        modifier = Modifier.fillMaxWidth().testTag("editor_html")
                    )
                    1 -> OutlinedTextField(
                        value = config.cssCode,
                        onValueChange = { c -> onUpdate { it.copy(cssCode = c) } },
                        label = { Text("styles.css") },
                        textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 12.sp),
                        minLines = 10,
                        maxLines = 14,
                        modifier = Modifier.fillMaxWidth().testTag("editor_css")
                    )
                    2 -> OutlinedTextField(
                        value = config.jsCode,
                        onValueChange = { j -> onUpdate { it.copy(jsCode = j) } },
                        label = { Text("app.js") },
                        textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 12.sp),
                        minLines = 10,
                        maxLines = 14,
                        modifier = Modifier.fillMaxWidth().testTag("editor_js")
                    )
                    3 -> {
                        val previewHtml = """<html><head><meta name="viewport" content="width=device-width,initial-scale=1"/>
                            <style>${config.cssCode}</style></head><body>${config.htmlCode}<script>${config.jsCode}</script></body></html>"""
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(280.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        settings.javaScriptEnabled = true
                                        loadDataWithBaseURL("https://appassets.androidplatform.net/", previewHtml, "text/html", "UTF-8", null)
                                    }
                                },
                                update = { wv ->
                                    wv.loadDataWithBaseURL("https://appassets.androidplatform.net/", previewHtml, "text/html", "UTF-8", null)
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            SourceType.ZIP_ARCHIVE -> {
                Button(
                    onClick = { zipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) },
                    modifier = Modifier.fillMaxWidth().testTag("pick_zip_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.FolderZip, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Select Project ZIP Archive")
                }
                BundleSummaryCard(config)
            }

            SourceType.HTML_FILES -> {
                Button(
                    onClick = { multiFileLauncher.launch(arrayOf("text/html", "text/css", "application/javascript", "*/*")) },
                    modifier = Modifier.fillMaxWidth().testTag("pick_files_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Select HTML / CSS / JS / Asset Files")
                }
                BundleSummaryCard(config)
            }

            SourceType.FOLDER_UPLOAD -> {
                Button(
                    onClick = { folderLauncher.launch(null) },
                    modifier = Modifier.fillMaxWidth().testTag("pick_folder_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.FolderOpen, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Select Website Folder (SAF)")
                }
                BundleSummaryCard(config)
            }
        }
    }
}

@Composable
private fun BundleSummaryCard(config: ProjectConfig) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioPillBadge(
                    text = config.detectedFramework,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                StudioPillBadge(
                    text = if (config.indexFileFound) "index.html found" else "index.html missing",
                    containerColor = if (config.indexFileFound) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                    contentColor = if (config.indexFileFound) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer
                )
            }
            if (config.attachedFiles.isNotEmpty()) {
                Text(
                    "Extracted entries (${config.attachedFiles.size}):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    config.attachedFiles.take(8).joinToString("\n") { "• $it" },
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                Text(
                    "Supports static HTML/CSS/JS, React, Vue, and Vite builds. ZIP archives are checked for path-traversal safety.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun WizardStep3DisplaySettings(
    config: ProjectConfig,
    onUpdate: ((ProjectConfig) -> ProjectConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Display Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        // Live display preview
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Live Device Chrome Preview", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .background(Color.White)
                ) {
                    if (config.statusBarVisible && !config.fullscreen) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(20.dp)
                                .background(parseHexColor(config.statusBarColorHex)),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Text("9:41  LTE", color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(end = 10.dp))
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${config.appName} • ${config.orientation.label}",
                            color = Color.Black,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(18.dp)
                            .background(parseHexColor(config.navBarColorHex, Color.White)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.width(50.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.Gray))
                    }
                }
            }
        }

        Text("Status Bar Color", style = MaterialTheme.typography.labelLarge)
        ColorSwatchRow(selectedHex = config.statusBarColorHex) { hex -> onUpdate { it.copy(statusBarColorHex = hex) } }

        Text("Navigation Bar Color", style = MaterialTheme.typography.labelLarge)
        ColorSwatchRow(selectedHex = config.navBarColorHex) { hex -> onUpdate { it.copy(navBarColorHex = hex) } }

        Text("Screen Orientation", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ScreenOrientation.entries.forEach { o ->
                FilterChip(
                    selected = config.orientation == o,
                    onClick = { onUpdate { it.copy(orientation = o) } },
                    label = { Text(o.label) }
                )
            }
        }

        ToggleOptionRow("Fullscreen Mode", "Hide system bars for immersive apps", config.fullscreen) { v -> onUpdate { it.copy(fullscreen = v) } }
        ToggleOptionRow("Show Status Bar", "Visible when fullscreen is off", config.statusBarVisible) { v -> onUpdate { it.copy(statusBarVisible = v) } }
        ToggleOptionRow("Keep Screen Awake", "Prevent screen timeout while active", config.keepScreenAwake) { v -> onUpdate { it.copy(keepScreenAwake = v) } }
        ToggleOptionRow("Pull to Refresh", "Swipe down to reload web view", config.pullToRefresh) { v -> onUpdate { it.copy(pullToRefresh = v) } }
        ToggleOptionRow("Pinch Zoom Controls", "Allow user zoom inside WebView", config.zoomControls) { v -> onUpdate { it.copy(zoomControls = v) } }
        ToggleOptionRow("Hardware Back Navigation", "Navigate WebView history on Back", config.backNavigation) { v -> onUpdate { it.copy(backNavigation = v) } }
        ToggleOptionRow("Loading Indicator", "Show progress indicator during loads", config.loadingIndicator) { v -> onUpdate { it.copy(loadingIndicator = v) } }
        ToggleOptionRow("Custom Error Page", "Branded fallback when host fails", config.customErrorPage) { v -> onUpdate { it.copy(customErrorPage = v) } }
    }
}

@Composable
fun WizardStep4SplashDesigner(
    config: ProjectConfig,
    onUpdate: ((ProjectConfig) -> ProjectConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Splash Screen Designer", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        // Live Splash Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(parseHexColor(config.splashBgHex))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AppIconBadge(
                    initials = config.iconInitials,
                    bgHex = config.iconBgHex,
                    shape = config.iconShape,
                    imageUri = config.iconUri,
                    size = (config.splashLogoSizeDp.coerceIn(56, 110)).dp
                )
                if (config.splashShowAppName) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = config.appName,
                        color = parseHexColor(config.splashTextColorHex, Color.White),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (config.splashLoadingStyle != SplashLoadingStyle.NONE) {
                    Spacer(Modifier.height(12.dp))
                    StudioPillBadge(
                        text = "${config.splashLoadingStyle.label} • ${config.splashDurationMs}ms",
                        containerColor = Color.White.copy(alpha = 0.22f),
                        contentColor = Color.White
                    )
                }
            }
        }

        Text("Splash Background Color", style = MaterialTheme.typography.labelLarge)
        ColorSwatchRow(selectedHex = config.splashBgHex) { hex -> onUpdate { it.copy(splashBgHex = hex) } }

        Text("Splash Text Color", style = MaterialTheme.typography.labelLarge)
        ColorSwatchRow(selectedHex = config.splashTextColorHex) { hex -> onUpdate { it.copy(splashTextColorHex = hex) } }

        Text("Logo Size: ${config.splashLogoSizeDp}dp", style = MaterialTheme.typography.labelLarge)
        Slider(
            value = config.splashLogoSizeDp.toFloat(),
            onValueChange = { v -> onUpdate { it.copy(splashLogoSizeDp = v.toInt()) } },
            valueRange = 56f..128f
        )

        Text("Duration: ${config.splashDurationMs} ms", style = MaterialTheme.typography.labelLarge)
        Slider(
            value = config.splashDurationMs.toFloat(),
            onValueChange = { v -> onUpdate { it.copy(splashDurationMs = (v / 100).toInt() * 100) } },
            valueRange = 500f..3500f
        )

        Text("Loading Animation", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SplashLoadingStyle.entries.forEach { style ->
                FilterChip(
                    selected = config.splashLoadingStyle == style,
                    onClick = { onUpdate { it.copy(splashLoadingStyle = style) } },
                    label = { Text(style.label) }
                )
            }
        }

        ToggleOptionRow("Show App Name on Splash", "Displays app title beneath launcher emblem", config.splashShowAppName) { v ->
            onUpdate { it.copy(splashShowAppName = v) }
        }
    }
}

@Composable
fun WizardStep5NavigationMenus(
    config: ProjectConfig,
    onUpdate: ((ProjectConfig) -> ProjectConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Navigation & Menus", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "Configure native Android chrome bars and custom navigation labels.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        ToggleOptionRow("Top App Toolbar", "Native title bar with action buttons", config.topToolbarEnabled) { v ->
            onUpdate { it.copy(topToolbarEnabled = v) }
        }
        ToggleOptionRow("Bottom Navigation Bar", "Switch between key app sections", config.bottomNavEnabled) { v ->
            onUpdate { it.copy(bottomNavEnabled = v) }
        }
        ToggleOptionRow("Side Navigation Drawer", "Slide-out menu drawer", config.sideDrawerEnabled) { v ->
            onUpdate { it.copy(sideDrawerEnabled = v) }
        }

        Text("Toolbar Action Buttons", style = MaterialTheme.typography.labelLarge)
        ToggleOptionRow("Back Button", "Navigate back in WebView", config.navBackEnabled) { v -> onUpdate { it.copy(navBackEnabled = v) } }
        ToggleOptionRow("Home Button", "Return to start URL / index.html", config.navHomeEnabled) { v -> onUpdate { it.copy(navHomeEnabled = v) } }
        ToggleOptionRow("Refresh Button", "Reload current page", config.navRefreshEnabled) { v -> onUpdate { it.copy(navRefreshEnabled = v) } }
        ToggleOptionRow("Share Button", "Open native Android share sheet", config.navShareEnabled) { v -> onUpdate { it.copy(navShareEnabled = v) } }

        if (config.bottomNavEnabled || config.sideDrawerEnabled) {
            Text("Custom Navigation Items", style = MaterialTheme.typography.labelLarge)
            config.customNavItems.forEachIndexed { index, item ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = item.label,
                        onValueChange = { lbl ->
                            onUpdate { cur ->
                                val list = cur.customNavItems.toMutableList()
                                list[index] = item.copy(label = lbl)
                                cur.copy(customNavItems = list)
                            }
                        },
                        label = { Text("Label ${index + 1}") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = item.target,
                        onValueChange = { tgt ->
                            onUpdate { cur ->
                                val list = cur.customNavItems.toMutableList()
                                list[index] = item.copy(target = tgt)
                                cur.copy(customNavItems = list)
                            }
                        },
                        label = { Text("Route / URL") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    if (config.customNavItems.size < 5) {
                        onUpdate {
                            it.copy(customNavItems = it.customNavItems + NavItemConfig("Tab ${it.customNavItems.size + 1}", "star", "#tab"))
                        }
                    }
                }
            ) { Text("Add Nav Item") }
        }
    }
}

@Composable
fun WizardStep6WebsiteFeatures(
    config: ProjectConfig,
    onUpdate: ((ProjectConfig) -> ProjectConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Website & Offline Features", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        if (config.sourceType == SourceType.WEBSITE_URL) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Website URL apps load the live remote website. Dynamic backends, server-rendered routes, and authenticated sessions require an internet connection and cannot be guaranteed to work offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        ToggleOptionRow("Offline Fallback Error Page", "Friendly retry screen when offline", config.offlineErrorPage) { v -> onUpdate { it.copy(offlineErrorPage = v) } }
        ToggleOptionRow("Loading Progress Overlay", "Smooth top bar while pages load", config.loadingScreen) { v -> onUpdate { it.copy(loadingScreen = v) } }
        ToggleOptionRow("Native Download Handling", "Forward downloadable files to DownloadManager", config.downloadHandling) { v -> onUpdate { it.copy(downloadHandling = v) } }
        ToggleOptionRow("WebView File Upload (<input type=file>)", "Support file chooser inside WebView", config.fileUploadHandling) { v -> onUpdate { it.copy(fileUploadHandling = v) } }
        ToggleOptionRow("Internet Connectivity Detection", "Monitor ConnectivityManager network changes", config.connectivityCheck) { v -> onUpdate { it.copy(connectivityCheck = v) } }
        ToggleOptionRow("WebView HTTP Cache", "Cache static assets when headers permit", config.webViewCache) { v -> onUpdate { it.copy(webViewCache = v) } }
        ToggleOptionRow("Deep Links Support", "Handle custom URI scheme intents", config.deepLinksEnabled) { v -> onUpdate { it.copy(deepLinksEnabled = v) } }

        AnimatedVisibility(visible = config.deepLinksEnabled) {
            OutlinedTextField(
                value = config.deepLinkScheme,
                onValueChange = { s -> onUpdate { it.copy(deepLinkScheme = s.lowercase().filter { c -> c.isLetterOrDigit() }) } },
                label = { Text("Custom URI Scheme (e.g. htapro)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun ToggleOptionRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
