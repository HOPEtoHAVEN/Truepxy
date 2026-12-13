package com.nd.truexpy;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.Log;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.webkit.WebViewAssetLoader;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/**
 * Minimal, lightweight WebView shell for Truexpy.
 *
 * No Jetpack/AppCompat UI framework is pulled in on purpose -- this Activity and the
 * single WebView are the entire app, so the APK and its cold-start stay as small and
 * fast as possible. The only dependency is androidx.webkit, used to serve the bundled
 * HTML over a real https:// origin (required for crypto.subtle / IndexedDB / secure
 * context features the page relies on -- a plain file:// origin would not qualify).
 */
public class MainActivity extends Activity {

    private static final String HOST = "appassets.androidx.resources.local";
    private static final String START_URL = "https://" + HOST + "/assets/truexpy.html";

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private static final int FILE_CHOOSER_REQUEST = 51;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
                .setDomain(HOST)
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        // Safe Browsing's first-run data fetch adds a noticeable delay to a cold start
        // and this app never navigates to untrusted third-party pages anyway.
        settings.setSafeBrowsingEnabled(false);

        // Android WebView's default User-Agent string appends a "; wv)" marker that
        // flags the request as coming from an in-app WebView rather than a real
        // browser. The MTProto engine is dynamically imported from esm.sh/jsDelivr,
        // and some CDNs/edge security layers (Cloudflare etc.) treat that marker as
        // suspicious and quietly serve a challenge page or block the request instead
        // of the real JS module -- which is exactly what "Engine: not loaded" /
        // "Failed to fetch dynamically imported module" looks like. Stripping the
        // marker makes requests look like an ordinary Chrome-for-Android browser.
        String defaultUa = settings.getUserAgentString();
        if (defaultUa != null) {
            String cleanedUa = defaultUa.replace("; wv", "").replace(" wv)", ")");
            settings.setUserAgentString(cleanedUa);
        }

        boolean debuggable = (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        WebView.setWebContentsDebuggingEnabled(debuggable);

        webView.addJavascriptInterface(new AndroidDownloadBridge(), "AndroidDownload");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return assetLoader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (HOST.equals(uri.getHost())) {
                    return false; // stays inside the app
                }
                // Anything else (e.g. the "my.telegram.org/apps" link) opens in a real browser.
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "No app to open that link", Toast.LENGTH_SHORT).show();
                }
                return true;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                filePathCallback = callback;
                Intent intent = params.createIntent();
                try {
                    startActivityForResult(intent, FILE_CHOOSER_REQUEST);
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }
        });

        // If Android recreated this Activity (rotation, config change, or the OS
        // reclaiming memory in the background) while the user was mid-login, restore
        // the existing page/navigation state instead of hard-reloading truexpy.html --
        // a fresh load wipes the in-memory login flow (API connect, phone-number
        // challenge, etc.) and silently dumps the user back on the first screen with
        // no error shown, which is exactly the "auto back to API page" symptom.
        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl(START_URL);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    protected void onPause() {
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_CHOOSER_REQUEST) {
            if (filePathCallback != null) {
                Uri[] results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
                filePathCallback.onReceiveValue(results);
                filePathCallback = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            ViewGroup parent = (ViewGroup) webView.getParent();
            if (parent != null) parent.removeView(webView);
            webView.destroy();
        }
        super.onDestroy();
    }

    /** Lets the page hand a finished download (base64 bytes) to Android to save for real. */
    private class AndroidDownloadBridge {
        @JavascriptInterface
        public void saveFile(String base64, String filename, String mime) {
            try {
                byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
                String safeName = (filename == null || filename.trim().isEmpty())
                        ? "truexpy-file" : filename.replaceAll("[\\\\/\\x00-\\x1f]", "_");
                String safeMime = (mime == null || mime.trim().isEmpty()) ? "application/octet-stream" : mime;

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Downloads.DISPLAY_NAME, safeName);
                    values.put(MediaStore.Downloads.MIME_TYPE, safeMime);
                    values.put(MediaStore.Downloads.IS_PENDING, 1);
                    Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                    if (uri == null) throw new IllegalStateException("MediaStore insert failed");
                    try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                        if (out == null) throw new IllegalStateException("No output stream");
                        out.write(bytes);
                    }
                    values.clear();
                    values.put(MediaStore.Downloads.IS_PENDING, 0);
                    getContentResolver().update(uri, values, null, null);
                } else {
                    File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    if (!dir.exists()) dir.mkdirs();
                    File out = new File(dir, safeName);
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        fos.write(bytes);
                    }
                }
                runOnUiThread(() ->
                        Toast.makeText(MainActivity.this, "Saved to Downloads: " + safeName, Toast.LENGTH_SHORT).show());
            } catch (Exception e) {
                Log.e("Truexpy", "saveFile failed", e);
                runOnUiThread(() ->
                        Toast.makeText(MainActivity.this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }
    }
}
