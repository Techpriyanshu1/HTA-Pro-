package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.remote.UrlProbeResult
import com.example.model.BuildFormat
import com.example.model.ProjectConfig
import com.example.ui.components.WizardStepProgress
import com.example.viewmodel.BuildExecutionState
import java.io.File

private val stepTitles = mapOf(
    1 to "App Info",
    2 to "Content Source",
    3 to "Display",
    4 to "Splash Screen",
    5 to "Navigation",
    6 to "Web Features",
    7 to "Native Bridge",
    8 to "App Icon",
    9 to "App Signing",
    10 to "Review",
    11 to "Build"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WizardContainerScreen(
    config: ProjectConfig,
    currentStep: Int,
    urlProbe: UrlProbeResult?,
    isProbingUrl: Boolean,
    backendUrl: String,
    buildState: BuildExecutionState,
    onBackToDashboard: () -> Unit,
    onSelectStep: (Int) -> Unit,
    onUpdateConfig: ((ProjectConfig) -> ProjectConfig) -> Unit,
    onSaveProject: () -> Unit,
    onProbeUrl: (String) -> Unit,
    onImportZip: (Uri) -> Unit,
    onImportFiles: (List<Uri>) -> Unit,
    onLaunchLiveRunner: () -> Unit,
    onBuildApk: () -> Unit,
    onBuildAab: () -> Unit,
    onExportBundle: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBuildResult: (String) -> Unit,
    onShareBundleFile: (File) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = config.appName.ifBlank { "New App Project" },
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackToDashboard) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to dashboard")
                    }
                },
                actions = {
                    IconButton(onClick = onLaunchLiveRunner, modifier = Modifier.testTag("wizard_preview_runner")) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Launch Live Runner")
                    }
                    IconButton(onClick = onSaveProject, modifier = Modifier.testTag("wizard_save_button")) {
                        Icon(Icons.Rounded.BookmarkAdded, contentDescription = "Save project")
                    }
                }
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (currentStep > 1) onSelectStep(currentStep - 1) else onBackToDashboard()
                        },
                        modifier = Modifier.weight(1f).testTag("wizard_prev_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (currentStep == 1) "Cancel" else "Previous")
                    }
                    if (currentStep < 11) {
                        Button(
                            onClick = {
                                onSaveProject()
                                onSelectStep(currentStep + 1)
                            },
                            modifier = Modifier.weight(1f).testTag("wizard_next_btn"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Continue")
                        }
                    } else {
                        Button(
                            onClick = { onBuildApk() },
                            modifier = Modifier.weight(1f).testTag("wizard_finish_build_btn"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                when (config.buildFormat) {
                                    BuildFormat.AAB -> "Build AAB"
                                    else -> "Build APK"
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            WizardStepProgress(
                currentStep = currentStep,
                stepTitle = stepTitles[currentStep] ?: "Wizard",
                onSelectStep = onSelectStep
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                when (currentStep) {
                    1 -> WizardStep1AppInfo(config, onUpdateConfig)
                    2 -> WizardStep2ContentSource(
                        config = config,
                        urlProbe = urlProbe,
                        isProbingUrl = isProbingUrl,
                        onUpdate = onUpdateConfig,
                        onProbeUrl = onProbeUrl,
                        onImportZip = onImportZip,
                        onImportFiles = onImportFiles
                    )
                    3 -> WizardStep3DisplaySettings(config, onUpdateConfig)
                    4 -> WizardStep4SplashDesigner(config, onUpdateConfig)
                    5 -> WizardStep5NavigationMenus(config, onUpdateConfig)
                    6 -> WizardStep6WebsiteFeatures(config, onUpdateConfig)
                    7 -> WizardStep7NativeFeatures(config, onUpdateConfig, onLaunchLiveRunner)
                    8 -> WizardStep8IconDesigner(config, onUpdateConfig)
                    9 -> WizardStep9AppSigning(config, onUpdateConfig)
                    10 -> WizardStep10Review(config, onUpdateConfig, onSelectStep)
                    11 -> WizardStep11BuildScreen(
                        config = config,
                        backendUrl = backendUrl,
                        buildState = buildState,
                        onBuildApk = onBuildApk,
                        onBuildAab = onBuildAab,
                        onExportBundle = onExportBundle,
                        onOpenSettings = onOpenSettings,
                        onOpenBuildResult = onOpenBuildResult,
                        onShareBundleFile = onShareBundleFile
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
