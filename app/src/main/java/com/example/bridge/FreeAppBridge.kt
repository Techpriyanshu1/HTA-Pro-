package com.example.bridge

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.webkit.JavascriptInterface
import androidx.biometric.BiometricManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.NativeFeaturesConfig
import org.json.JSONObject
import java.io.File

interface BridgeActionHost {
    fun onRequestCamera(mode: String)
    fun onRequestBiometric(reason: String)
    fun onRequestPermission(permission: String, featureLabel: String)
    fun onBridgeLog(message: String)
}

class FreeAppBridge(
    private val context: Context,
    private val features: NativeFeaturesConfig,
    private val host: BridgeActionHost,
    private val appName: String
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        const val CHANNEL_ID = "hta_pro_freeapp_channel"
    }

    init {
        ensureNotificationChannel()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "AppForge Native Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            mgr?.createNotificationChannel(channel)
        }
    }

    private fun disabledJson(feature: String): String =
        JSONObject().put("ok", false).put("error", "$feature is disabled in Step 7").toString()

    @JavascriptInterface
    fun vibrate(durationMs: Long = 120L): String {
        if (!features.vibration) return disabledJson("Vibration")
        val safeDuration = durationMs.coerceIn(20L, 1500L)
        return try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) {
                host.onBridgeLog("vibrate(): No vibrator hardware on device")
                return JSONObject().put("ok", false).put("error", "No vibrator hardware").toString()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(safeDuration, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(safeDuration)
            }
            host.onBridgeLog("vibrate(${safeDuration}ms) executed")
            JSONObject().put("ok", true).put("durationMs", safeDuration).toString()
        } catch (e: Exception) {
            JSONObject().put("ok", false).put("error", e.message).toString()
        }
    }

    @JavascriptInterface
    fun showNotification(title: String, body: String): String {
        if (!features.notifications) return disabledJson("Notifications")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                mainHandler.post {
                    host.onRequestPermission(Manifest.permission.POST_NOTIFICATIONS, "Notifications")
                }
                return JSONObject().put("ok", false).put("permissionRequired", "POST_NOTIFICATIONS").toString()
            }
        }
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.ifBlank { appName })
            .setContentText(body)
            .setAutoCancel(true)
            .build()
        val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        mgr?.notify(id, notification)
        host.onBridgeLog("showNotification('$title') posted")
        return JSONObject().put("ok", true).put("notificationId", id).toString()
    }

    @JavascriptInterface
    fun scheduleReminder(title: String, delaySeconds: Int): String {
        if (!features.reminders) return disabledJson("Reminders")
        val clampedSec = delaySeconds.coerceIn(1, 3600)
        mainHandler.postDelayed({
            showNotification("Reminder: $appName", title.ifBlank { "Scheduled reminder" })
        }, clampedSec * 1000L)
        host.onBridgeLog("scheduleReminder('$title', ${clampedSec}s) queued")
        return JSONObject().put("ok", true).put("scheduledInSeconds", clampedSec).toString()
    }

    @JavascriptInterface
    fun openCamera(): String {
        if (!features.camera) return disabledJson("Camera")
        return launchCameraFlow("camera")
    }

    @JavascriptInterface
    fun scanQrCode(): String {
        if (!features.qrScanner) return disabledJson("QR Scanner")
        return launchCameraFlow("qr")
    }

    @JavascriptInterface
    fun scanBarcode(): String {
        if (!features.barcodeScanner) return disabledJson("Barcode Scanner")
        return launchCameraFlow("barcode")
    }

    private fun launchCameraFlow(mode: String): String {
        val hasCamera = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        if (!hasCamera) {
            return JSONObject().put("ok", false).put("error", "Camera hardware unavailable").toString()
        }
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            mainHandler.post { host.onRequestPermission(Manifest.permission.CAMERA, "Camera ($mode)") }
            return JSONObject().put("ok", false).put("permissionRequired", "CAMERA").toString()
        }
        mainHandler.post { host.onRequestCamera(mode) }
        host.onBridgeLog("$mode flow launched")
        return JSONObject().put("ok", true).put("mode", mode).toString()
    }

    @JavascriptInterface
    fun authenticateBiometric(reason: String = "Verify your identity"): String {
        if (!features.biometric) return disabledJson("Biometric")
        val bm = BiometricManager.from(context)
        val status = bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        if (status != BiometricManager.BIOMETRIC_SUCCESS) {
            val msg = when (status) {
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "No biometric hardware"
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "Biometric hardware unavailable"
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "No biometrics enrolled on device"
                else -> "Biometric unavailable ($status)"
            }
            host.onBridgeLog("authenticateBiometric(): $msg")
            return JSONObject().put("ok", false).put("error", msg).toString()
        }
        mainHandler.post { host.onRequestBiometric(reason) }
        host.onBridgeLog("authenticateBiometric() prompt requested")
        return JSONObject().put("ok", true).put("prompted", true).toString()
    }

    @JavascriptInterface
    fun getLocation(): String {
        if (!features.location) return disabledJson("Location")
        val fineGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!fineGranted && !coarseGranted) {
            mainHandler.post {
                host.onRequestPermission(Manifest.permission.ACCESS_COARSE_LOCATION, "Location")
            }
            return JSONObject().put("ok", false).put("permissionRequired", "ACCESS_COARSE_LOCATION").toString()
        }
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            @Suppress("MissingPermission")
            val loc = lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            if (loc != null) {
                host.onBridgeLog("getLocation(): ${loc.latitude}, ${loc.longitude}")
                JSONObject()
                    .put("ok", true)
                    .put("latitude", loc.latitude)
                    .put("longitude", loc.longitude)
                    .put("accuracy", loc.accuracy)
                    .toString()
            } else {
                JSONObject().put("ok", false).put("error", "No cached location fix available").toString()
            }
        } catch (e: Exception) {
            JSONObject().put("ok", false).put("error", e.message).toString()
        }
    }

    @JavascriptInterface
    fun getNfcStatus(): String {
        if (!features.nfc) return disabledJson("NFC")
        val adapter = NfcAdapter.getDefaultAdapter(context)
        val json = JSONObject()
            .put("ok", true)
            .put("supported", adapter != null)
            .put("enabled", adapter?.isEnabled == true)
        host.onBridgeLog("getNfcStatus(): supported=${adapter != null}, enabled=${adapter?.isEnabled == true}")
        return json.toString()
    }

    @JavascriptInterface
    fun saveFile(fileName: String, content: String): String {
        if (!features.fileSaving) return disabledJson("File Saving")
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "export.txt" }
        val dir = File(context.filesDir, "freeapp_saved").apply { mkdirs() }
        val target = File(dir, safeName)
        target.writeText(content)
        host.onBridgeLog("saveFile('$safeName') wrote ${target.length()} bytes")
        return JSONObject()
            .put("ok", true)
            .put("fileName", safeName)
            .put("bytes", target.length())
            .toString()
    }

    @JavascriptInterface
    fun share(jsonPayload: String): String {
        if (!features.fileSharing) return disabledJson("File Sharing")
        val parsed = runCatching { JSONObject(jsonPayload) }.getOrNull()
        val title = parsed?.optString("title", appName) ?: appName
        val text = parsed?.optString("text", jsonPayload) ?: jsonPayload
        mainHandler.post {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share via").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
        host.onBridgeLog("share('$title') opened native ShareSheet")
        return JSONObject().put("ok", true).toString()
    }

    @JavascriptInterface
    fun getDeviceInfo(): String {
        if (!features.deviceInfo) return disabledJson("Device Info")
        val info = JSONObject()
            .put("ok", true)
            .put("manufacturer", Build.MANUFACTURER)
            .put("model", Build.MODEL)
            .put("sdkInt", Build.VERSION.SDK_INT)
            .put("release", Build.VERSION.RELEASE)
            .put("appName", appName)
        host.onBridgeLog("getDeviceInfo() queried")
        return info.toString()
    }
}
