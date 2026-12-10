package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.BuildEntity
import com.example.data.local.SettingsStore
import com.example.data.local.StudioSettings
import com.example.data.local.TemplateCatalog
import com.example.data.remote.HealthResponse
import com.example.data.remote.UrlProbeResult
import com.example.data.repository.ProjectRepository
import com.example.export.GradleBundleExporter
import com.example.model.BuildFormat
import com.example.model.BuildStatus
import com.example.model.PackageValidator
import com.example.model.ProjectConfig
import com.example.model.SourceType
import com.example.model.TemplatePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface BuildExecutionState {
    data object Idle : BuildExecutionState
    data class Running(val jobId: String, val stepMessage: String, val logs: List<String>) : BuildExecutionState
    data class Succeeded(val buildId: String, val logs: List<String>) : BuildExecutionState
    data class BundleExported(val zipFile: File, val buildId: String) : BuildExecutionState
    data class Error(val title: String, val detail: String, val logs: List<String> = emptyList()) : BuildExecutionState
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val repository = ProjectRepository(
        context = application,
        projectDao = db.projectDao(),
        buildDao = db.buildDao(),
        settingsStore = SettingsStore(application)
    )

    val projects: StateFlow<List<ProjectConfig>> = repository.projectsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val builds: StateFlow<List<BuildEntity>> = repository.buildsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val settings: StateFlow<StudioSettings> = repository.settingsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), StudioSettings()
    )

    val templates: List<TemplatePreset> = TemplateCatalog.templates

    private val _wizardProject = MutableStateFlow(ProjectConfig(id = UUID.randomUUID().toString()))
    val wizardProject: StateFlow<ProjectConfig> = _wizardProject.asStateFlow()

    private val _currentStep = MutableStateFlow(1)
    val currentStep: StateFlow<Int> = _currentStep.asStateFlow()

    private val _urlProbe = MutableStateFlow<UrlProbeResult?>(null)
    val urlProbe: StateFlow<UrlProbeResult?> = _urlProbe.asStateFlow()

    private val _isProbingUrl = MutableStateFlow(false)
    val isProbingUrl: StateFlow<Boolean> = _isProbingUrl.asStateFlow()

    private val _serverHealth = MutableStateFlow<Result<HealthResponse>?>(null)
    val serverHealth: StateFlow<Result<HealthResponse>?> = _serverHealth.asStateFlow()

    private val _buildState = MutableStateFlow<BuildExecutionState>(BuildExecutionState.Idle)
    val buildState: StateFlow<BuildExecutionState> = _buildState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun startNewProject(sourceType: SourceType = SourceType.HTML_CODE) {
        val devName = settings.value.defaultDeveloperName.ifBlank { "AppForge Developer" }
        val appName = when (sourceType) {
            SourceType.WEBSITE_URL -> "My Web App"
            SourceType.ZIP_ARCHIVE -> "My Bundle App"
            SourceType.HTML_FILES -> "My HTML App"
            SourceType.FOLDER_UPLOAD -> "My Folder App"
            else -> "My Application"
        }
        _wizardProject.value = ProjectConfig(
            id = UUID.randomUUID().toString(),
            appName = appName,
            developerName = devName,
            packageName = PackageValidator.suggestPackageName(appName, devName),
            iconInitials = PackageValidator.suggestInitials(appName),
            sourceType = sourceType
        )
        _currentStep.value = 1
        _urlProbe.value = null
        _buildState.value = BuildExecutionState.Idle
    }

    fun openProject(config: ProjectConfig, step: Int = 1) {
        _wizardProject.value = config
        _currentStep.value = step.coerceIn(1, 11)
        _urlProbe.value = null
        _buildState.value = BuildExecutionState.Idle
    }

    fun applyTemplate(preset: TemplatePreset) {
        val cloned = preset.project.copy(
            id = UUID.randomUUID().toString(),
            updatedAt = System.currentTimeMillis()
        )
        _wizardProject.value = cloned
        _currentStep.value = 1
        _buildState.value = BuildExecutionState.Idle
        viewModelScope.launch { repository.saveProject(cloned) }
    }

    fun updateWizard(transform: (ProjectConfig) -> ProjectConfig) {
        _wizardProject.value = transform(_wizardProject.value)
    }

    fun setStep(step: Int) {
        _currentStep.value = step.coerceIn(1, 11)
    }

    fun saveCurrentProject(silent: Boolean = false) {
        viewModelScope.launch {
            val saved = repository.saveProject(_wizardProject.value)
            _wizardProject.value = saved
            if (!silent) _statusBanner.value = "Saved '${saved.appName}'"
        }
    }

    fun duplicateProject(id: String) {
        viewModelScope.launch {
            val copy = repository.duplicateProject(id)
            if (copy != null) _statusBanner.value = "Duplicated as '${copy.appName}'"
        }
    }

    fun renameProject(id: String, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            repository.renameProject(id, newName)
            _statusBanner.value = "Renamed project to '${newName.trim()}'"
        }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch {
            repository.deleteProject(id)
            _statusBanner.value = "Project deleted"
        }
    }

    fun probeUrl(url: String) {
        if (!PackageValidator.isSafeExternalUrl(url)) {
            _urlProbe.value = UrlProbeResult(false, 0, "Invalid or unsafe URL", 0)
            return
        }
        viewModelScope.launch {
            _isProbingUrl.value = true
            _urlProbe.value = repository.probeWebsiteUrl(url)
            _isProbingUrl.value = false
        }
    }

    fun importZip(uri: Uri) {
        val projectId = _wizardProject.value.id.ifBlank { UUID.randomUUID().toString() }
        viewModelScope.launch {
            runCatching {
                repository.importZipIntoProject(projectId, uri)
            }.onSuccess { result ->
                _wizardProject.value = _wizardProject.value.copy(
                    id = projectId,
                    sourceType = SourceType.ZIP_ARCHIVE,
                    attachedFiles = result.entryNames,
                    localBundlePath = result.projectDir.absolutePath,
                    detectedFramework = result.detectedFramework,
                    indexFileFound = result.indexRelativePath != null
                )
                repository.saveProject(_wizardProject.value)
                _statusBanner.value = "Extracted ${result.fileCount} files (${result.detectedFramework})"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Failed to inspect ZIP archive"
            }
        }
    }

    fun importMultipleFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val projectId = _wizardProject.value.id.ifBlank { UUID.randomUUID().toString() }
        viewModelScope.launch {
            runCatching {
                repository.importMultipleFilesIntoProject(projectId, uris)
            }.onSuccess { names ->
                val hasIndex = names.any { it.equals("index.html", ignoreCase = true) }
                _wizardProject.value = _wizardProject.value.copy(
                    id = projectId,
                    sourceType = SourceType.HTML_FILES,
                    attachedFiles = names,
                    detectedFramework = "Multi-file HTML (${names.size} files)",
                    indexFileFound = hasIndex
                )
                repository.saveProject(_wizardProject.value)
                _statusBanner.value = "Imported ${names.size} files"
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Failed to import files"
            }
        }
    }

    fun exportGradleProjectBundle() {
        viewModelScope.launch {
            val saved = repository.saveProject(_wizardProject.value)
            _wizardProject.value = saved
            val start = System.currentTimeMillis()
            runCatching {
                withContext(Dispatchers.IO) {
                    GradleBundleExporter.exportGradleProjectZip(getApplication(), saved)
                }
            }.onSuccess { zipFile ->
                val buildId = UUID.randomUUID().toString()
                val entity = BuildEntity(
                    id = buildId,
                    projectId = saved.id,
                    appName = saved.appName,
                    packageName = saved.packageName,
                    versionName = saved.versionName,
                    versionCode = saved.versionCode,
                    format = "GRADLE_BUNDLE",
                    status = BuildStatus.BUNDLE_EXPORTED.name,
                    fileName = zipFile.name,
                    fileSizeBytes = zipFile.length(),
                    minSdk = 24,
                    targetSdk = 35,
                    signingSummary = "Ready for local or CI Gradle signing",
                    durationMs = System.currentTimeMillis() - start,
                    downloadUrl = "",
                    aabDownloadUrl = "",
                    localFilePath = zipFile.absolutePath,
                    logs = "Generated Android Gradle project bundle\nIncluded FreeAppBridge.java & mipmap launcher PNGs\nOutput: ${zipFile.name} (${zipFile.length()} bytes)",
                    iconInitials = saved.iconInitials,
                    iconBgHex = saved.iconBgHex,
                    createdAt = System.currentTimeMillis()
                )
                repository.saveBuildRecord(entity)
                _buildState.value = BuildExecutionState.BundleExported(zipFile, buildId)
            }.onFailure { err ->
                _buildState.value = BuildExecutionState.Error(
                    title = "Bundle Export Failed",
                    detail = err.message ?: "Unable to package Android project ZIP"
                )
            }
        }
    }

    fun startRemoteBuild(format: BuildFormat) {
        viewModelScope.launch {
            val saved = repository.saveProject(_wizardProject.value.copy(buildFormat = format))
            _wizardProject.value = saved

            val backendUrl = settings.value.backendBaseUrl
            if (backendUrl.isBlank()) {
                if (format == BuildFormat.APK) {
                    val liveLogs = mutableListOf<String>()
                    _buildState.value = BuildExecutionState.Running(
                        jobId = "local",
                        stepMessage = "Building signed APK on device...",
                        logs = listOf("[engine] Starting On-Device APK Packager & apksig Signer...")
                    )
                    val localResult = runCatching {
                        withContext(Dispatchers.IO) {
                            com.example.apk.OnDeviceApkBuilder.buildSignedApk(getApplication(), saved) { msg ->
                                liveLogs.add(msg)
                                _buildState.value = BuildExecutionState.Running(
                                    jobId = "local",
                                    stepMessage = msg,
                                    logs = liveLogs.toList()
                                )
                            }
                        }
                    }
                    localResult.onSuccess { res ->
                        val buildId = UUID.randomUUID().toString()
                        val entity = BuildEntity(
                            id = buildId,
                            projectId = saved.id,
                            appName = saved.appName,
                            packageName = saved.packageName,
                            versionName = saved.versionName,
                            versionCode = saved.versionCode,
                            format = "APK",
                            status = BuildStatus.SUCCESS.name,
                            fileName = res.apkFile.name,
                            fileSizeBytes = res.apkFile.length(),
                            minSdk = 24,
                            targetSdk = 35,
                            signingSummary = res.signingSummary,
                            durationMs = res.durationMs,
                            downloadUrl = "",
                            aabDownloadUrl = "",
                            localFilePath = res.apkFile.absolutePath,
                            logs = res.logs.joinToString("\n"),
                            iconInitials = saved.iconInitials,
                            iconBgHex = saved.iconBgHex,
                            createdAt = System.currentTimeMillis()
                        )
                        repository.saveBuildRecord(entity)
                        _buildState.value = BuildExecutionState.Succeeded(buildId, res.logs)
                    }.onFailure { err ->
                        _buildState.value = BuildExecutionState.Error(
                            title = "On-Device APK Build Failed",
                            detail = err.message ?: "Unable to package and sign APK",
                            logs = liveLogs + "[error] ${err.message}"
                        )
                    }
                } else {
                    _buildState.value = BuildExecutionState.Error(
                        title = "Remote Worker Required for AAB",
                        detail = "Signed .aab App Bundles require Gradle bundleRelease on the Docker Android Build Worker (configure Backend URL in Settings), or use BUILD APK to compile a signed APK directly on this device.",
                        logs = listOf(
                            "[info] On-device builder supports signed APK directly.",
                            "[info] For Play Store .aab bundles, connect your Docker Android Worker in Settings."
                        )
                    )
                }
                return@launch
            }

            _buildState.value = BuildExecutionState.Running(
                jobId = "pending",
                stepMessage = "Packaging source & submitting build job to worker...",
                logs = listOf("[client] Packaging Android WebView source bundle...")
            )

            val bundleZip = runCatching {
                withContext(Dispatchers.IO) {
                    GradleBundleExporter.exportGradleProjectZip(getApplication(), saved)
                }
            }.getOrNull()

            val startResp = repository.triggerRemoteBuild(saved, format, bundleZip)
            startResp.onFailure { err ->
                _buildState.value = BuildExecutionState.Error(
                    title = "Build Server Unreachable",
                    detail = err.message ?: "Could not connect to $backendUrl",
                    logs = listOf("[error] ${err.message}")
                )
                return@launch
            }

            val job = startResp.getOrThrow()
            val startTime = System.currentTimeMillis()
            var latest = job
            var attempts = 0

            while (latest.status in listOf("QUEUED", "BUILDING") && attempts < 120) {
                _buildState.value = BuildExecutionState.Running(
                    jobId = latest.jobId,
                    stepMessage = latest.message.ifBlank { "Compiling Android resources & signing..." },
                    logs = latest.logs
                )
                delay(2000)
                val poll = repository.pollRemoteBuild(latest.jobId)
                if (poll.isSuccess) {
                    latest = poll.getOrThrow()
                }
                attempts++
            }

            if (latest.status == "SUCCESS") {
                val buildId = latest.jobId
                val entity = BuildEntity(
                    id = buildId,
                    projectId = saved.id,
                    appName = saved.appName,
                    packageName = saved.packageName,
                    versionName = saved.versionName,
                    versionCode = saved.versionCode,
                    format = format.name,
                    status = BuildStatus.SUCCESS.name,
                    fileName = latest.apkFileName ?: "${saved.packageName}-${saved.versionName}.apk",
                    fileSizeBytes = latest.fileSizeBytes,
                    minSdk = 24,
                    targetSdk = 35,
                    signingSummary = latest.signingFingerprint ?: "Signed Release (${saved.signingConfig.keyAlias})",
                    durationMs = latest.durationMs.takeIf { it > 0 } ?: (System.currentTimeMillis() - startTime),
                    downloadUrl = latest.apkDownloadUrl.orEmpty(),
                    aabDownloadUrl = latest.aabDownloadUrl.orEmpty(),
                    localFilePath = "",
                    logs = latest.logs.joinToString("\n"),
                    iconInitials = saved.iconInitials,
                    iconBgHex = saved.iconBgHex,
                    createdAt = System.currentTimeMillis()
                )
                repository.saveBuildRecord(entity)
                _buildState.value = BuildExecutionState.Succeeded(buildId, latest.logs)
            } else {
                val errMsg = latest.error ?: latest.message.ifBlank { "Build timed out or failed on worker." }
                val failId = latest.jobId
                repository.saveBuildRecord(
                    BuildEntity(
                        id = failId,
                        projectId = saved.id,
                        appName = saved.appName,
                        packageName = saved.packageName,
                        versionName = saved.versionName,
                        versionCode = saved.versionCode,
                        format = format.name,
                        status = BuildStatus.FAILED.name,
                        fileName = "",
                        fileSizeBytes = 0L,
                        minSdk = 24,
                        targetSdk = 35,
                        signingSummary = "Failed",
                        durationMs = System.currentTimeMillis() - startTime,
                        downloadUrl = "",
                        aabDownloadUrl = "",
                        localFilePath = "",
                        logs = (latest.logs + "[error] $errMsg").joinToString("\n"),
                        iconInitials = saved.iconInitials,
                        iconBgHex = saved.iconBgHex,
                        createdAt = System.currentTimeMillis()
                    )
                )
                _buildState.value = BuildExecutionState.Error(
                    title = "Android Build Failed",
                    detail = errMsg,
                    logs = latest.logs
                )
            }
        }
    }

    fun checkServerHealth(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            _serverHealth.value = repository.checkServerHealth(url)
        }
    }

    fun updateBackendUrl(url: String) {
        viewModelScope.launch {
            repository.updateBackendUrl(url)
            _statusBanner.value = "Updated Build Server URL"
        }
    }

    fun updateDeveloperName(name: String) {
        viewModelScope.launch {
            repository.updateDeveloperName(name)
            _statusBanner.value = "Saved default developer name"
        }
    }

    fun updateDarkMode(enabled: Boolean) {
        viewModelScope.launch { repository.updateDarkMode(enabled) }
    }

    fun updateLimits(maxMb: Int, timeoutSec: Int) {
        viewModelScope.launch {
            repository.updateLimits(maxMb, timeoutSec)
            _statusBanner.value = "Updated build limits"
        }
    }

    fun deleteBuild(id: String) {
        viewModelScope.launch { repository.deleteBuildRecord(id) }
    }
}
