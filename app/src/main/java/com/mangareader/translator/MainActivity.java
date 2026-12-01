
package com.mangareader.translator;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private WebView webView;
    private EditText urlInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(16, 16, 16, 8);
        root.setBackgroundColor(Color.rgb(23, 20, 33));

        TextView title = new TextView(this);
        title.setText("Manga Reader Translator");
        title.setTextSize(21);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        title.setPadding(4, 12, 4, 16);
        root.addView(title);

        urlInput = new EditText(this);
        urlInput.setSingleLine(true);
        urlInput.setHint("ضع رابط الفصل هنا");
        urlInput.setTextColor(Color.BLACK);
        urlInput.setHintTextColor(Color.GRAY);
        urlInput.setBackgroundColor(Color.WHITE);
        urlInput.setPadding(12, 8, 12, 8);
        root.addView(urlInput);

        Button openButton = new Button(this);
        openButton.setText("فتح الفصل");
        root.addView(openButton);

        webView = new WebView(this);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.setWebViewClient(new WebViewClient());

        root.addView(webView, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1
        ));

        openButton.setOnClickListener(v -> openChapter());

        setContentView(root);
    }

    private void openChapter() {
        String url = urlInput.getText().toString().trim();

        if (url.isEmpty()) {
            Toast.makeText(this, "أدخل رابط الفصل أولاً", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            url = "https://" + url;
        }

        if (!url.startsWith("https://")) {
            Toast.makeText(this, "استخدم رابط HTTPS آمن", Toast.LENGTH_SHORT).show();
            return;
        }

        webView.loadUrl(url);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }
}
