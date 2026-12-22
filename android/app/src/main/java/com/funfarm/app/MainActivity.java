package com.funfarm.app;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.Toast;

/**
 * Fun Farm — обёртка вокруг веб-игры.
 * Приложение открывает игру по адресу из R.string.app_url (GitHub Pages).
 * Любое обновление, выложенное на сайт, появляется в приложении само:
 * переустанавливать APK не нужно.
 */
public class MainActivity extends Activity {

    private static final int FILE_REQ = 4001;

    private WebView web;
    private String appUrl;
    private long lastBack = 0;
    private ValueCallback<Uri[]> filePathCallback;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        appUrl = resolveUrl();

        Window w = getWindow();
        w.setStatusBarColor(Color.parseColor("#aee3ff"));
        w.setNavigationBarColor(Color.parseColor("#aee3ff"));

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#aee3ff"));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(false);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setAllowFileAccess(false);

        web.addJavascriptInterface(new Bridge(), "FFAndroid");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String u = request.getUrl().toString();
                if (u.startsWith(appUrl)) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, request.getUrl()));
                } catch (Exception ignored) { }
                return true;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    view.loadUrl("file:///android_asset/offline.html");
                }
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                try {
                    startActivityForResult(params.createIntent(), FILE_REQ);
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }
        });

        setContentView(web);

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        }
        if (web.getUrl() == null && appUrl != null) {
            web.loadUrl(appUrl);
        }
        if (appUrl == null) {
            askUrl();
        }
    }

    /** Адрес игры: из настроек, иначе из strings.xml; null — если в сборке осталась заглушка USERNAME. */
    private String resolveUrl() {
        SharedPreferences sp = getSharedPreferences("funfarm", MODE_PRIVATE);
        String saved = sp.getString("url", "");
        if (saved != null && saved.length() > 8) return saved;
        String def = getString(R.string.app_url);
        if (def.indexOf("USERNAME") < 0) return def;
        return null;
    }

    /** Один раз спрашиваем ссылку на игру (только для сборки с заглушкой вместо адреса). */
    private void askUrl() {
        final EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        et.setHint("https://имя.github.io/fun-farm/");
        new AlertDialog.Builder(this)
            .setTitle("Fun Farm")
            .setMessage("Вставь ссылку на игру (адрес GitHub Pages)")
            .setView(et)
            .setCancelable(false)
            .setPositiveButton("OK", (dialog, which) -> {
                String u = et.getText().toString().trim();
                if (u.length() > 0 && !u.startsWith("http")) u = "https://" + u;
                if (u.length() > 8) {
                    getSharedPreferences("funfarm", MODE_PRIVATE).edit().putString("url", u).apply();
                    appUrl = u;
                    web.loadUrl(appUrl);
                } else {
                    askUrl();
                }
            })
            .show();
    }

    private class Bridge {
        @JavascriptInterface
        public void retry() {
            runOnUiThread(new Runnable() {
                @Override public void run() { web.loadUrl(appUrl); }
            });
        }
        @JavascriptInterface
        public String url() { return appUrl; }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (web != null) web.saveState(outState);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_REQ) {
            if (filePathCallback == null) return;
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                result = new Uri[] { data.getData() };
            }
            filePathCallback.onReceiveValue(result);
            filePathCallback = null;
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onBackPressed() {
        if (web == null) {
            super.onBackPressed();
            return;
        }
        web.evaluateJavascript("(window.__ffBack && window.__ffBack()) ? '1' : '0'", new ValueCallback<String>() {
            @Override
            public void onReceiveValue(String v) {
                if ("\"1\"".equals(v) || "1".equals(v)) return;
                long now = System.currentTimeMillis();
                if (now - lastBack < 2000) {
                    finish();
                } else {
                    lastBack = now;
                    Toast.makeText(MainActivity.this, R.string.exit_hint, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }
}
