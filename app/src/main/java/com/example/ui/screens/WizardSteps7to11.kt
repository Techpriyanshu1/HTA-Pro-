package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TemplateCatalog
import com.example.model.BuildFormat
import com.example.model.IconShape
import com.example.model.ProjectConfig
import com.example.ui.components.AppIconBadge
import com.example.ui.components.ColorSwatchRow
import com.example.ui.components.StudioPillBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.BuildExecutionState

@Composable
fun WizardStep7NativeFeatures(
    config: ProjectConfig,
    onUpdate: ((ProjectConfig) -> ProjectConfig) -> Unit,
    onLaunchLiveRunner: () -> Unit
) {
    val f = config.nativeFeatures
    var showDocs by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Native Android Bridge", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "Expose window.FreeApp securely to trusted application content only. Hardware capabilities are checked dynamically on device.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Button(
            onClick = onLaunchLiveRunner,
            modifier = Modifier.fillMaxWidth().testTag("launch_live_runner_btn"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.PlayArrow, null)
            Spacer(Modifier.width(6.dp))
            Text("Test Real window.FreeApp in Live Runner")
        }

        ToggleOptionRow("1. Device Vibration", "window.FreeApp.vibrate()", f.vibration) { v ->
            onUpdate { it.copy(nativeFeatures = it.nativeFeatures.copy(vibration = v)) }
        }
        ToggleOptionRow("2. Local Notifications", "window.FreeApp.showNotification()", f.notifications) { v ->
            onUpdate { it.copy(nativeFeatures = it.nativeFeatures.copy(notifications = v)) }
        }
        ToggleOptionRow("3. Scheduled Reminders", "window.FreeApp.scheduleReminder()", f.reminders) { v ->
            onUpdate { it.copy(nativeFeatures = it.nativeFeatures.copy(reminders = v)) }
        }
        ToggleOptionRow("4. Camera Access", "window.FreeApp.openCamera()", f.camera) { v ->
            onUpdate { it.copy(nativeFeatures = it.nativeFeatures.copy(camera = v)) }
        }
        ToggleOptionRow("5. QR Code Scanner", "window.FreeApp.scanQrCode()", f.qrScanner) { v ->
            onUpdate { it.copy(nativeFeatures = it.nativeFeatures.copy(qrScanner = v)) }
        }
        ToggleOptionRow("6. Barcode Scanner", "window.FreeApp.scanBarcode()", f.barcodeScanner) { v ->
            onUpdate { it.copy(nativeFeatures = it.nativeFeatures.copy(barcodeScanner = v)) }
        }
        ToggleOptionRow("7. Biometric Auth", "window.FreeApp.authenticateBiometric()", f.biometric) { v ->
            onUpdate { it.copy(nativeFeatures = it.nativeFeatures.copy(biometric = v)) }
        }
        ToggleOptionRow("8. Location Access", "window.FreeApp.getLocation()", f.location) { v ->
            onUpdate { it.copy(nativeFeatures = it.nativeFeatures.copy(location = v)) }
        }
        ToggleOptionRow("9. NFC Availability & Ops", "window.FreeApp.getNfcStatus()", f.nfc) { v ->
            onUpdate { it.copy(nativeFeatures = it.nativeFeatures.copy(nfc = v)) }
        }
        ToggleOptionRow("10. File Saving", "window.FreeApp.saveFile()", f.fileSaving) { v ->
            onUpdate { it.copy(nativeFeatures = it.nativeFeatures.copy(fileSaving = v)) }
        }
        ToggleOptionRow("11. File & Text Sharing", "window.FreeApp.share()", f.fileSharing) { v ->
            onUpdate { it.copy(nativeFeatures = it.nativeFeatures.copy(fileSharing = v)) }
        }
        ToggleOptionRow("12. Device Information", "window.FreeApp.getDeviceInfo()", f.deviceInfo) { v ->
            onUpdate { it.copy(nativeFeatures = it.nativeFeatures.copy(deviceInfo = v)) }
        }

        OutlinedButton(
            onClick = { showDocs = !showDocs },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (showDocs) "Hide window.FreeApp API Docs" else "View All 12 JS Bridge Examples")
        }

        if (showDocs) {
            TemplateCatalog.freeAppDocs.forEach { doc ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(doc.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(doc.signature, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        Text(doc.description, style = MaterialTheme.typography.bodySmall)
                        Text("Example: ${doc.exampleCode}", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp)
                        Text(doc.permissionNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }
    }
}

@Composable
fun WizardStep8IconDesigner(
    config: ProjectConfig,
    onUpdate: ((ProjectConfig) -> ProjectConfig) -> Unit
) {
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            uri?.let { onUpdate { cur -> cur.copy(iconUri = it.toString()) } }
        }
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("App Icon Designer", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        // Launcher Preview Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AppIconBadge(
                    initials = config.iconInitials,
                    bgHex = config.iconBgHex,
                    shape = config.iconShape,
                    imageUri = config.iconUri,
                    size = 96.dp
                )
                Spacer(Modifier.height(10.dp))
                Text(config.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                StudioPillBadge(
                    text = "Generates mdpi, hdpi, xhdpi, xxhdpi, xxxhdpi",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.weight(1f).testTag("upload_icon_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, null)
                Spacer(Modifier.width(6.dp))
                Text("Upload Icon")
            }
            if (config.iconUri.isNotBlank()) {
                OutlinedButton(
                    onClick = { onUpdate { it.copy(iconUri = "") } },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Use Initials")
                }
            }
        }

        OutlinedTextField(
            value = config.iconInitials,
            onValueChange = { ini -> onUpdate { it.copy(iconInitials = ini.take(2).uppercase()) } },
            label = { Text("Generated Initials (1-2 chars)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Icon Background Color", style = MaterialTheme.typography.labelLarge)
        ColorSwatchRow(selectedHex = config.iconBgHex) { hex -> onUpdate { it.copy(iconBgHex = hex) } }

        Text("Launcher Mask Shape", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconShape.entries.forEach { shape ->
                FilterChip(
                    selected = config.iconShape == shape,
                    onClick = { onUpdate { it.copy(iconShape = shape) } },
                    label = { Text(shape.label) }
                )
            }
        }
    }
}

@Composable
fun WizardStep9AppSigning(
    config: ProjectConfig,
    onUpdate: ((ProjectConfig) -> ProjectConfig) -> Unit
) {
    val s = config.signingConfig
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Android App Signing", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Security, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                Spacer(Modifier.width(10.dp))
                Text(
                    "Private keystores and signing passwords are generated & encrypted on the build server and are never exposed in frontend code.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("AUTO_GENERATED" to "Auto App Keystore", "CUSTOM_KEYSTORE" to "Existing Backup Alias").forEach { (mode, label) ->
                FilterChip(
                    selected = s.mode == mode,
                    onClick = { onUpdate { it.copy(signingConfig = it.signingConfig.copy(mode = mode)) } },
                    label = { Text(label) }
                )
            }
        }

        OutlinedTextField(
            value = s.keyAlias,
            onValueChange = { a ->
                onUpdate {
                    it.copy(
                        signingConfig = it.signingConfig.copy(
                            keyAlias = a.trim(),
                            isValidated = a.trim().length >= 3
                        )
                    )
                }
            },
            label = { Text("Key Alias") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("input_key_alias")
        )

        OutlinedTextField(
            value = s.organization,
            onValueChange = { org -> onUpdate { it.copy(signingConfig = it.signingConfig.copy(organization = org)) } },
            label = { Text("Certificate Organization (O)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = s.validityYears.toString(),
                onValueChange = { raw ->
                    val yrs = raw.filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 50) ?: 25
                    onUpdate { it.copy(signingConfig = it.signingConfig.copy(validityYears = yrs)) }
                },
                label = { Text("Validity (Years)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = s.countryCode,
                onValueChange = { cc -> onUpdate { it.copy(signingConfig = it.signingConfig.copy(countryCode = cc.take(2).uppercase())) } },
                label = { Text("Country (C)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.VerifiedUser, null, tint = MaterialTheme.colorScheme.tertiary)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Signing Configuration Validated", fontWeight = FontWeight.Bold)
                    Text(
                        "Consistent update signing locked for ${config.packageName} • Alias: ${s.keyAlias}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun WizardStep10Review(
    config: ProjectConfig,
    onUpdate: ((ProjectConfig) -> ProjectConfig) -> Unit,
    onJumpToStep: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Review Project", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
        ) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIconBadge(
                    initials = config.iconInitials,
                    bgHex = config.iconBgHex,
                    shape = config.iconShape,
                    imageUri = config.iconUri,
                    size = 64.dp
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(config.appName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(config.packageName, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("v${config.versionName} (code ${config.versionCode})", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { onJumpToStep(1) }) {
                    Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
            }
        }

        ReviewRow("Content Source", config.sourceType.label, 2, onJumpToStep)
        ReviewRow("Display & Chrome", "${config.orientation.label}, PullToRefresh=${config.pullToRefresh}", 3, onJumpToStep)
        ReviewRow("Splash Screen", "${config.splashDurationMs}ms • ${config.splashLoadingStyle.label}", 4, onJumpToStep)
        ReviewRow("Navigation", "Top=${config.topToolbarEnabled}, Bottom=${config.bottomNavEnabled}, Drawer=${config.sideDrawerEnabled}", 5, onJumpToStep)
        ReviewRow(
            "Native Bridge",
            listOfNotNull(
                if (config.nativeFeatures.vibration) "Vibrate" else null,
                if (config.nativeFeatures.notifications) "Notify" else null,
                if (config.nativeFeatures.qrScanner) "QR" else null,
                if (config.nativeFeatures.biometric) "Biometric" else null,
                if (config.nativeFeatures.location) "Location" else null,
                if (config.nativeFeatures.nfc) "NFC" else null
            ).joinToString(", ").ifBlank { "Minimal" },
            7,
            onJumpToStep
        )
        ReviewRow("Signing", "${config.signingConfig.mode} (${config.signingConfig.keyAlias})", 9, onJumpToStep)

        Text("Target Output Formats", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BuildFormat.entries.forEach { fmt ->
                FilterChip(
                    selected = config.buildFormat == fmt,
                    onClick = { onUpdate { it.copy(buildFormat = fmt) } },
                    label = { Text(fmt.label) }
                )
            }
        }
    }
}

@Composable
private fun ReviewRow(
    title: String,
    value: String,
    step: Int,
    onJump: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
        TextButton(onClick = { onJump(step) }) { Text("Edit") }
    }
}

@Composable
fun WizardStep11BuildScreen(
    config: ProjectConfig,
    backendUrl: String,
    buildState: BuildExecutionState,
    onBuildApk: () -> Unit,
    onBuildAab: () -> Unit,
    onExportBundle: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBuildResult: (String) -> Unit,
    onShareBundleFile: (java.io.File) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Build Android Package", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onBuildApk,
                enabled = buildState !is BuildExecutionState.Running,
                modifier = Modifier.weight(1f).testTag("build_apk_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Build, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("BUILD APK")
            }
            OutlinedButton(
                onClick = onBuildAab,
                enabled = buildState !is BuildExecutionState.Running,
                modifier = Modifier.weight(1f).testTag("build_aab_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("BUILD AAB")
            }
        }

        OutlinedButton(
            onClick = onExportBundle,
            enabled = buildState !is BuildExecutionState.Running,
            modifier = Modifier.fillMaxWidth().testTag("export_bundle_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.Archive, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Export Complete Gradle Wrapper Project (.zip)")
        }

        if (backendUrl.isBlank()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        Spacer(Modifier.width(8.dp))
                        Text("On-Device APK Engine Ready", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                    Text(
                        "Tap BUILD APK to compile, package, and sign a real installable Android APK directly on your device using RSA-2048 + apksig v1/v2/v3. Connect a Docker Build Worker in Settings for .aab App Bundles.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    TextButton(onClick = onOpenSettings) {
                        Text("Configure Remote Docker Worker (Optional)")
                    }
                }
            }
        }

        when (buildState) {
            BuildExecutionState.Idle -> Unit
            is BuildExecutionState.Running -> {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.5.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(buildState.stepMessage, fontWeight = FontWeight.SemiBold)
                        }
                        LogsTerminalBox(buildState.logs)
                    }
                }
            }
            is BuildExecutionState.Succeeded -> {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                            Spacer(Modifier.width(8.dp))
                            Text("Genuine Signed Build Complete!", fontWeight = FontWeight.Bold)
                        }
                        LogsTerminalBox(buildState.logs)
                        Button(
                            onClick = { onOpenBuildResult(buildState.buildId) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open Build Result & Download APK")
                        }
                    }
                }
            }
            is BuildExecutionState.BundleExported -> {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Gradle Android Project Bundle Exported!", fontWeight = FontWeight.Bold)
                        Text(
                            "${buildState.zipFile.name} (${buildState.zipFile.length() / 1024} KB) includes MainActivity.java, FreeAppBridge.java, mipmap launcher PNGs, and assets.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onShareBundleFile(buildState.zipFile) }, modifier = Modifier.weight(1f)) {
                                Text("Share ZIP")
                            }
                            OutlinedButton(onClick = { onOpenBuildResult(buildState.buildId) }, modifier = Modifier.weight(1f)) {
                                Text("Build Summary")
                            }
                        }
                    }
                }
            }
            is BuildExecutionState.Error -> {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(buildState.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                        Text(buildState.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                        if (buildState.logs.isNotEmpty()) LogsTerminalBox(buildState.logs)
                    }
                }
            }
        }
    }
}

@Composable
private fun LogsTerminalBox(logs: List<String>) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF111827))
            .padding(12.dp)
    ) {
        Text(
            text = logs.takeLast(20).joinToString("\n"),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            color = Color(0xFF10B981)
        )
    }
}
