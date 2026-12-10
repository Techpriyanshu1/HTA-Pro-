package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.bridge.BridgeActionHost
import com.example.bridge.FreeAppBridge
import com.example.model.ExternalLinkPolicy
import com.example.model.ProjectConfig
import com.example.model.SourceType
import com.example.ui.components.AppIconBadge
import com.example.ui.components.parseHexColor
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.delay
import java.io.File

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveRunnerScreen(
    config: ProjectConfig,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var showSplash by remember { mutableStateOf(true) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val bridgeLogs = remember { mutableStateListOf("Live Runner initialized for ${config.packageName}") }

    LaunchedEffect(config.id) {
        delay(config.splashDurationMs.coerceIn(400, 2200).toLong())
        showSplash = false
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            bridgeLogs.add("Runtime permission ${if (granted) "GRANTED" else "DENIED"} by user")
        }
    )

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview(),
        onResult = { bmp ->
            bridgeLogs.add(if (bmp != null) "Camera captured preview (${bmp.width}x${bmp.height})" else "Camera cancelled")
        }
    )

    val bridgeHost = remember {
        object : BridgeActionHost {
            override fun onRequestCamera(mode: String) {
                bridgeLogs.add("Opening camera for mode=$mode")
                cameraLauncher.launch(null)
            }

            override fun onRequestBiometric(reason: String) {
                val act = context as? FragmentActivity
                if (act == null) {
                    bridgeLogs.add("Biometric prompt requires FragmentActivity host")
                    return
                }
                val executor = ContextCompat.getMainExecutor(context)
                val prompt = BiometricPrompt(
                    act,
                    executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            bridgeLogs.add("Biometric authentication SUCCEEDED")
                        }

                        override fun onAuthenticationFailed() {
                            bridgeLogs.add("Biometric authentication FAILED")
                        }
                    }
                )
                val info = BiometricPrompt.PromptInfo.Builder()
                    .setTitle(config.appName)
                    .setSubtitle(reason)
                    .setNegativeButtonText("Cancel")
                    .build()
                prompt.authenticate(info)
            }

            override fun onRequestPermission(permission: String, featureLabel: String) {
                bridgeLogs.add("Requesting $featureLabel permission ($permission)")
                permissionLauncher.launch(permission)
            }

            override fun onBridgeLog(message: String) {
                bridgeLogs.add(message)
            }
        }
    }

    val trustedHost = remember(config.websiteUrl) {
        runCatching { Uri.parse(config.websiteUrl).host?.lowercase() }.getOrNull()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(config.appName, fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = parseHexColor(config.statusBarColorHex),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close preview")
                    }
                },
                actions = {
                    if (config.navRefreshEnabled) {
                        IconButton(onClick = { webViewRef?.reload() }) {
                            Icon(Icons.Rounded.Refresh, "Reload")
                        }
                    }
                    if (config.navShareEnabled) {
                        IconButton(onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Check out ${config.appName}")
                            }
                            context.startActivity(Intent.createChooser(intent, "Share"))
                        }) {
                            Icon(Icons.Rounded.Share, "Share")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (config.bottomNavEnabled && config.customNavItems.isNotEmpty()) {
                NavigationBar {
                    config.customNavItems.take(4).forEach { item ->
                        NavigationBarItem(
                            selected = false,
                            onClick = {
                                bridgeLogs.add("Nav tapped: ${item.label} -> ${item.target}")
                            },
                            icon = { Icon(Icons.Rounded.Home, contentDescription = item.label) },
                            label = { Text(item.label) }
                        )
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
            if (config.loadingIndicator && pageProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { pageProgress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewRef = this
                            settings.javaScriptEnabled = config.jsEnabled
                            settings.domStorageEnabled = true
                            settings.builtInZoomControls = config.zoomControls
                            settings.displayZoomControls = false

                            // Security: Expose window.FreeApp only to trusted local or matching origin content
                            val isLocalSource = config.sourceType != SourceType.WEBSITE_URL
                            if (isLocalSource || trustedHost != null) {
                                addJavascriptInterface(
                                    FreeAppBridge(ctx, config.nativeFeatures, bridgeHost, config.appName),
                                    "FreeApp"
                                )
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    pageProgress = newProgress
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val targetUri = request?.url ?: return false
                                    val host = targetUri.host?.lowercase()
                                    val isTrusted = host == "appassets.androidplatform.net" || (trustedHost != null && host == trustedHost)
                                    if (!isTrusted && config.externalLinkPolicy == ExternalLinkPolicy.EXTERNAL_BROWSER) {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, targetUri))
                                        return true
                                    }
                                    return false
                                }
                            }

                            when (config.sourceType) {
                                SourceType.WEBSITE_URL -> loadUrl(config.websiteUrl)
                                SourceType.ZIP_ARCHIVE, SourceType.HTML_FILES -> {
                                    val localIndex = File(ctx.filesDir, "projects/${config.id}/web/index.html")
                                    if (localIndex.exists()) {
                                        loadDataWithBaseURL("https://appassets.androidplatform.net/", localIndex.readText(), "text/html", "UTF-8", null)
                                    } else {
                                        val html = "<html><body>${config.htmlCode}<script>${config.jsCode}</script></body></html>"
                                        loadDataWithBaseURL("https://appassets.androidplatform.net/", html, "text/html", "UTF-8", null)
                                    }
                                }
                                else -> {
                                    val combined = """<!DOCTYPE html><html><head>
                                        <meta name="viewport" content="width=device-width,initial-scale=1"/>
                                        <style>${config.cssCode}</style></head>
                                        <body>${config.htmlCode}<script>${config.jsCode}</script></body></html>"""
                                    loadDataWithBaseURL("https://appassets.androidplatform.net/", combined, "text/html", "UTF-8", null)
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (showSplash) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(parseHexColor(config.splashBgHex)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AppIconBadge(
                                initials = config.iconInitials,
                                bgHex = config.iconBgHex,
                                shape = config.iconShape,
                                imageUri = config.iconUri,
                                size = config.splashLogoSizeDp.dp
                            )
                            if (config.splashShowAppName) {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = config.appName,
                                    color = parseHexColor(config.splashTextColorHex, Color.White),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Native Bridge Live Console
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF111827))
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "window.FreeApp Native Console",
                        color = Color(0xFFFF6D00),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${bridgeLogs.size} events",
                        color = Color(0xFF9CA3AF),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = bridgeLogs.takeLast(4).joinToString("\n"),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = Color(0xFF10B981)
                )
            }
        }
    }
}
