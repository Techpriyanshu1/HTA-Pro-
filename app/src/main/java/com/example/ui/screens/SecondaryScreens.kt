package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BuildEntity
import com.example.data.local.StudioSettings
import com.example.data.remote.HealthResponse
import com.example.model.BuildStatus
import com.example.model.IconShape
import com.example.model.TemplatePreset
import com.example.ui.components.AppIconBadge
import com.example.ui.components.StudioPillBadge
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun TemplatesScreen(
    templates: List<TemplatePreset>,
    onUseTemplate: (TemplatePreset) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("App Templates", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Launch faster with pre-configured native permissions, splash themes, and window.FreeApp code.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(templates, key = { it.id }) { tpl ->
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIconBadge(
                            initials = tpl.project.iconInitials,
                            bgHex = tpl.accentHex,
                            shape = tpl.project.iconShape,
                            size = 52.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            StudioPillBadge(
                                text = tpl.category,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(tpl.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(tpl.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(
                        onClick = { onUseTemplate(tpl) },
                        modifier = Modifier.fillMaxWidth().testTag("use_template_${tpl.id}"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Use Template")
                    }
                }
            }
        }
    }
}

@Composable
fun BuildsHistoryScreen(
    builds: List<BuildEntity>,
    onOpenBuild: (String) -> Unit,
    onDeleteBuild: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Build History", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Track genuine APK/AAB builds and exported Gradle project bundles.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (builds.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No builds yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Run a build from the 11-step wizard or export a Gradle bundle to see outputs here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(builds, key = { it.id }) { b ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                        .clickable { onOpenBuild(b.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconBadge(
                            initials = b.iconInitials,
                            bgHex = b.iconBgHex,
                            shape = IconShape.ROUNDED_SQUARE,
                            size = 48.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(b.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(b.packageName, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            val ok = b.status == BuildStatus.SUCCESS.name || b.status == BuildStatus.BUNDLE_EXPORTED.name
                            StudioPillBadge(
                                text = "${b.format} • ${b.status}",
                                containerColor = if (ok) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                                contentColor = if (ok) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        IconButton(onClick = { onDeleteBuild(b.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete build record")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: StudioSettings,
    serverHealth: Result<HealthResponse>?,
    onSaveBackendUrl: (String) -> Unit,
    onCheckServerHealth: (String) -> Unit,
    onSaveDeveloperName: (String) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onSaveLimits: (Int, Int) -> Unit
) {
    var urlInput by remember(settings.backendBaseUrl) { mutableStateOf(settings.backendBaseUrl) }
    var devInput by remember(settings.defaultDeveloperName) { mutableStateOf(settings.defaultDeveloperName) }
    var maxMbInput by remember(settings.maxUploadSizeMb) { mutableStateOf(settings.maxUploadSizeMb.toString()) }
    var timeoutInput by remember(settings.buildTimeoutSec) { mutableStateOf(settings.buildTimeoutSec.toString()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Studio Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Remote Android Build Worker", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Connect your deployed HTA Pro Node.js Backend + Docker Android SDK Worker to generate signed APKs and AABs over HTTP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Backend API URL (e.g. https://build.yourdomain.com)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_backend_url")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onSaveBackendUrl(urlInput) },
                            modifier = Modifier.weight(1f).testTag("settings_save_url_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Save URL") }
                        OutlinedButton(
                            onClick = { onCheckServerHealth(urlInput) },
                            enabled = urlInput.isNotBlank(),
                            modifier = Modifier.weight(1f).testTag("settings_test_url_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Verify Worker") }
                    }
                    serverHealth?.let { res ->
                        res.onSuccess { health ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.tertiary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Connected • Worker=${health.workerConnected} • SDK=${health.androidSdkAvailable}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }.onFailure { err ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(8.dp))
                                Text(err.message ?: "Connection failed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Defaults & Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = devInput,
                        onValueChange = { devInput = it },
                        label = { Text("Default Developer Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = { onSaveDeveloperName(devInput) }, shape = RoundedCornerShape(12.dp)) {
                        Text("Save Developer Name")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Dark Studio Theme", fontWeight = FontWeight.SemiBold)
                            Text("High-contrast night mode", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = settings.darkMode, onCheckedChange = onToggleDarkMode)
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Security & Build Limits", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = maxMbInput,
                            onValueChange = { maxMbInput = it.filter { c -> c.isDigit() } },
                            label = { Text("Max ZIP (MB)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = timeoutInput,
                            onValueChange = { timeoutInput = it.filter { c -> c.isDigit() } },
                            label = { Text("Timeout (sec)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onSaveLimits(maxMbInput.toIntOrNull() ?: 100, timeoutInput.toIntOrNull() ?: 300)
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Apply Limits")
                    }
                }
            }
        }
    }
}
