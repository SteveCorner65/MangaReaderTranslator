
package com.mangareader.translator;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.view.Gravity;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final int PICK_IMAGE = 100;

    private ImageView pageView;
    private android.widget.ScrollView readerScroll;
    private LinearLayout readerContainer;
    private WebView webView;
    private EditText urlInput;
    private TextView pageInfo;

    private org.json.JSONArray extractedImages =
        new org.json.JSONArray();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(12, 12, 12, 12);
        root.setBackgroundColor(Color.rgb(23, 20, 33));

        TextView title = new TextView(this);
        title.setText("Manga Reader Translator");
        title.setTextColor(Color.WHITE);
        title.setTextSize(21);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 8, 0, 12);
        root.addView(title);

        urlInput = new EditText(this);
        urlInput.setSingleLine(true);
        urlInput.setHint("ضع رابط الفصل هنا");
        urlInput.setTextColor(Color.BLACK);
        urlInput.setHintTextColor(Color.GRAY);
        urlInput.setBackgroundColor(Color.WHITE);
        root.addView(urlInput);

        Button openButton = new Button(this);
        openButton.setText("فتح الفصل من الرابط");
        root.addView(openButton);

        Button extractButton = new Button(this);
        extractButton.setText("استخراج صور الفصل");
        root.addView(extractButton);

        Button readerButton = new Button(this);
        readerButton.setText("عرض قائمة الصور");
        root.addView(readerButton);

        Button chooseButton = new Button(this);
        chooseButton.setText("اختيار صورة من الهاتف");
        root.addView(chooseButton);

        pageView = new ImageView(this);
        pageView.setBackgroundColor(Color.rgb(40, 36, 52));
        pageView.setScaleType(ImageView.ScaleType.FIT_CENTER);

        root.addView(pageView, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1
        ));

        readerScroll = new android.widget.ScrollView(this);

        readerContainer = new LinearLayout(this);
        readerContainer.setOrientation(LinearLayout.VERTICAL);
        readerContainer.setBackgroundColor(Color.rgb(23, 20, 33));

        readerScroll.addView(readerContainer);
        readerScroll.setVisibility(android.widget.ScrollView.GONE);

        root.addView(readerScroll, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1
        ));

        pageInfo = new TextView(this);
        pageInfo.setText("اختر صورة أو افتح فصلاً من الرابط");
        pageInfo.setTextColor(Color.WHITE);
        pageInfo.setGravity(Gravity.CENTER);
        pageInfo.setPadding(0, 8, 0, 8);
        root.addView(pageInfo);

        Button translateButton = new Button(this);
        translateButton.setText("ترجمة الصفحة");
        root.addView(translateButton);

        webView = new WebView(this);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.setWebViewClient(new WebViewClient());
        webView.setVisibility(WebView.GONE);

        root.addView(webView, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1
        ));

        openButton.setOnClickListener(v -> openChapter());
        extractButton.setOnClickListener(v -> extractImages());
        readerButton.setOnClickListener(v -> showReader());
        chooseButton.setOnClickListener(v -> chooseImage());

        translateButton.setOnClickListener(v ->
            Toast.makeText(
                this,
                "محرك الترجمة قيد التطوير",
                Toast.LENGTH_SHORT
            ).show()
        );

        setContentView(root);
    }

    private void openChapter() {
        String url = urlInput.getText().toString().trim();

        if (url.isEmpty()) {
            Toast.makeText(this, "أدخل رابط الفصل أولاً",
                Toast.LENGTH_SHORT).show();
            return;
        }

        if (!url.startsWith("https://") &&
            !url.startsWith("http://")) {
            url = "https://" + url;
        }

        if (!url.startsWith("https://")) {
            Toast.makeText(this, "استخدم رابط HTTPS آمن",
                Toast.LENGTH_SHORT).show();
            return;
        }

        readerScroll.setVisibility(android.widget.ScrollView.GONE);
        pageView.setVisibility(ImageView.GONE);
        webView.setVisibility(WebView.VISIBLE);

        pageInfo.setText("جاري فتح الفصل...");
        webView.loadUrl(url);
    }

    private void extractImages() {
        if (webView.getVisibility() != WebView.VISIBLE) {
            Toast.makeText(this, "افتح الفصل أولاً",
                Toast.LENGTH_SHORT).show();
            return;
        }

        String script =
            "(function() {" +
            "var imgs = Array.from(document.images);" +
            "return JSON.stringify(imgs.map(function(img) {" +
            "return img.currentSrc || img.src;" +
            "}).filter(function(src) {" +
            "return src && /^https?:/.test(src);" +
            "}));" +
            "})()";

        webView.evaluateJavascript(script, value -> {
            try {
                Object decoded =
                    new org.json.JSONTokener(value).nextValue();

                if (!(decoded instanceof String)) {
                    pageInfo.setText("تعذر قراءة الصور");
                    return;
                }

                org.json.JSONArray images =
                    new org.json.JSONArray((String) decoded);

                extractedImages = images;

                pageInfo.setText(
                    "تم العثور على " + images.length() + " صورة"
                );

            } catch (Exception e) {
                pageInfo.setText("حدث خطأ أثناء استخراج الصور");
            }
        });
    }

    private void showReader() {
        if (extractedImages.length() == 0) {
            Toast.makeText(this, "استخرج صور الفصل أولاً",
                Toast.LENGTH_SHORT).show();
            return;
        }

        readerContainer.removeAllViews();

        for (int i = 0; i < extractedImages.length(); i++) {
            String imageUrl = extractedImages.optString(i);

            TextView page = new TextView(this);
            page.setText("صفحة " + (i + 1) + "\n" + imageUrl);
            page.setTextColor(Color.WHITE);
            page.setPadding(12, 16, 12, 16);

            readerContainer.addView(page);
        }

        webView.setVisibility(WebView.GONE);
        pageView.setVisibility(ImageView.GONE);
        readerScroll.setVisibility(
            android.widget.ScrollView.VISIBLE
        );

        pageInfo.setText(
            "عدد الصور: " + extractedImages.length()
        );
    }

    private void chooseImage() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, PICK_IMAGE);
    }

    @Override
    protected void onActivityResult(
        int requestCode,
        int resultCode,
        Intent data
    ) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_IMAGE &&
            resultCode == RESULT_OK &&
            data != null) {

            Uri imageUri = data.getData();

            if (imageUri != null) {
                webView.setVisibility(WebView.GONE);
                readerScroll.setVisibility(
                    android.widget.ScrollView.GONE
                );
                pageView.setVisibility(ImageView.VISIBLE);
                pageView.setImageURI(imageUri);
                pageInfo.setText("تم تحميل صفحة المانهوا");
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (readerScroll != null &&
            readerScroll.getVisibility() == android.view.View.VISIBLE) {

            readerScroll.setVisibility(
                android.widget.ScrollView.GONE
            );
            webView.setVisibility(WebView.VISIBLE);

        } else if (webView != null &&
            webView.getVisibility() == WebView.VISIBLE &&
            webView.canGoBack()) {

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
