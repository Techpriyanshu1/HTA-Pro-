package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.local.BuildEntity
import com.example.model.BuildStatus
import com.example.model.IconShape
import com.example.ui.components.AppIconBadge
import com.example.ui.components.QrCodeGenerator
import com.example.ui.components.StudioPillBadge
import com.example.ui.theme.JetBrainsMonoFamily
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuildResultScreen(
    build: BuildEntity?,
    onBack: () -> Unit,
    onBuildAgain: (String) -> Unit
) {
    val context = LocalContext.current
    val isApkFile = build?.localFilePath?.endsWith(".apk", ignoreCase = true) == true
    val mimeType = if (isApkFile) "application/vnd.android.package-archive" else "application/zip"

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(mimeType),
        onResult = { destUri ->
            if (destUri != null && build != null && build.localFilePath.isNotBlank()) {
                val src = File(build.localFilePath)
                if (src.exists()) {
                    context.contentResolver.openOutputStream(destUri)?.use { out ->
                        src.inputStream().use { it.copyTo(out) }
                    }
                }
            }
        }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Build Result", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (build == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Build record not found.")
            }
            return@Scaffold
        }

        val localFile = File(build.localFilePath)
        val hasLocalFile = build.localFilePath.isNotBlank() && localFile.exists()
        val qrContent = build.downloadUrl.ifBlank {
            "appforge://apk/${build.packageName}/${build.versionName}/${build.fileName}"
        }
        val qrBitmap = remember(qrContent) { QrCodeGenerator.generate(qrContent, 420) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIconBadge(
                            initials = build.iconInitials,
                            bgHex = build.iconBgHex,
                            shape = IconShape.ROUNDED_SQUARE,
                            size = 64.dp
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            val isApkReady = build.status == BuildStatus.SUCCESS.name
                            val isBundle = build.status == BuildStatus.BUNDLE_EXPORTED.name
                            StudioPillBadge(
                                text = when {
                                    isApkReady -> "APK READY"
                                    isBundle -> "GRADLE BUNDLE READY"
                                    else -> "BUILD FAILED"
                                },
                                containerColor = if (isApkReady || isBundle) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                                contentColor = if (isApkReady || isBundle) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(build.appName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(build.packageName, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    ResultSpecRow("File Name", build.fileName.ifBlank { "N/A" })
                    ResultSpecRow("File Size", if (build.fileSizeBytes > 0) "${build.fileSizeBytes / 1024} KB" else "N/A")
                    ResultSpecRow("Version", "${build.versionName} (${build.versionCode})")
                    ResultSpecRow("SDK Range", "Min SDK ${build.minSdk} • Target SDK ${build.targetSdk}")
                    ResultSpecRow("Signing Info", build.signingSummary)
                    ResultSpecRow("Build Duration", "${(build.durationMs / 1000.0)}s")
                }
            }

            if (qrBitmap != null) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            if (build.downloadUrl.isNotBlank()) "Scan to Download APK" else "Build Verification QR",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(10.dp))
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "QR code for build",
                            modifier = Modifier.size(160.dp).clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            qrContent,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Install APK + Save APK/Bundle
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isApkFile && hasLocalFile) {
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                                val settingsIntent = Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(settingsIntent)
                            } else {
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", localFile)
                                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, "application/vnd.android.package-archive")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(installIntent)
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("install_apk_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.InstallMobile, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Install APK")
                    }
                } else if (build.downloadUrl.isNotBlank()) {
                    Button(
                        onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(build.downloadUrl))) },
                        modifier = Modifier.weight(1f).testTag("download_apk_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Download APK")
                    }
                }

                if (hasLocalFile) {
                    OutlinedButton(
                        onClick = { saveDocumentLauncher.launch(build.fileName.ifBlank { "htapro_app.apk" }) },
                        modifier = Modifier.weight(1f).testTag("save_build_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.SaveAlt, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isApkFile) "Save APK" else "Save ZIP")
                    }
                }
            }

            if (build.aabDownloadUrl.isNotBlank()) {
                OutlinedButton(
                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(build.aabDownloadUrl))) },
                    modifier = Modifier.fillMaxWidth().testTag("download_aab_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Download AAB")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        if (hasLocalFile) {
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", localFile)
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = mimeType
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share ${build.fileName}"))
                        } else if (build.downloadUrl.isNotBlank()) {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Download ${build.appName} APK: ${build.downloadUrl}")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share APK Link"))
                        }
                    },
                    enabled = hasLocalFile || build.downloadUrl.isNotBlank(),
                    modifier = Modifier.weight(1f).testTag("share_apk_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share APK")
                }

                OutlinedButton(
                    onClick = { onBuildAgain(build.projectId) },
                    modifier = Modifier.weight(1f).testTag("build_again_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Build Again")
                }
            }

            if (build.logs.isNotBlank()) {
                Text("Build Output Logs", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF111827))
                        .padding(12.dp)
                ) {
                    Text(
                        text = build.logs,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = Color(0xFF10B981)
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultSpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}
