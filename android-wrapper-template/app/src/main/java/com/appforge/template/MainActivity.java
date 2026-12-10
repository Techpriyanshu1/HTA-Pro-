package com.appforge.template;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import org.json.JSONObject;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends AppCompatActivity {
    private WebView webView;
    private SwipeRefreshLayout swipeRefresh;
    private ProgressBar progressBar;
    private ValueCallback<Uri[]> filePathCallback;
    private JSONObject appConfig = new JSONObject();

    private final ActivityResultLauncher<Intent> fileChooserLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (filePathCallback == null) return;
            Uri[] results = null;
            if (result.getResultCode() == RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                results = new Uri[]{result.getData().getData()};
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadEmbeddedConfig();
        if (appConfig.optBoolean("keepScreenAwake", false)) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }

        swipeRefresh = new SwipeRefreshLayout(this);
        swipeRefresh.setEnabled(appConfig.optBoolean("pullToRefresh", true));
        webView = new WebView(this);
        swipeRefresh.addView(webView);
        setContentView(swipeRefresh);

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(appConfig.optBoolean("jsEnabled", true));
        ws.setDomStorageEnabled(true);
        ws.setBuiltInZoomControls(appConfig.optBoolean("zoomControls", false));
        ws.setDisplayZoomControls(false);
        ws.setCacheMode(appConfig.optBoolean("webViewCache", true) ? WebSettings.LOAD_DEFAULT : WebSettings.LOAD_NO_CACHE);

        String appName = appConfig.optString("appName", "HTA Pro App");
        String startUrl = appConfig.optString("startUrl", "file:///android_asset/www/index.html");
        String trustedHost = Uri.parse(startUrl).getHost();

        // Security: attach window.FreeApp bridge ONLY when loading trusted local or configured host
        if (startUrl.startsWith("file:///android_asset/") || trustedHost != null) {
            webView.addJavascriptInterface(
                new FreeAppBridge(this, appName, appConfig.optJSONObject("nativeFeatures")),
                "FreeApp"
            );
        }

        swipeRefresh.setOnRefreshListener(() -> webView.reload());

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView wv, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (!appConfig.optBoolean("fileUploadHandling", true)) return false;
                filePathCallback = callback;
                fileChooserLauncher.launch(params.createIntent());
                return true;
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                swipeRefresh.setRefreshing(false);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String host = uri.getHost();
                boolean isLocal = "file".equals(uri.getScheme());
                boolean isSameOrigin = trustedHost != null && trustedHost.equalsIgnoreCase(host);
                if (!isLocal && !isSameOrigin) {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    return true;
                }
                return false;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame() && appConfig.optBoolean("offlineErrorPage", true)) {
                    view.loadData(
                        "<html><body style='font-family:sans-serif;text-align:center;padding:48px'><h2>Connection Unavailable</h2><p>Please check your internet connection and pull down to retry.</p></body></html>",
                        "text/html",
                        "UTF-8"
                    );
                }
            }
        });

        new Handler(Looper.getMainLooper()).postDelayed(() -> webView.loadUrl(startUrl), 0);
    }

    private void loadEmbeddedConfig() {
        try (InputStream is = getAssets().open("app_config.json")) {
            byte[] buf = new byte[is.available()];
            int read = is.read(buf);
            if (read > 0) {
                appConfig = new JSONObject(new String(buf, 0, read, StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onBackPressed() {
        if (appConfig.optBoolean("backNavigation", true) && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
