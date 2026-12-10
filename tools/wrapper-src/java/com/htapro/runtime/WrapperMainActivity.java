package com.htapro.runtime;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class WrapperMainActivity extends Activity {
    private WebView webView;
    private ProgressBar progressBar;
    private View splashOverlay;
    private ValueCallback<Uri[]> filePathCallback;
    private JSONObject config = new JSONObject();
    private String startUrl = "file:///android_asset/www/index.html";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        loadConfig();
        applyWindowSettings();

        FrameLayout root = new FrameLayout(this);
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);

        String appName = config.optString("appName", "HTA Pro App");
        if (config.optBoolean("topToolbarEnabled", false)) {
            shell.addView(buildTopBar(appName));
        }

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(View.GONE);
        shell.addView(progressBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 8));

        webView = new WebView(this);
        LinearLayout.LayoutParams wvParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        shell.addView(webView, wvParams);

        if (config.optBoolean("bottomNavEnabled", false)) {
            shell.addView(buildBottomNav());
        }

        root.addView(shell, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        int splashDuration = config.optInt("splashDurationMs", 1500);
        if (splashDuration > 0) {
            splashOverlay = buildSplashOverlay(appName);
            root.addView(splashOverlay, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (splashOverlay != null) splashOverlay.setVisibility(View.GONE);
            }, Math.max(300, Math.min(splashDuration, 4000)));
        }

        setContentView(root);
        setupWebView(appName);
        webView.loadUrl(startUrl);
    }

    private void loadConfig() {
        try (InputStream is = getAssets().open("app_config.json")) {
            byte[] data = new byte[is.available()];
            int read = is.read(data);
            if (read > 0) {
                config = new JSONObject(new String(data, 0, read, StandardCharsets.UTF_8));
                startUrl = config.optString("startUrl", "file:///android_asset/www/index.html");
            }
        } catch (Exception ignored) {}
    }

    private void applyWindowSettings() {
        String orientation = config.optString("orientation", "PORTRAIT");
        if ("PORTRAIT".equals(orientation)) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        else if ("LANDSCAPE".equals(orientation)) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);

        if (config.optBoolean("keepScreenAwake", false)) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        if (config.optBoolean("fullscreen", false) || !config.optBoolean("statusBarVisible", true)) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        }
        try {
            getWindow().setStatusBarColor(Color.parseColor(config.optString("statusBarColorHex", "#FF6D00")));
            getWindow().setNavigationBarColor(Color.parseColor(config.optString("navBarColorHex", "#FFFFFF")));
        } catch (Exception ignored) {}
    }

    private View buildTopBar(String appName) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(24, 24, 24, 24);
        try { bar.setBackgroundColor(Color.parseColor(config.optString("statusBarColorHex", "#FF6D00"))); }
        catch (Exception e) { bar.setBackgroundColor(Color.parseColor("#FF6D00")); }

        TextView title = new TextView(this);
        title.setText(appName);
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        bar.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        if (config.optBoolean("navRefreshEnabled", true)) {
            Button refresh = new Button(this);
            refresh.setText("Reload");
            refresh.setOnClickListener(v -> webView.reload());
            bar.addView(refresh);
        }
        return bar;
    }

    private View buildBottomNav() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(Color.WHITE);
        nav.setPadding(8, 12, 8, 12);
        JSONArray items = config.optJSONArray("customNavItems");
        if (items == null || items.length() == 0) return nav;
        for (int i = 0; i < Math.min(items.length(), 4); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            Button btn = new Button(this);
            btn.setText(item.optString("label", "Tab"));
            String target = item.optString("target", "");
            btn.setOnClickListener(v -> {
                if (target.startsWith("http")) webView.loadUrl(target);
                else if (target.startsWith("#")) webView.loadUrl(startUrl + target);
            });
            nav.addView(btn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        return nav;
    }

    private View buildSplashOverlay(String appName) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        try { box.setBackgroundColor(Color.parseColor(config.optString("splashBgHex", "#FF6D00"))); }
        catch (Exception e) { box.setBackgroundColor(Color.parseColor("#FF6D00")); }

        ImageView icon = new ImageView(this);
        icon.setImageResource(getApplicationInfo().icon);
        int px = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, config.optInt("splashLogoSizeDp", 96), getResources().getDisplayMetrics());
        box.addView(icon, new LinearLayout.LayoutParams(px, px));

        if (config.optBoolean("splashShowAppName", true)) {
            TextView tv = new TextView(this);
            tv.setText(appName);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setPadding(0, 28, 0, 0);
            try { tv.setTextColor(Color.parseColor(config.optString("splashTextColorHex", "#FFFFFF"))); }
            catch (Exception e) { tv.setTextColor(Color.WHITE); }
            box.addView(tv);
        }
        return box;
    }

    private void setupWebView(String appName) {
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(config.optBoolean("jsEnabled", true));
        ws.setDomStorageEnabled(true);
        ws.setBuiltInZoomControls(config.optBoolean("zoomControls", false));
        ws.setDisplayZoomControls(false);
        ws.setCacheMode(config.optBoolean("webViewCache", true) ? WebSettings.LOAD_DEFAULT : WebSettings.LOAD_NO_CACHE);

        String trustedHost = Uri.parse(startUrl).getHost();
        if (startUrl.startsWith("file:///android_asset/") || trustedHost != null) {
            webView.addJavascriptInterface(
                new WrapperFreeAppBridge(this, appName, config.optJSONObject("nativeFeatures")),
                "FreeApp"
            );
        }

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (config.optBoolean("loadingIndicator", true)) {
                    progressBar.setVisibility(newProgress < 100 ? View.VISIBLE : View.GONE);
                    progressBar.setProgress(newProgress);
                }
            }

            @Override
            public boolean onShowFileChooser(WebView wv, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (!config.optBoolean("fileUploadHandling", true)) return false;
                filePathCallback = cb;
                startActivityForResult(params.createIntent(), 901);
                return true;
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                boolean isLocal = "file".equals(uri.getScheme());
                boolean isSameHost = trustedHost != null && trustedHost.equalsIgnoreCase(uri.getHost());
                String policy = config.optString("externalLinkPolicy", "EXTERNAL_BROWSER");
                if (!isLocal && !isSameHost && !"IN_APP".equals(policy)) {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    return true;
                }
                return false;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame() && config.optBoolean("offlineErrorPage", true)) {
                    view.loadData(
                        "<html><body style='font-family:sans-serif;text-align:center;padding:48px'><h2>Unable to Load Page</h2><p>Check your internet connection and reopen the app.</p></body></html>",
                        "text/html",
                        "UTF-8"
                    );
                }
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == 901 && filePathCallback != null) {
            Uri[] res = (resultCode == RESULT_OK && data != null && data.getData() != null)
                ? new Uri[]{data.getData()} : null;
            filePathCallback.onReceiveValue(res);
            filePathCallback = null;
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onBackPressed() {
        if (config.optBoolean("backNavigation", true) && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
