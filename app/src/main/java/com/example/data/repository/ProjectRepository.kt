package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.BuildDao
import com.example.data.local.BuildEntity
import com.example.data.local.ProjectDao
import com.example.data.local.ProjectEntity
import com.example.data.local.SettingsStore
import com.example.data.local.StudioSettings
import com.example.data.remote.BuildServerClient
import com.example.data.remote.HealthResponse
import com.example.data.remote.RemoteBuildRequest
import com.example.data.remote.RemoteBuildResponse
import com.example.data.remote.UrlProbeResult
import com.example.model.BuildFormat
import com.example.model.BuildStatus
import com.example.model.ProjectConfig
import com.example.model.SourceType
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.zip.ZipInputStream

data class ZipInspectionResult(
    val projectDir: File,
    val fileCount: Int,
    val indexRelativePath: String?,
    val detectedFramework: String,
    val entryNames: List<String>
)

class ProjectRepository(
    private val context: Context,
    private val projectDao: ProjectDao,
    private val buildDao: BuildDao,
    private val settingsStore: SettingsStore,
    private val serverClient: BuildServerClient = BuildServerClient()
) {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val configAdapter = moshi.adapter(ProjectConfig::class.java)

    val settingsFlow: Flow<StudioSettings> = settingsStore.settings

    val projectsFlow: Flow<List<ProjectConfig>> = projectDao.observeAllProjects().map { entities ->
        entities.mapNotNull { entity ->
            runCatching { configAdapter.fromJson(entity.configJson) }.getOrNull()
        }
    }

    val buildsFlow: Flow<List<BuildEntity>> = buildDao.observeAllBuilds()

    fun configToJson(config: ProjectConfig): String = configAdapter.toJson(config)

    suspend fun getProject(id: String): ProjectConfig? = withContext(Dispatchers.IO) {
        projectDao.getById(id)?.let { entity ->
            runCatching { configAdapter.fromJson(entity.configJson) }.getOrNull()
        }
    }

    suspend fun saveProject(config: ProjectConfig): ProjectConfig = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = config.id.ifBlank { UUID.randomUUID().toString() }
        val finalConfig = config.copy(id = id, updatedAt = now)
        val existing = projectDao.getById(id)
        val entity = ProjectEntity(
            id = id,
            appName = finalConfig.appName,
            packageName = finalConfig.packageName,
            versionName = finalConfig.versionName,
            versionCode = finalConfig.versionCode,
            sourceType = finalConfig.sourceType.name,
            configJson = configAdapter.toJson(finalConfig),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        projectDao.upsert(entity)
        finalConfig
    }

    suspend fun duplicateProject(id: String): ProjectConfig? = withContext(Dispatchers.IO) {
        val orig = getProject(id) ?: return@withContext null
        val copyId = UUID.randomUUID().toString()
        val copyName = "${orig.appName} Copy"
        val copyPkg = "${orig.packageName}copy"
        saveProject(
            orig.copy(
                id = copyId,
                appName = copyName,
                packageName = copyPkg,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun renameProject(id: String, newName: String): ProjectConfig? = withContext(Dispatchers.IO) {
        val orig = getProject(id) ?: return@withContext null
        saveProject(orig.copy(appName = newName.trim()))
    }

    suspend fun deleteProject(id: String) = withContext(Dispatchers.IO) {
        projectDao.deleteById(id)
        File(context.filesDir, "projects/$id").deleteRecursively()
    }

    suspend fun saveBuildRecord(record: BuildEntity) = withContext(Dispatchers.IO) {
        buildDao.upsert(record)
    }

    suspend fun deleteBuildRecord(id: String) = withContext(Dispatchers.IO) {
        buildDao.deleteById(id)
    }

    suspend fun updateBackendUrl(url: String) = settingsStore.updateBackendUrl(url)
    suspend fun updateDeveloperName(name: String) = settingsStore.updateDeveloperName(name)
    suspend fun updateDarkMode(enabled: Boolean) = settingsStore.updateDarkMode(enabled)
    suspend fun updateLimits(maxUploadMb: Int, timeoutSec: Int) = settingsStore.updateLimits(maxUploadMb, timeoutSec)

    suspend fun probeWebsiteUrl(url: String): UrlProbeResult = withContext(Dispatchers.IO) {
        serverClient.probeUrl(url)
    }

    suspend fun checkServerHealth(baseUrl: String): Result<HealthResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val api = serverClient.createApi(baseUrl)
            api.health()
        }
    }

    suspend fun importZipIntoProject(projectId: String, uri: Uri): ZipInspectionResult = withContext(Dispatchers.IO) {
        val targetDir = File(context.filesDir, "projects/$projectId/web").apply {
            deleteRecursively()
            mkdirs()
        }
        val canonicalRoot = targetDir.canonicalPath
        val extracted = mutableListOf<String>()
        var totalBytes = 0L
        val maxBytes = settingsStore.settings.first().maxUploadSizeMb * 1024L * 1024L

        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw.buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val cleanName = entry.name.replace('\\', '/')
                    if (cleanName.contains("..") || cleanName.startsWith("/")) {
                        throw SecurityException("Blocked unsafe ZIP entry path: $cleanName")
                    }
                    val outFile = File(targetDir, cleanName)
                    if (!outFile.canonicalPath.startsWith(canonicalRoot + File.separator) && outFile.canonicalPath != canonicalRoot) {
                        throw SecurityException("Blocked ZIP path traversal: $cleanName")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        outFile.outputStream().use { out ->
                            val buf = ByteArray(8192)
                            var read = zis.read(buf)
                            while (read != -1) {
                                totalBytes += read
                                if (totalBytes > maxBytes) {
                                    throw IllegalStateException("ZIP exceeds configured upload limit.")
                                }
                                out.write(buf, 0, read)
                                read = zis.read(buf)
                            }
                        }
                        extracted.add(cleanName)
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } ?: error("Unable to open ZIP stream")

        val indexPath = detectIndexHtml(extracted)
        val framework = detectFramework(targetDir, extracted)
        ZipInspectionResult(
            projectDir = targetDir,
            fileCount = extracted.size,
            indexRelativePath = indexPath,
            detectedFramework = framework,
            entryNames = extracted.take(40)
        )
    }

    suspend fun importMultipleFilesIntoProject(projectId: String, uris: List<Uri>): List<String> = withContext(Dispatchers.IO) {
        val targetDir = File(context.filesDir, "projects/$projectId/web").apply {
            deleteRecursively()
            mkdirs()
        }
        val names = mutableListOf<String>()
        uris.forEach { uri ->
            val fileName = resolveDisplayName(uri) ?: "file_${names.size}.html"
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val dest = File(targetDir, safeName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
                names.add(safeName)
            }
        }
        names
    }

    private fun resolveDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) return cursor.getString(idx)
        }
        return uri.lastPathSegment
    }

    private fun detectIndexHtml(entries: List<String>): String? {
        val direct = entries.firstOrNull { it.equals("index.html", ignoreCase = true) }
        if (direct != null) return direct
        val dist = entries.firstOrNull { it.endsWith("/dist/index.html", ignoreCase = true) || it.equals("dist/index.html", ignoreCase = true) }
        if (dist != null) return dist
        val build = entries.firstOrNull { it.endsWith("/build/index.html", ignoreCase = true) || it.equals("build/index.html", ignoreCase = true) }
        if (build != null) return build
        return entries.firstOrNull { it.endsWith("index.html", ignoreCase = true) }
    }

    private fun detectFramework(root: File, entries: List<String>): String {
        val pkgFile = entries.firstOrNull { it.equals("package.json", ignoreCase = true) || it.endsWith("/package.json") }
        if (pkgFile != null) {
            val content = runCatching { File(root, pkgFile).readText() }.getOrDefault("")
            return when {
                content.contains("\"vite\"") -> "Vite Build / Source"
                content.contains("\"react\"") -> "React Web Project"
                content.contains("\"vue\"") -> "Vue Web Project"
                else -> "Node.js Web Project"
            }
        }
        if (entries.any { it.contains("assets/") && it.endsWith(".js") }) return "Production Bundle"
        return "Static HTML/CSS/JS"
    }

    suspend fun triggerRemoteBuild(
        config: ProjectConfig,
        format: BuildFormat,
        sourceZipFile: File?
    ): Result<RemoteBuildResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = settingsStore.settings.first().backendBaseUrl
            require(baseUrl.isNotBlank()) { "Backend Server URL is not configured in Settings." }
            val api = serverClient.createApi(baseUrl)
            val created = api.startBuild(
                RemoteBuildRequest(
                    projectId = config.id.ifBlank { UUID.randomUUID().toString() },
                    format = format.name,
                    configJson = configAdapter.toJson(config)
                )
            )
            if (sourceZipFile != null && sourceZipFile.exists()) {
                val part = serverClient.createMultipartFile("bundle", sourceZipFile)
                api.uploadSourceBundle(created.jobId, part)
            } else {
                created
            }
        }
    }

    suspend fun pollRemoteBuild(jobId: String): Result<RemoteBuildResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = settingsStore.settings.first().backendBaseUrl
            val api = serverClient.createApi(baseUrl)
            api.getBuildStatus(jobId)
        }
    }

    suspend fun downloadRemoteArtifact(url: String, fileName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val out = File(context.filesDir, "builds/$fileName")
            serverClient.downloadFile(url, out)
        }
    }
}
