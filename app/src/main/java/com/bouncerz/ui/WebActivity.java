package com.bouncerz.ui;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

/** Minimal in-app browser used by the home screen search, so search works without a browser app. */
public class WebActivity extends EpicActivity {

    public static final String EXTRA_QUERY = "query";

    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Prefs prefs = new Prefs(this);
        final Palette pal = Palette.of(prefs.accentColor(), prefs.light());
        // Set the window colour before inflating so the slow WebView warm-up never shows black.
        getWindow().setBackgroundDrawable(new ColorDrawable(pal.bgTop));
        setContentView(R.layout.activity_web);

        String query = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_QUERY);
        if (query == null) {
            query = "";
        }
        final String url = "https://duckduckgo.com/?q=" + Uri.encode(query);

        Window window = getWindow();
        window.setStatusBarColor(pal.bgTop);
        window.setNavigationBarColor(pal.bgTop);
        if (pal.light) {
            int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            window.getDecorView().setSystemUiVisibility(flags);
        }

        View root = findViewById(R.id.webRoot);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{pal.bgTop, pal.bgBottom}));

        TextView title = (TextView) findViewById(R.id.webTitle);
        title.setTextColor(pal.text);
        title.setText(query.isEmpty() ? getString(R.string.app_name) : query);

        ImageButton close = (ImageButton) findViewById(R.id.webClose);
        close.setColorFilter(pal.textDim);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        final ProgressBar progress = (ProgressBar) findViewById(R.id.webProgress);
        progress.setProgressTintList(ColorStateList.valueOf(pal.accent));
        progress.setBackgroundColor(Theme.alpha(pal.text, 24));

        FrameLayout container = (FrameLayout) findViewById(R.id.webContainer);
        try {
            webView = new WebView(this);
            webView.setBackgroundColor(pal.bgTop);
            container.addView(webView, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

            WebSettings settings = webView.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);
            settings.setUseWideViewPort(true);
            settings.setLoadWithOverviewMode(true);
            settings.setSupportZoom(true);

            webView.setWebViewClient(new WebViewClient());
            webView.setWebChromeClient(new WebChromeClient() {
                @Override
                public void onProgressChanged(WebView view, int newProgress) {
                    progress.setProgress(newProgress);
                    progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
                }
            });
            webView.loadUrl(url);
        } catch (Throwable t) {
            // No WebView on this device: hand off to an installed browser instead.
            openExternally(url);
        }
    }

    private void openExternally(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable t) {
            Toast.makeText(this, R.string.no_browser, Toast.LENGTH_LONG).show();
        }
        finish();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            try {
                webView.stopLoading();
                webView.destroy();
            } catch (Throwable ignored) {
                // best effort
            }
            webView = null;
        }
        super.onDestroy();
    }
}
