package com.appforge.template;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.nfc.NfcAdapter;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.provider.MediaStore;
import android.webkit.JavascriptInterface;
import androidx.annotation.NonNull;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

public class FreeAppBridge {
    private static final String CHANNEL_ID = "freeapp_notifications";
    private final FragmentActivity activity;
    private final String appName;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final JSONObject enabledFeatures;

    public FreeAppBridge(FragmentActivity activity, String appName, JSONObject enabledFeatures) {
        this.activity = activity;
        this.appName = appName;
        this.enabledFeatures = enabledFeatures != null ? enabledFeatures : new JSONObject();
        createNotificationChannel();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, appName + " Alerts", NotificationManager.IMPORTANCE_DEFAULT);
            NotificationManager nm = activity.getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private boolean isEnabled(String key) {
        return enabledFeatures.optBoolean(key, true);
    }

    @JavascriptInterface
    public String vibrate(long durationMs) {
        if (!isEnabled("vibration")) return errorJson("vibration disabled");
        long ms = Math.max(20L, Math.min(durationMs, 1500L));
        try {
            Vibrator vibrator = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vm = (VibratorManager) activity.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vm != null) vibrator = vm.getDefaultVibrator();
            } else {
                vibrator = (Vibrator) activity.getSystemService(Context.VIBRATOR_SERVICE);
            }
            if (vibrator == null || !vibrator.hasVibrator()) return errorJson("no vibrator hardware");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vibrator.vibrate(ms);
            }
            return new JSONObject().put("ok", true).put("durationMs", ms).toString();
        } catch (Exception e) {
            return errorJson(e.getMessage());
        }
    }

    @JavascriptInterface
    public String showNotification(String title, String body) {
        if (!isEnabled("notifications")) return errorJson("notifications disabled");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            mainHandler.post(() -> ActivityCompat.requestPermissions(activity, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101));
            return errorJson("POST_NOTIFICATIONS permission requested");
        }
        NotificationManager nm = (NotificationManager) activity.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(activity, CHANNEL_ID)
            .setSmallIcon(activity.getApplicationInfo().icon)
            .setContentTitle(title == null || title.isEmpty() ? appName : title)
            .setContentText(body)
            .setAutoCancel(true);
        int id = (int) (System.currentTimeMillis() % Integer.MAX_VALUE);
        if (nm != null) nm.notify(id, builder.build());
        return okJson("notificationId", id);
    }

    @JavascriptInterface
    public String scheduleReminder(String title, int delaySeconds) {
        if (!isEnabled("reminders")) return errorJson("reminders disabled");
        int sec = Math.max(1, Math.min(delaySeconds, 3600));
        mainHandler.postDelayed(() -> showNotification(appName + " Reminder", title), sec * 1000L);
        return okJson("scheduledInSeconds", sec);
    }

    @JavascriptInterface
    public String openCamera() {
        if (!isEnabled("camera")) return errorJson("camera disabled");
        return launchCameraIntent(201);
    }

    @JavascriptInterface
    public String scanQrCode() {
        if (!isEnabled("qrScanner")) return errorJson("qrScanner disabled");
        return launchCameraIntent(202);
    }

    @JavascriptInterface
    public String scanBarcode() {
        if (!isEnabled("barcodeScanner")) return errorJson("barcodeScanner disabled");
        return launchCameraIntent(203);
    }

    private String launchCameraIntent(int reqCode) {
        if (!activity.getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            return errorJson("camera hardware unavailable");
        }
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            mainHandler.post(() -> ActivityCompat.requestPermissions(activity, new String[]{Manifest.permission.CAMERA}, reqCode));
            return errorJson("CAMERA permission requested");
        }
        mainHandler.post(() -> {
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            if (intent.resolveActivity(activity.getPackageManager()) != null) {
                activity.startActivityForResult(intent, reqCode);
            }
        });
        return okJson("launched", true);
    }

    @JavascriptInterface
    public String authenticateBiometric(String reason) {
        if (!isEnabled("biometric")) return errorJson("biometric disabled");
        BiometricManager bm = BiometricManager.from(activity);
        if (bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) != BiometricManager.BIOMETRIC_SUCCESS) {
            return errorJson("biometric unavailable or not enrolled");
        }
        mainHandler.post(() -> {
            BiometricPrompt prompt = new BiometricPrompt(activity, ContextCompat.getMainExecutor(activity),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {}
                });
            BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle(appName)
                .setSubtitle(reason == null ? "Authenticate" : reason)
                .setNegativeButtonText("Cancel")
                .build();
            prompt.authenticate(info);
        });
        return okJson("prompted", true);
    }

    @JavascriptInterface
    public String getLocation() {
        if (!isEnabled("location")) return errorJson("location disabled");
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            mainHandler.post(() -> ActivityCompat.requestPermissions(activity, new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, 301));
            return errorJson("ACCESS_COARSE_LOCATION permission requested");
        }
        try {
            LocationManager lm = (LocationManager) activity.getSystemService(Context.LOCATION_SERVICE);
            Location loc = lm != null ? lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) : null;
            if (loc == null && lm != null) loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (loc == null) return errorJson("no cached location fix");
            return new JSONObject().put("ok", true).put("latitude", loc.getLatitude()).put("longitude", loc.getLongitude()).toString();
        } catch (Exception e) {
            return errorJson(e.getMessage());
        }
    }

    @JavascriptInterface
    public String getNfcStatus() {
        if (!isEnabled("nfc")) return errorJson("nfc disabled");
        NfcAdapter adapter = NfcAdapter.getDefaultAdapter(activity);
        try {
            return new JSONObject().put("ok", true).put("supported", adapter != null).put("enabled", adapter != null && adapter.isEnabled()).toString();
        } catch (Exception e) {
            return errorJson(e.getMessage());
        }
    }

    @JavascriptInterface
    public String saveFile(String fileName, String content) {
        if (!isEnabled("fileSaving")) return errorJson("fileSaving disabled");
        String safe = fileName == null ? "saved.txt" : fileName.replaceAll("[^a-zA-Z0-9._-]", "_");
        try {
            File dir = new File(activity.getFilesDir(), "freeapp_files");
            if (!dir.exists()) dir.mkdirs();
            File target = new File(dir, safe);
            try (FileOutputStream fos = new FileOutputStream(target)) {
                fos.write((content == null ? "" : content).getBytes(StandardCharsets.UTF_8));
            }
            return new JSONObject().put("ok", true).put("fileName", safe).put("bytes", target.length()).toString();
        } catch (Exception e) {
            return errorJson(e.getMessage());
        }
    }

    @JavascriptInterface
    public String share(String payloadJson) {
        if (!isEnabled("fileSharing")) return errorJson("fileSharing disabled");
        String text = payloadJson;
        String title = appName;
        try {
            JSONObject obj = new JSONObject(payloadJson);
            title = obj.optString("title", appName);
            text = obj.optString("text", payloadJson);
        } catch (Exception ignored) {}
        final String shareTitle = title;
        final String shareText = text;
        mainHandler.post(() -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_SUBJECT, shareTitle);
            i.putExtra(Intent.EXTRA_TEXT, shareText);
            activity.startActivity(Intent.createChooser(i, "Share"));
        });
        return okJson("shared", true);
    }

    @JavascriptInterface
    public String getDeviceInfo() {
        if (!isEnabled("deviceInfo")) return errorJson("deviceInfo disabled");
        try {
            return new JSONObject()
                .put("ok", true)
                .put("manufacturer", Build.MANUFACTURER)
                .put("model", Build.MODEL)
                .put("sdkInt", Build.VERSION.SDK_INT)
                .put("appName", appName)
                .toString();
        } catch (Exception e) {
            return errorJson(e.getMessage());
        }
    }

    private String okJson(String key, Object val) {
        try { return new JSONObject().put("ok", true).put(key, val).toString(); }
        catch (Exception e) { return "{\"ok\":true}"; }
    }

    private String errorJson(String msg) {
        try { return new JSONObject().put("ok", false).put("error", msg).toString(); }
        catch (Exception e) { return "{\"ok\":false}"; }
    }
}
