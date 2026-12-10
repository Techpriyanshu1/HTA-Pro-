package com.htapro.runtime;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.biometrics.BiometricPrompt;
import android.location.Location;
import android.location.LocationManager;
import android.nfc.NfcAdapter;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.provider.MediaStore;
import android.webkit.JavascriptInterface;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

public class WrapperFreeAppBridge {
    private static final String CHANNEL_ID = "htapro_app_alerts";
    private final Activity activity;
    private final String appName;
    private final JSONObject features;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public WrapperFreeAppBridge(Activity activity, String appName, JSONObject features) {
        this.activity = activity;
        this.appName = appName;
        this.features = features != null ? features : new JSONObject();
        ensureChannel();
    }

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, appName + " Alerts", NotificationManager.IMPORTANCE_DEFAULT);
            NotificationManager nm = (NotificationManager) activity.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private boolean isEnabled(String key) {
        return features.optBoolean(key, true);
    }

    @JavascriptInterface
    public String vibrate(long durationMs) {
        if (!isEnabled("vibration")) return err("vibration disabled");
        long ms = Math.max(20L, Math.min(durationMs, 1500L));
        try {
            Vibrator v = null;
            if (Build.VERSION.SDK_INT >= 31) {
                VibratorManager vm = (VibratorManager) activity.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vm != null) v = vm.getDefaultVibrator();
            } else {
                v = (Vibrator) activity.getSystemService(Context.VIBRATOR_SERVICE);
            }
            if (v == null || !v.hasVibrator()) return err("no vibrator hardware");
            if (Build.VERSION.SDK_INT >= 26) {
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                v.vibrate(ms);
            }
            return new JSONObject().put("ok", true).put("durationMs", ms).toString();
        } catch (Exception e) {
            return err(e.getMessage());
        }
    }

    @JavascriptInterface
    public String showNotification(String title, String body) {
        if (!isEnabled("notifications")) return err("notifications disabled");
        if (Build.VERSION.SDK_INT >= 33 &&
            activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            mainHandler.post(() -> activity.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101));
            return err("POST_NOTIFICATIONS permission requested");
        }
        NotificationManager nm = (NotificationManager) activity.getSystemService(Context.NOTIFICATION_SERVICE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(activity, CHANNEL_ID)
            : new Notification.Builder(activity);
        builder.setSmallIcon(activity.getApplicationInfo().icon)
            .setContentTitle(title == null || title.isEmpty() ? appName : title)
            .setContentText(body == null ? "" : body)
            .setAutoCancel(true);
        int id = (int) (System.currentTimeMillis() % Integer.MAX_VALUE);
        if (nm != null) nm.notify(id, builder.build());
        return ok("notificationId", id);
    }

    @JavascriptInterface
    public String scheduleReminder(String title, int delaySeconds) {
        if (!isEnabled("reminders")) return err("reminders disabled");
        int sec = Math.max(1, Math.min(delaySeconds, 3600));
        mainHandler.postDelayed(() -> showNotification(appName + " Reminder", title), sec * 1000L);
        return ok("scheduledInSeconds", sec);
    }

    @JavascriptInterface
    public String openCamera() {
        if (!isEnabled("camera")) return err("camera disabled");
        return launchCamera(201);
    }

    @JavascriptInterface
    public String scanQrCode() {
        if (!isEnabled("qrScanner")) return err("qrScanner disabled");
        return launchCamera(202);
    }

    @JavascriptInterface
    public String scanBarcode() {
        if (!isEnabled("barcodeScanner")) return err("barcodeScanner disabled");
        return launchCamera(203);
    }

    private String launchCamera(int code) {
        if (!activity.getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            return err("camera hardware unavailable");
        }
        if (activity.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            mainHandler.post(() -> activity.requestPermissions(new String[]{Manifest.permission.CAMERA}, code));
            return err("CAMERA permission requested");
        }
        mainHandler.post(() -> {
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            if (i.resolveActivity(activity.getPackageManager()) != null) {
                activity.startActivityForResult(i, code);
            }
        });
        return ok("launched", true);
    }

    @JavascriptInterface
    public String authenticateBiometric(String reason) {
        if (!isEnabled("biometric")) return err("biometric disabled");
        if (Build.VERSION.SDK_INT < 28) return err("BiometricPrompt requires Android 9+");
        mainHandler.post(() -> {
            try {
                BiometricPrompt prompt = new BiometricPrompt.Builder(activity)
                    .setTitle(appName)
                    .setSubtitle(reason == null ? "Authenticate" : reason)
                    .setNegativeButton("Cancel", activity.getMainExecutor(), (d, w) -> {})
                    .build();
                prompt.authenticate(new CancellationSignal(), activity.getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {});
            } catch (Exception ignored) {}
        });
        return ok("prompted", true);
    }

    @JavascriptInterface
    public String getLocation() {
        if (!isEnabled("location")) return err("location disabled");
        if (activity.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            mainHandler.post(() -> activity.requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, 301));
            return err("ACCESS_COARSE_LOCATION permission requested");
        }
        try {
            LocationManager lm = (LocationManager) activity.getSystemService(Context.LOCATION_SERVICE);
            Location loc = lm != null ? lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) : null;
            if (loc == null && lm != null) loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (loc == null) return err("no cached location fix");
            return new JSONObject().put("ok", true).put("latitude", loc.getLatitude()).put("longitude", loc.getLongitude()).toString();
        } catch (Exception e) {
            return err(e.getMessage());
        }
    }

    @JavascriptInterface
    public String getNfcStatus() {
        if (!isEnabled("nfc")) return err("nfc disabled");
        NfcAdapter adapter = NfcAdapter.getDefaultAdapter(activity);
        try {
            return new JSONObject().put("ok", true).put("supported", adapter != null).put("enabled", adapter != null && adapter.isEnabled()).toString();
        } catch (Exception e) {
            return err(e.getMessage());
        }
    }

    @JavascriptInterface
    public String saveFile(String fileName, String content) {
        if (!isEnabled("fileSaving")) return err("fileSaving disabled");
        String safe = fileName == null ? "saved.txt" : fileName.replaceAll("[^a-zA-Z0-9._-]", "_");
        try {
            File dir = new File(activity.getFilesDir(), "freeapp_files");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, safe);
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write((content == null ? "" : content).getBytes(StandardCharsets.UTF_8));
            }
            return new JSONObject().put("ok", true).put("fileName", safe).put("bytes", f.length()).toString();
        } catch (Exception e) {
            return err(e.getMessage());
        }
    }

    @JavascriptInterface
    public String share(String payloadJson) {
        if (!isEnabled("fileSharing")) return err("fileSharing disabled");
        String title = appName;
        String text = payloadJson == null ? "" : payloadJson;
        try {
            JSONObject obj = new JSONObject(text);
            title = obj.optString("title", appName);
            text = obj.optString("text", text);
        } catch (Exception ignored) {}
        final String sTitle = title;
        final String sText = text;
        mainHandler.post(() -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_SUBJECT, sTitle);
            i.putExtra(Intent.EXTRA_TEXT, sText);
            activity.startActivity(Intent.createChooser(i, "Share"));
        });
        return ok("shared", true);
    }

    @JavascriptInterface
    public String getDeviceInfo() {
        if (!isEnabled("deviceInfo")) return err("deviceInfo disabled");
        try {
            return new JSONObject()
                .put("ok", true)
                .put("manufacturer", Build.MANUFACTURER)
                .put("model", Build.MODEL)
                .put("sdkInt", Build.VERSION.SDK_INT)
                .put("appName", appName)
                .toString();
        } catch (Exception e) {
            return err(e.getMessage());
        }
    }

    private String ok(String k, Object v) {
        try { return new JSONObject().put("ok", true).put(k, v).toString(); }
        catch (Exception e) { return "{\"ok\":true}"; }
    }

    private String err(String msg) {
        try { return new JSONObject().put("ok", false).put("error", msg).toString(); }
        catch (Exception e) { return "{\"ok\":false}"; }
    }
}
