
package com.mangareader.translator;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ScrollView;
import android.widget.Toast;

import android.os.Handler;
import android.os.Looper;

import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import com.google.mlkit.nl.translate.TranslateLanguage;


public class MainActivity extends Activity {

    private static class TranslatedLine {

        String originalText;
        String translatedText;
        Rect bounds;

        TranslatedLine(String originalText, Rect bounds) {
            this.originalText = originalText;
            this.bounds = new Rect(bounds);
        }
    }


    private static final int PICK_IMAGE = 100;

    private static final int MAX_IMAGE_BYTES =
        20 * 1024 * 1024;

    private static final int MAX_CHAPTER_PAGES = 250;

    private static final int BG =
        Color.rgb(19, 17, 29);

    private static final int CARD =
        Color.rgb(34, 30, 49);

    private static final int PURPLE =
        Color.rgb(135, 75, 245);

    private static final int WHITE =
        Color.WHITE;


    private LinearLayout root;
    private LinearLayout homePanel;
    private LinearLayout browserPanel;
    private LinearLayout readerPanel;
    private LinearLayout readerContainer;

    private ScrollView readerScroll;

    private WebView webView;

    private EditText urlInput;

    private TextView pageInfo;
    private TextView readerStatus;

    private Button translateButton;


    private org.json.JSONArray extractedImages =
        new org.json.JSONArray();


    private final ArrayList<TranslationOverlayView> pageOverlays =
        new ArrayList<>();

    private final ArrayList<TextView> pageTranslationViews =
        new ArrayList<>();

    private final ArrayList<ArrayList<TranslatedLine>> pageTranslatedLines =
        new ArrayList<>();

    private final ArrayList<ArrayList<TranslatedLine>> pageOcrCache =
        new ArrayList<>();

    private final ArrayList<Boolean> pageOcrCompleted =
        new ArrayList<>();

    private final ArrayList<Boolean> pageTextRemovalAttempted =
        new ArrayList<>();

    private final ArrayList<Boolean> pageTextRemoved =
        new ArrayList<>();

    private final ArrayList<Bitmap> pageBitmaps =
        new ArrayList<>();

    private final ArrayList<ImageView> pageImageViews =
        new ArrayList<>();

    private final ArrayList<Boolean> pageLoadFinished =
        new ArrayList<>();


    private final ExecutorService imageExecutor =
        Executors.newFixedThreadPool(3);

    private final Handler mainHandler =
        new Handler(Looper.getMainLooper());


    private TextRecognizer textRecognizer;
    private Translator translator;


    private boolean translationRunning = false;

    private int translationSession = 0;

    private int readerGeneration = 0;

    private int successfulTranslations = 0;

    private int failedTranslations = 0;

    private String currentChapterUrl = "";


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        buildInterface();

        showHome();
    }


    // --------------------------------------------------
    // INTERFACE
    // --------------------------------------------------


    private void buildInterface() {

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        buildHomeScreen();
        buildBrowserScreen();
        buildReaderScreen();

        root.addView(homePanel, matchParams());
        root.addView(browserPanel, matchParams());
        root.addView(readerPanel, matchParams());

        setContentView(root);
    }


    private LinearLayout.LayoutParams matchParams() {

        return new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.MATCH_PARENT
        );
    }


    private GradientDrawable roundedBackground(int color) {

        GradientDrawable drawable =
            new GradientDrawable();

        drawable.setColor(color);
        drawable.setCornerRadius(24);

        drawable.setStroke(
            1,
            Color.rgb(65, 55, 88)
        );

        return drawable;
    }


    private TextView makeText(String value, int size) {

        TextView text = new TextView(this);

        text.setText(value);
        text.setTextColor(WHITE);
        text.setTextSize(size);

        return text;
    }


    private Button makeButton(String value) {

        Button button = new Button(this);

        button.setText(value);
        button.setTextColor(WHITE);
        button.setTextSize(14);
        button.setAllCaps(false);

        button.setBackgroundTintList(
            android.content.res.ColorStateList.valueOf(PURPLE)
        );

        return button;
    }


    private void buildHomeScreen() {

        homePanel = new LinearLayout(this);
        homePanel.setOrientation(LinearLayout.VERTICAL);
        homePanel.setPadding(20, 28, 20, 20);
        homePanel.setBackgroundColor(BG);

        TextView title = makeText("Manga Reader", 27);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(
            null,
            android.graphics.Typeface.BOLD
        );
        homePanel.addView(title);

        TextView subtitle = makeText("TRANSLATOR", 15);
        subtitle.setTextColor(Color.rgb(178, 132, 255));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, 4, 0, 30);
        homePanel.addView(subtitle);

        TextView welcome = makeText(
            "اقرأ المانهوا بطريقتك",
            19
        );

        welcome.setTypeface(
            null,
            android.graphics.Typeface.BOLD
        );

        welcome.setPadding(4, 0, 4, 12);
        homePanel.addView(welcome);

        urlInput = new EditText(this);
        urlInput.setSingleLine(true);
        urlInput.setHint("ضع رابط الفصل هنا");
        urlInput.setTextColor(WHITE);
        urlInput.setHintTextColor(Color.LTGRAY);
        urlInput.setPadding(16, 14, 16, 14);
        urlInput.setBackground(roundedBackground(CARD));

        urlInput.setInputType(
            android.text.InputType.TYPE_CLASS_TEXT |
            android.text.InputType.TYPE_TEXT_VARIATION_URI
        );

        homePanel.addView(urlInput);

        Button openButton = makeButton("فتح الفصل");

        LinearLayout.LayoutParams openParams =
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );

        openParams.setMargins(0, 14, 0, 12);
        homePanel.addView(openButton, openParams);

        Button chooseButton =
            makeButton("اختيار صورة من الهاتف");

        chooseButton.setBackgroundTintList(
            android.content.res.ColorStateList.valueOf(CARD)
        );

        homePanel.addView(chooseButton);

        TextView hint = makeText(
            "بعد فتح الفصل يمكنك استخراج الصور والانتقال إلى وضع القراءة.",
            13
        );

        hint.setTextColor(Color.LTGRAY);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(12, 25, 12, 0);
        homePanel.addView(hint);

        openButton.setOnClickListener(v -> openChapter());
        chooseButton.setOnClickListener(v -> chooseImage());
    }


    private void buildBrowserScreen() {

        browserPanel = new LinearLayout(this);
        browserPanel.setOrientation(LinearLayout.VERTICAL);
        browserPanel.setPadding(12, 8, 12, 8);
        browserPanel.setBackgroundColor(BG);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);

        Button backButton = makeButton("رجوع");

        backButton.setBackgroundTintList(
            android.content.res.ColorStateList.valueOf(CARD)
        );

        TextView browserTitle = makeText("تصفح الفصل", 18);
        browserTitle.setGravity(Gravity.CENTER);

        Button extractButton = makeButton("استخراج الصور");

        toolbar.addView(backButton);

        toolbar.addView(
            browserTitle,
            new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1
            )
        );

        toolbar.addView(extractButton);
        browserPanel.addView(toolbar);

        pageInfo = makeText(
            "افتح الفصل لاستخراج صوره",
            13
        );

        pageInfo.setGravity(Gravity.CENTER);
        pageInfo.setPadding(4, 8, 4, 8);
        browserPanel.addView(pageInfo);

        Button readerButton = makeButton("عرض صور الفصل");
        browserPanel.addView(readerButton);

        webView = new WebView(this);

        WebSettings settings = webView.getSettings();

        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setLoadsImagesAutomatically(true);

        settings.setMixedContentMode(
            WebSettings.MIXED_CONTENT_NEVER_ALLOW
        );

        webView.setWebViewClient(new WebViewClient() {

            @Override
            public void onPageFinished(
                WebView view,
                String url
            ) {

                super.onPageFinished(view, url);

                if (pageInfo != null &&
                    view == webView) {

                    pageInfo.setText(
                        "تم فتح الصفحة. اضغط استخراج الصور."
                    );
                }
            }
        });

        browserPanel.addView(
            webView,
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1
            )
        );

        backButton.setOnClickListener(v -> showHome());
        extractButton.setOnClickListener(v -> extractImages());
        readerButton.setOnClickListener(v -> showReader());
    }


    private void buildReaderScreen() {

        readerPanel = new LinearLayout(this);
        readerPanel.setOrientation(LinearLayout.VERTICAL);
        readerPanel.setBackgroundColor(BG);
        readerPanel.setPadding(8, 8, 8, 0);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setPadding(4, 4, 4, 8);

        Button backButton = makeButton("رجوع");

        backButton.setBackgroundTintList(
            android.content.res.ColorStateList.valueOf(CARD)
        );

        TextView readerTitle = makeText("القارئ", 17);
        readerTitle.setGravity(Gravity.CENTER);

        translateButton = makeButton("ترجمة الفصل");
        translateButton.setTextSize(12);
        translateButton.setEnabled(false);

        toolbar.addView(backButton);

        toolbar.addView(
            readerTitle,
            new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1
            )
        );

        toolbar.addView(translateButton);
        readerPanel.addView(toolbar);

        readerStatus = makeText(
            "افتح فصلاً واستخرج صوره أولاً",
            12
        );

        readerStatus.setGravity(Gravity.CENTER);
        readerStatus.setPadding(4, 4, 4, 8);
        readerPanel.addView(readerStatus);

        readerScroll = new ScrollView(this);
        readerScroll.setFillViewport(true);
        readerScroll.setVerticalScrollBarEnabled(true);

        readerContainer = new LinearLayout(this);
        readerContainer.setOrientation(LinearLayout.VERTICAL);
        readerContainer.setBackgroundColor(BG);

        readerScroll.addView(readerContainer);

        readerPanel.addView(
            readerScroll,
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1
            )
        );

        backButton.setOnClickListener(v -> showBrowser());
        translateButton.setOnClickListener(v -> translateChapter());
    }


    // --------------------------------------------------
    // SCREEN NAVIGATION
    // --------------------------------------------------


    private void showHome() {

        homePanel.setVisibility(View.VISIBLE);
        browserPanel.setVisibility(View.GONE);
        readerPanel.setVisibility(View.GONE);
    }


    private void showBrowser() {

        if (translationRunning) {
            finishTranslation();
        }

        homePanel.setVisibility(View.GONE);
        browserPanel.setVisibility(View.VISIBLE);
        readerPanel.setVisibility(View.GONE);
    }


    private void showReaderScreen() {

        homePanel.setVisibility(View.GONE);
        browserPanel.setVisibility(View.GONE);
        readerPanel.setVisibility(View.VISIBLE);
    }


    // --------------------------------------------------
    // OPEN CHAPTER
    // --------------------------------------------------


    private void openChapter() {

        String url = urlInput.getText().toString().trim();

        if (url.isEmpty()) {

            Toast.makeText(
                this,
                "أدخل رابط الفصل أولاً",
                Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (!url.startsWith("https://") &&
            !url.startsWith("http://")) {

            url = "https://" + url;
        }

        try {

            Uri uri = Uri.parse(url);

            if (!"https".equalsIgnoreCase(uri.getScheme()) ||
                uri.getHost() == null ||
                uri.getHost().trim().isEmpty()) {

                Toast.makeText(
                    this,
                    "أدخل رابط HTTPS صالحاً",
                    Toast.LENGTH_SHORT
                ).show();

                return;
            }

            currentChapterUrl = uri.toString();

            extractedImages = new org.json.JSONArray();

            showBrowser();

            pageInfo.setText("جاري فتح الفصل...");
            webView.loadUrl(currentChapterUrl);

        } catch (Exception error) {

            Toast.makeText(
                this,
                "الرابط غير صالح",
                Toast.LENGTH_SHORT
            ).show();
        }
    }


    // --------------------------------------------------
    // IMAGE EXTRACTION
    // --------------------------------------------------


    private void extractImages() {

        if (webView == null) {
            return;
        }

        pageInfo.setText("جاري البحث عن صور الفصل...");

        final WebView sourceWebView = webView;
        final String sourceUrl = currentChapterUrl;

        String script =
            "(function() {" +
            "var imgs = Array.from(document.querySelectorAll('img'));" +
            "var urls = [];" +
            "imgs.forEach(function(img) {" +
            "var candidates = [" +
            "img.currentSrc," +
            "img.getAttribute('data-src')," +
            "img.getAttribute('data-original')," +
            "img.getAttribute('data-lazy-src')," +
            "img.getAttribute('src')" +
            "];" +
            "for (var i = 0; i < candidates.length; i++) {" +
            "var src = candidates[i];" +
            "if (!src || !src.trim()) continue;" +
            "try {" +
            "var absolute = new URL(src, location.href).href;" +
            "if (absolute.indexOf('https://') === 0) {" +
            "urls.push(absolute);" +
            "break;" +
            "}" +
            "} catch(e) {}" +
            "}" +
            "});" +
            "return JSON.stringify(urls);" +
            "})()";

        sourceWebView.evaluateJavascript(script, value -> {

            if (isFinishing() ||
                isDestroyed() ||
                webView != sourceWebView ||
                !sourceUrl.equals(currentChapterUrl)) {
                return;
            }

            try {

                Object decoded =
                    new org.json.JSONTokener(value).nextValue();

                if (!(decoded instanceof String)) {
                    pageInfo.setText("تعذر قراءة روابط الصور.");
                    return;
                }

                org.json.JSONArray found =
                    new org.json.JSONArray((String) decoded);

                Set<String> uniqueImages =
                    new LinkedHashSet<>();

                for (int i = 0; i < found.length(); i++) {

                    String imageUrl =
                        found.optString(i, "").trim();

                    if (imageUrl.startsWith("https://")) {
                        uniqueImages.add(imageUrl);
                    }
                }

                if (uniqueImages.isEmpty()) {

                    extractedImages = new org.json.JSONArray();

                    pageInfo.setText(
                        "لم يتم العثور على صور. جرّب تمرير الصفحة للأسفل ثم أعد الاستخراج."
                    );

                    return;
                }

                if (uniqueImages.size() > MAX_CHAPTER_PAGES) {

                    pageInfo.setText(
                        "عدد الصور كبير جداً. تم تحديد الحد الأقصى إلى " +
                        MAX_CHAPTER_PAGES +
                        " صفحة."
                    );
                }

                extractedImages = new org.json.JSONArray();

                int count = 0;

                for (String imageUrl : uniqueImages) {

                    if (count >= MAX_CHAPTER_PAGES) {
                        break;
                    }

                    extractedImages.put(imageUrl);
                    count++;
                }

                pageInfo.setText(
                    "تم العثور على " +
                    extractedImages.length() +
                    " صورة"
                );

            } catch (Exception e) {

                pageInfo.setText(
                    "حدث خطأ أثناء استخراج الصور."
                );
            }
        });
    }


    // --------------------------------------------------
    // READER CLEANUP
    // --------------------------------------------------


    private void clearPageData() {

        /*
         * نفصل الصور وطبقات العرض عن الواجهات أولاً.
         * لا نستدعي recycle هنا؛ فقد تكون مهمة OCR أو OpenCV
         * ما زالت تستخدم Bitmap من الخلفية.
         */

        for (ImageView imageView : pageImageViews) {

            if (imageView != null) {
                imageView.setImageDrawable(null);
            }
        }

        for (TranslationOverlayView overlay : pageOverlays) {

            if (overlay != null) {
                overlay.clear();
                overlay.releaseSourceBitmap();
            }
        }

        pageOverlays.clear();
        pageTranslationViews.clear();
        pageTranslatedLines.clear();

        pageOcrCache.clear();
        pageOcrCompleted.clear();
        pageTextRemovalAttempted.clear();
        pageTextRemoved.clear();

        pageBitmaps.clear();
        pageImageViews.clear();
        pageLoadFinished.clear();
    }


    private void showReader() {

        if (extractedImages.length() == 0) {

            Toast.makeText(
                this,
                "استخرج صور الفصل أولاً",
                Toast.LENGTH_SHORT
            ).show();

            return;
        }

        finishTranslation();

        readerGeneration++;

        readerContainer.removeAllViews();

        clearPageData();

        translateButton.setEnabled(false);
        translateButton.setText("انتظر تحميل الصور");

        final int generation = readerGeneration;

        for (int i = 0; i < extractedImages.length(); i++) {

            final int pageIndex = i;

            String imageUrl =
                extractedImages.optString(i);

            LinearLayout pageLayout =
                new LinearLayout(this);

            pageLayout.setOrientation(LinearLayout.VERTICAL);
            pageLayout.setPadding(4, 4, 4, 14);

            pageLayout.setLayoutParams(
                new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            );

            TextView loadingText = makeText(
                "جاري تحميل الصفحة " + (i + 1),
                13
            );

            loadingText.setGravity(Gravity.CENTER);
            loadingText.setPadding(8, 12, 8, 12);

            FrameLayout imageFrame = new FrameLayout(this);
            imageFrame.setBackgroundColor(CARD);

            ImageView pageImage = new ImageView(this);
            pageImage.setBackgroundColor(CARD);

            pageImage.setScaleType(
                ImageView.ScaleType.FIT_CENTER
            );

            pageImage.setAdjustViewBounds(true);

            FrameLayout.LayoutParams imageParams =
                new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT
                );

            imageFrame.addView(pageImage, imageParams);

            TranslationOverlayView overlay =
                new TranslationOverlayView(this);

            overlay.setClickable(false);

            FrameLayout.LayoutParams overlayParams =
                new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                );

            imageFrame.addView(overlay, overlayParams);

            TextView translationStatus =
                makeText("بانتظار الترجمة", 12);

            translationStatus.setGravity(Gravity.RIGHT);

            translationStatus.setTextDirection(
                View.TEXT_DIRECTION_RTL
            );

            translationStatus.setPadding(10, 8, 10, 8);
            translationStatus.setTextColor(Color.LTGRAY);

            pageLayout.addView(loadingText);
            pageLayout.addView(imageFrame);
            pageLayout.addView(translationStatus);

            readerContainer.addView(pageLayout);

            pageOverlays.add(overlay);
            pageTranslationViews.add(translationStatus);

            pageTranslatedLines.add(
                new ArrayList<TranslatedLine>()
            );

            pageOcrCache.add(
                new ArrayList<TranslatedLine>()
            );

            pageOcrCompleted.add(false);
            pageTextRemovalAttempted.add(false);
            pageTextRemoved.add(false);

            pageBitmaps.add(null);
            pageImageViews.add(pageImage);
            pageLoadFinished.add(false);

            loadImageIntoView(
                imageUrl,
                pageImage,
                loadingText,
                overlay,
                pageIndex,
                generation,
                currentChapterUrl
            );
        }

        readerStatus.setText(
            "جاري تجهيز " +
            extractedImages.length() +
            " صفحة..."
        );

        showReaderScreen();
    }


    // --------------------------------------------------
    // IMAGE DOWNLOAD
    // --------------------------------------------------


    private Bitmap downloadBitmap(
        String imageUrl,
        String referer
    ) {

        HttpURLConnection connection = null;

        try {

            URL url = new URL(imageUrl);

            if (!"https".equalsIgnoreCase(url.getProtocol())) {
                throw new Exception("HTTPS required");
            }

            connection =
                (HttpURLConnection) url.openConnection();

            connection.setConnectTimeout(15000);
            connection.setReadTimeout(25000);
            connection.setInstanceFollowRedirects(true);
            connection.setUseCaches(true);

            connection.setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36"
            );

            connection.setRequestProperty(
                "Accept",
                "image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8"
            );

            if (referer != null && !referer.trim().isEmpty()) {

                connection.setRequestProperty(
                    "Referer",
                    referer
                );
            }

            try {

                String cookie =
                    CookieManager.getInstance().getCookie(imageUrl);

                if (cookie != null && !cookie.isEmpty()) {

                    connection.setRequestProperty(
                        "Cookie",
                        cookie
                    );
                }

            } catch (Exception ignored) {
                // Cookies are optional.
            }

            connection.connect();

            if (connection.getResponseCode() !=
                HttpURLConnection.HTTP_OK) {

                throw new Exception("Image loading failed");
            }

            URL finalUrl = connection.getURL();

            if (!"https".equalsIgnoreCase(finalUrl.getProtocol())) {
                throw new Exception("Unsafe redirect");
            }

            int contentLength = connection.getContentLength();

            if (contentLength > MAX_IMAGE_BYTES) {
                throw new Exception("Image too large");
            }

            byte[] data;

            try (
                InputStream input = connection.getInputStream();
                ByteArrayOutputStream output = new ByteArrayOutputStream()
            ) {

                byte[] buffer = new byte[8192];

                int count;
                int total = 0;

                while ((count = input.read(buffer)) != -1) {

                    total += count;

                    if (total > MAX_IMAGE_BYTES) {
                        throw new Exception("Image exceeds size limit");
                    }

                    output.write(buffer, 0, count);
                }

                data = output.toByteArray();
            }

            if (data.length == 0) {
                throw new Exception("Empty image");
            }

            BitmapFactory.Options bounds =
                new BitmapFactory.Options();

            bounds.inJustDecodeBounds = true;

            BitmapFactory.decodeByteArray(
                data,
                0,
                data.length,
                bounds
            );

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                throw new Exception("Invalid image dimensions");
            }

            int sample = 1;

            while (
                bounds.outWidth / sample > 1400 ||
                bounds.outHeight / sample > 4500
            ) {
                sample *= 2;
            }

            BitmapFactory.Options options =
                new BitmapFactory.Options();

            options.inSampleSize = sample;
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;

            Bitmap bitmap = BitmapFactory.decodeByteArray(
                data,
                0,
                data.length,
                options
            );

            if (bitmap == null) {
                throw new Exception("Image decoding failed");
            }

            return bitmap;

        } catch (Exception e) {

            return null;

        } finally {

            if (connection != null) {
                connection.disconnect();
            }
        }
    }


    private void loadImageIntoView(
        String imageUrl,
        ImageView imageView,
        TextView loadingText,
        TranslationOverlayView overlay,
        int pageIndex,
        int generation,
        String referer
    ) {

        try {

            imageExecutor.execute(() -> {

                Bitmap bitmap =
                    downloadBitmap(imageUrl, referer);

                mainHandler.post(() -> {

                    if (isFinishing() ||
                        isDestroyed() ||
                        generation != readerGeneration ||
                        pageIndex < 0 ||
                        pageIndex >= pageBitmaps.size() ||
                        pageIndex >= pageLoadFinished.size()) {

                        if (bitmap != null && !bitmap.isRecycled()) {
                            bitmap.recycle();
                        }

                        return;
                    }

                    pageLoadFinished.set(pageIndex, true);

                    if (bitmap != null) {

                        pageBitmaps.set(pageIndex, bitmap);

                        imageView.setImageBitmap(bitmap);

                        overlay.setSourceBitmap(bitmap);
                        overlay.setBackgroundErased(false);

                        overlay.setImageSize(
                            bitmap.getWidth(),
                            bitmap.getHeight()
                        );

                        loadingText.setVisibility(View.GONE);

                        imageView.requestLayout();
                        overlay.invalidate();

                    } else {

                        loadingText.setText(
                            "تعذر تحميل هذه الصورة"
                        );
                    }

                    updateImageLoadingStatus();
                });
            });

        } catch (RejectedExecutionException error) {

            if (pageIndex >= 0 &&
                pageIndex < pageLoadFinished.size()) {

                pageLoadFinished.set(pageIndex, true);

                loadingText.setText(
                    "تعذر بدء تحميل الصورة"
                );

                updateImageLoadingStatus();
            }
        }
    }


    private void updateImageLoadingStatus() {

        int finished = 0;
        int loaded = 0;

        for (int i = 0; i < pageLoadFinished.size(); i++) {

            if (pageLoadFinished.get(i)) {
                finished++;
            }

            if (pageBitmaps.get(i) != null) {
                loaded++;
            }
        }

        int total = pageLoadFinished.size();

        if (finished < total) {

            readerStatus.setText(
                "جاري تحميل الصور: " +
                finished +
                " / " +
                total
            );

            translateButton.setEnabled(false);
            return;
        }

        if (loaded == 0) {

            readerStatus.setText("تعذر تحميل صور الفصل.");
            translateButton.setEnabled(false);
            return;
        }

        translateButton.setEnabled(true);
        translateButton.setText("ترجمة الفصل");

        if (loaded == total) {

            readerStatus.setText(
                "تم تجهيز جميع الصفحات: " + loaded
            );

        } else {

            readerStatus.setText(
                "تم تحميل " +
                loaded +
                " من " +
                total +
                " صفحة. الصفحات المتعذرة ستُتخطى."
            );
        }
    }


    // --------------------------------------------------
    // TRANSLATION
    // --------------------------------------------------


    private void translateChapter() {

        if (extractedImages.length() == 0) {

            Toast.makeText(
                this,
                "لا توجد صفحات لترجمتها",
                Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (translationRunning) {

            Toast.makeText(
                this,
                "الترجمة قيد التنفيذ بالفعل",
                Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (pageOverlays.size() != extractedImages.length() ||
            pageOcrCache.size() != pageBitmaps.size() ||
            pageTranslatedLines.size() != pageBitmaps.size()) {

            readerStatus.setText(
                "تعذر تجهيز طبقات الترجمة. أعد فتح القارئ."
            );

            return;
        }

        for (Boolean finished : pageLoadFinished) {

            if (!finished) {

                readerStatus.setText(
                    "انتظر حتى ينتهي تحميل الصور."
                );

                return;
            }
        }

        if (!hasAtLeastOneLoadedImage()) {

            readerStatus.setText(
                "لا توجد صور صالحة للترجمة."
            );

            return;
        }

        translationRunning = true;

        final int session = ++translationSession;

        successfulTranslations = 0;
        failedTranslations = 0;

        translateButton.setEnabled(false);
        translateButton.setText("جاري الترجمة...");

        readerStatus.setText(
            "جاري تجهيز الترجمة الإنجليزية ← العربية"
        );

        for (int i = 0; i < pageOverlays.size(); i++) {

            pageOverlays.get(i).clear();
            pageTranslatedLines.get(i).clear();

            Bitmap currentBitmap = pageBitmaps.get(i);

            if (currentBitmap != null &&
                !currentBitmap.isRecycled()) {

                pageOverlays.get(i).setSourceBitmap(currentBitmap);

                pageOverlays.get(i).setImageSize(
                    currentBitmap.getWidth(),
                    currentBitmap.getHeight()
                );
            }

            pageOverlays.get(i).setBackgroundErased(
                pageTextRemoved.get(i)
            );

            pageTranslationViews.get(i).setText(
                "جاري تجهيز الصفحة للترجمة..."
            );
        }

        try {

            textRecognizer =
                TextRecognition.getClient(
                    TextRecognizerOptions.DEFAULT_OPTIONS
                );

            TranslatorOptions options =
                new TranslatorOptions.Builder()
                    .setSourceLanguage(TranslateLanguage.ENGLISH)
                    .setTargetLanguage(TranslateLanguage.ARABIC)
                    .build();

            translator = Translation.getClient(options);

            DownloadConditions conditions =
                new DownloadConditions.Builder().build();

            readerStatus.setText(
                "جاري التحقق من نموذج الترجمة..."
            );

            translator.downloadModelIfNeeded(conditions)

                .addOnSuccessListener(v -> {

                    if (!isCurrentTranslation(session)) {
                        return;
                    }

                    readerStatus.setText(
                        "بدأت ترجمة صفحات الفصل..."
                    );

                    translatePageAt(0, session);
                })

                .addOnFailureListener(e -> {

                    if (isCurrentTranslation(session)) {

                        readerStatus.setText(
                            "تعذر تنزيل نموذج الترجمة. تحقق من الإنترنت."
                        );

                        finishTranslation();
                    }
                });

        } catch (RuntimeException error) {

            readerStatus.setText(
                "تعذر تهيئة محرك الترجمة."
            );

            finishTranslation();
        }
    }


    private boolean isCurrentTranslation(int session) {

        return translationRunning &&
            session == translationSession &&
            !isFinishing() &&
            !isDestroyed();
    }


    private ArrayList<TranslatedLine> copyTranslationLines(
        ArrayList<TranslatedLine> source
    ) {

        ArrayList<TranslatedLine> copy =
            new ArrayList<>();

        if (source == null) {
            return copy;
        }

        for (TranslatedLine line : source) {

            if (line == null || line.bounds == null) {
                continue;
            }

            TranslatedLine cloned =
                new TranslatedLine(
                    line.originalText,
                    line.bounds
                );

            cloned.translatedText = null;

            copy.add(cloned);
        }

        return copy;
    }


    private boolean validPageIndex(int index) {

        return index >= 0 &&
            index < pageBitmaps.size() &&
            index < pageOverlays.size() &&
            index < pageTranslationViews.size() &&
            index < pageOcrCache.size() &&
            index < pageOcrCompleted.size() &&
            index < pageTextRemovalAttempted.size() &&
            index < pageTextRemoved.size() &&
            index < pageTranslatedLines.size() &&
            index < pageImageViews.size();
    }


    private void translatePageAt(
        int index,
        int session
    ) {

        if (!isCurrentTranslation(session)) {
            return;
        }

        if (index >= pageBitmaps.size()) {

            readerStatus.setText(
                "اكتملت معالجة الفصل. نجاح: " +
                successfulTranslations +
                "، تعذر: " +
                failedTranslations
            );

            finishTranslation();
            return;
        }

        readerStatus.setText(
            "جاري تحليل وترجمة الصفحة " +
            (index + 1) +
            " من " +
            pageBitmaps.size()
        );

        if (index < pageTranslationViews.size()) {

            pageTranslationViews.get(index).setText(
                "جاري تحليل النصوص..."
            );
        }

        Bitmap bitmap = pageBitmaps.get(index);

        if (bitmap == null || bitmap.isRecycled()) {

            if (index < pageTranslationViews.size()) {

                pageTranslationViews.get(index).setText(
                    "تم تخطي الصفحة بسبب تعذر تحميلها."
                );
            }

            translatePageAt(index + 1, session);
            return;
        }

        if (validPageIndex(index) &&
            pageOcrCompleted.get(index)) {

            ArrayList<TranslatedLine> cached =
                copyTranslationLines(pageOcrCache.get(index));

            pageTranslatedLines.set(index, cached);

            TranslationOverlayView overlay =
                pageOverlays.get(index);

            overlay.setSourceBitmap(bitmap);

            overlay.setBackgroundErased(
                pageTextRemoved.get(index)
            );

            overlay.setImageSize(
                bitmap.getWidth(),
                bitmap.getHeight()
            );

            if (cached.isEmpty()) {

                pageTranslationViews.get(index).setText(
                    "لم يتم العثور على نص إنجليزي واضح في هذه الصفحة."
                );

                overlay.clear();

                translatePageAt(index + 1, session);
                return;
            }

            pageTranslationViews.get(index).setText(
                "تم تحميل نتائج OCR المحفوظة. جاري الترجمة..."
            );

            translateRecognizedLines(
                cached,
                0,
                index,
                session
            );

            return;
        }

        recognizeAndTranslate(bitmap, index, session);
    }


    // --------------------------------------------------
    // OCR
    // --------------------------------------------------


    private void recognizeAndTranslate(
        Bitmap bitmap,
        int pageIndex,
        int session
    ) {

        if (!isCurrentTranslation(session) ||
            textRecognizer == null ||
            bitmap == null ||
            bitmap.isRecycled()) {
            return;
        }

        try {

            InputImage image =
                InputImage.fromBitmap(bitmap, 0);

            textRecognizer.process(image)

                .addOnSuccessListener(visionText -> {

                    if (!isCurrentTranslation(session) ||
                        !validPageIndex(pageIndex) ||
                        bitmap.isRecycled() ||
                        pageBitmaps.get(pageIndex) != bitmap) {
                        return;
                    }

                    /*
                     * نجمع أسطر OCR أولاً، ثم نمررها إلى
                     * OcrRegionGrouper حتى يحاول ضم الأسطر
                     * المتقاربة في منطقة نصية واحدة.
                     */
                    ArrayList<Text.Line> detectedLines =
                        new ArrayList<>();

                    for (Text.TextBlock block :
                        visionText.getTextBlocks()) {

                        if (block == null ||
                            block.getLines() == null) {
                            continue;
                        }

                        detectedLines.addAll(block.getLines());
                    }

                    ArrayList<OcrRegionGrouper.Region> groupedRegions =
                        OcrRegionGrouper.group(
                            detectedLines,
                            bitmap.getWidth(),
                            bitmap.getHeight()
                        );

                    ArrayList<TranslatedLine> regions =
                        new ArrayList<>();

                    for (OcrRegionGrouper.Region region :
                        groupedRegions) {

                        if (region == null ||
                            region.bounds == null ||
                            region.bounds.isEmpty()) {
                            continue;
                        }

                        String original =
                            normalizeOcrText(region.text);

                        if (original.isEmpty() ||
                            !containsEnglishLetters(original)) {
                            continue;
                        }

                        Rect safeBounds =
                            new Rect(region.bounds);

                        if (!safeBounds.intersect(
                            0,
                            0,
                            bitmap.getWidth(),
                            bitmap.getHeight()
                        )) {
                            continue;
                        }

                        regions.add(
                            new TranslatedLine(
                                original,
                                safeBounds
                            )
                        );
                    }

                    if (!validPageIndex(pageIndex)) {
                        return;
                    }

                    pageOcrCache.set(
                        pageIndex,
                        copyTranslationLines(regions)
                    );

                    pageOcrCompleted.set(pageIndex, true);

                    TranslationOverlayView overlay =
                        pageOverlays.get(pageIndex);

                    overlay.setImageSize(
                        bitmap.getWidth(),
                        bitmap.getHeight()
                    );

                    overlay.setSourceBitmap(bitmap);

                    overlay.setBackgroundErased(
                        pageTextRemoved.get(pageIndex)
                    );

                    if (regions.isEmpty()) {

                        pageTranslationViews.get(pageIndex).setText(
                            "لم يتم العثور على نص إنجليزي واضح في هذه الصفحة."
                        );

                        overlay.clear();

                        translatePageAt(pageIndex + 1, session);
                        return;
                    }

                    pageTranslatedLines.set(
                        pageIndex,
                        copyTranslationLines(regions)
                    );

                    pageTranslationViews.get(pageIndex).setText(
                        "تم العثور على " +
                        regions.size() +
                        " منطقة نصية. جاري تجهيز الصورة..."
                    );

                    removeTextThenTranslate(
                        bitmap,
                        regions,
                        pageIndex,
                        session
                    );
                })

                .addOnFailureListener(e -> {

                    if (isCurrentTranslation(session) &&
                        validPageIndex(pageIndex)) {

                        pageTranslationViews.get(pageIndex).setText(
                            "تعذر التعرف على النص في هذه الصفحة."
                        );

                        translatePageAt(pageIndex + 1, session);
                    }
                });

        } catch (RuntimeException error) {

            if (isCurrentTranslation(session) &&
                validPageIndex(pageIndex)) {

                pageTranslationViews.get(pageIndex).setText(
                    "تعذر بدء تحليل النص في هذه الصفحة."
                );

                translatePageAt(pageIndex + 1, session);
            }
        }
    }


    // --------------------------------------------------
    // IMAGE TEXT REMOVAL
    // --------------------------------------------------


    private void removeTextThenTranslate(
        Bitmap bitmap,
        ArrayList<TranslatedLine> regions,
        int pageIndex,
        int session
    ) {

        if (!isCurrentTranslation(session) ||
            !validPageIndex(pageIndex) ||
            bitmap == null ||
            bitmap.isRecycled()) {
            return;
        }

        TranslationOverlayView overlay =
            pageOverlays.get(pageIndex);

        if (pageTextRemovalAttempted.get(pageIndex)) {

            overlay.setSourceBitmap(pageBitmaps.get(pageIndex));

            overlay.setBackgroundErased(
                pageTextRemoved.get(pageIndex)
            );

            translateRecognizedLines(
                regions,
                0,
                pageIndex,
                session
            );

            return;
        }

        ArrayList<Rect> bounds =
            new ArrayList<>();

        for (TranslatedLine line : regions) {

            if (line != null && line.bounds != null) {
                bounds.add(new Rect(line.bounds));
            }
        }

        if (bounds.isEmpty()) {

            overlay.setSourceBitmap(bitmap);
            overlay.setBackgroundErased(false);

            translateRecognizedLines(
                regions,
                0,
                pageIndex,
                session
            );

            return;
        }

        pageTranslationViews.get(pageIndex).setText(
            "جاري محاولة إزالة النص الأصلي..."
        );

        try {

            imageExecutor.execute(() -> {

                Bitmap cleaned = null;

                try {

                    cleaned =
                        ImageTextRemover.removeText(
                            bitmap,
                            bounds
                        );

                } catch (RuntimeException | LinkageError error) {

                    cleaned = null;
                }

                final Bitmap result = cleaned;

                mainHandler.post(() -> {

                    if (!isCurrentTranslation(session) ||
                        !validPageIndex(pageIndex) ||
                        pageBitmaps.get(pageIndex) != bitmap) {

                        if (result != null &&
                            result != bitmap &&
                            !result.isRecycled()) {
                            result.recycle();
                        }

                        return;
                    }

                    if (result != null &&
                        result != bitmap &&
                        !result.isRecycled()) {

                        /*
                         * نبدّل الصورة في جميع المراجع أولاً،
                         * ثم نحرر الصورة القديمة بعد ذلك.
                         */
                        pageBitmaps.set(pageIndex, result);

                        ImageView imageView =
                            pageImageViews.get(pageIndex);

                        imageView.setImageBitmap(result);

                        overlay.setSourceBitmap(result);
                        overlay.setBackgroundErased(true);

                        overlay.setImageSize(
                            result.getWidth(),
                            result.getHeight()
                        );

                        pageTextRemoved.set(pageIndex, true);
                        pageTextRemovalAttempted.set(pageIndex, true);

                        imageView.requestLayout();
                        overlay.invalidate();

                        if (!bitmap.isRecycled()) {
                            bitmap.recycle();
                        }

                    } else {

                        pageTextRemoved.set(pageIndex, false);
                        pageTextRemovalAttempted.set(pageIndex, false);

                        overlay.setSourceBitmap(bitmap);
                        overlay.setBackgroundErased(false);

                        overlay.setImageSize(
                            bitmap.getWidth(),
                            bitmap.getHeight()
                        );
                    }

                    pageTranslatedLines.set(
                        pageIndex,
                        copyTranslationLines(regions)
                    );

                    translateRecognizedLines(
                        regions,
                        0,
                        pageIndex,
                        session
                    );
                });
            });

        } catch (RejectedExecutionException error) {

            pageTextRemoved.set(pageIndex, false);
            pageTextRemovalAttempted.set(pageIndex, false);

            overlay.setSourceBitmap(bitmap);
            overlay.setBackgroundErased(false);

            translateRecognizedLines(
                regions,
                0,
                pageIndex,
                session
            );
        }
    }


    // --------------------------------------------------
    // TEXT NORMALIZATION
    // --------------------------------------------------


    private String normalizeOcrText(String text) {

        if (text == null) {
            return "";
        }

        String normalized =
            text.replace("\r", "\n")
                .replace('\u00A0', ' ')
                .trim();

        String[] lines = normalized.split("\n");

        StringBuilder result = new StringBuilder();

        for (String line : lines) {

            String clean =
                line.trim().replaceAll("[ \\t]+", " ");

            if (clean.isEmpty()) {
                continue;
            }

            if (result.length() > 0) {
                result.append("\n");
            }

            result.append(clean);
        }

        return result.toString().trim();
    }


    private boolean containsEnglishLetters(String text) {

        if (text == null) {
            return false;
        }

        for (int i = 0; i < text.length(); i++) {

            char c = text.charAt(i);

            if ((c >= 'A' && c <= 'Z') ||
                (c >= 'a' && c <= 'z')) {
                return true;
            }
        }

        return false;
    }


    // --------------------------------------------------
    // TRANSLATE OCR REGIONS
    // --------------------------------------------------


    private void translateRecognizedLines(
        ArrayList<TranslatedLine> lines,
        int lineIndex,
        int pageIndex,
        int session
    ) {

        if (!isCurrentTranslation(session) ||
            !validPageIndex(pageIndex)) {
            return;
        }

        if (lineIndex >= lines.size()) {

            updatePageOverlay(pageIndex);

            if (pageIndex < pageTranslationViews.size()) {

                pageTranslationViews.get(pageIndex).setText(
                    "اكتملت ترجمة الصفحة. نجاح: " +
                    successfulTranslations +
                    "، تعذر: " +
                    failedTranslations
                );
            }

            translatePageAt(pageIndex + 1, session);
            return;
        }

        TranslatedLine line = lines.get(lineIndex);

        if (line == null ||
            line.originalText == null ||
            line.originalText.trim().isEmpty()) {

            failedTranslations++;

            translateRecognizedLines(
                lines,
                lineIndex + 1,
                pageIndex,
                session
            );

            return;
        }

        if (translator == null) {
            return;
        }

        try {

            translator.translate(line.originalText)

                .addOnSuccessListener(translatedText -> {

                    if (!isCurrentTranslation(session) ||
                        !validPageIndex(pageIndex)) {
                        return;
                    }

                    String cleanTranslation =
                        translatedText == null
                        ? ""
                        : translatedText.trim();

                    if (!cleanTranslation.isEmpty() &&
                        !cleanTranslation.equals(
                            line.originalText.trim()
                        )) {

                        line.translatedText = cleanTranslation;
                        successfulTranslations++;

                    } else {

                        line.translatedText = null;
                        failedTranslations++;
                    }

                    updatePageOverlay(pageIndex);

                    if (pageIndex < pageTranslationViews.size()) {

                        pageTranslationViews.get(pageIndex).setText(
                            "ترجمة المنطقة " +
                            (lineIndex + 1) +
                            " من " +
                            lines.size()
                        );
                    }

                    translateRecognizedLines(
                        lines,
                        lineIndex + 1,
                        pageIndex,
                        session
                    );
                })

                .addOnFailureListener(e -> {

                    if (!isCurrentTranslation(session) ||
                        !validPageIndex(pageIndex)) {
                        return;
                    }

                    line.translatedText = null;
                    failedTranslations++;

                    updatePageOverlay(pageIndex);

                    if (pageIndex < pageTranslationViews.size()) {

                        pageTranslationViews.get(pageIndex).setText(
                            "ترجمة المنطقة " +
                            (lineIndex + 1) +
                            " من " +
                            lines.size()
                        );
                    }

                    translateRecognizedLines(
                        lines,
                        lineIndex + 1,
                        pageIndex,
                        session
                    );
                });

        } catch (RuntimeException error) {

            if (!isCurrentTranslation(session)) {
                return;
            }

            line.translatedText = null;
            failedTranslations++;

            updatePageOverlay(pageIndex);

            translateRecognizedLines(
                lines,
                lineIndex + 1,
                pageIndex,
                session
            );
        }
    }


    // --------------------------------------------------
    // OVERLAY
    // --------------------------------------------------


    private void updatePageOverlay(int pageIndex) {

        if (pageIndex < 0 ||
            pageIndex >= pageOverlays.size() ||
            pageIndex >= pageTranslatedLines.size()) {
            return;
        }

        ArrayList<TranslatedLine> translatedLines =
            pageTranslatedLines.get(pageIndex);

        ArrayList<TranslationOverlayView.OverlayLine> overlayLines =
            new ArrayList<>();

        for (TranslatedLine line : translatedLines) {

            if (line == null ||
                line.translatedText == null ||
                line.translatedText.trim().isEmpty() ||
                line.bounds == null) {
                continue;
            }

            overlayLines.add(
                new TranslationOverlayView.OverlayLine(
                    line.translatedText,
                    line.bounds
                )
            );
        }

        pageOverlays.get(pageIndex).setLines(overlayLines);
    }


    // --------------------------------------------------
    // LOCAL IMAGE
    // --------------------------------------------------


    private void chooseImage() {

        Intent intent =
            new Intent(Intent.ACTION_OPEN_DOCUMENT);

        intent.setType("image/*");

        intent.addCategory(
            Intent.CATEGORY_OPENABLE
        );

        startActivityForResult(intent, PICK_IMAGE);
    }


    @Override
    protected void onActivityResult(
        int requestCode,
        int resultCode,
        Intent data
    ) {

        super.onActivityResult(
            requestCode,
            resultCode,
            data
        );

        if (requestCode == PICK_IMAGE &&
            resultCode == RESULT_OK &&
            data != null) {

            Uri imageUri = data.getData();

            if (imageUri != null) {

                finishTranslation();

                readerGeneration++;

                extractedImages =
                    new org.json.JSONArray();

                readerContainer.removeAllViews();

                clearPageData();

                translateButton.setEnabled(false);
                translateButton.setText("ترجمة الفصل");

                ImageView selectedImage =
                    new ImageView(this);

                selectedImage.setAdjustViewBounds(true);

                selectedImage.setScaleType(
                    ImageView.ScaleType.FIT_CENTER
                );

                selectedImage.setImageURI(imageUri);

                readerContainer.addView(
                    selectedImage,
                    new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                );

                TextView note = makeText(
                    "ترجمة الصور المختارة من الهاتف ستضاف في مرحلة لاحقة.",
                    13
                );

                note.setGravity(Gravity.CENTER);
                note.setPadding(8, 16, 8, 16);

                readerContainer.addView(note);

                readerStatus.setText("صورة من الهاتف");

                showReaderScreen();
            }
        }
    }


    // --------------------------------------------------
    // CLEANUP
    // --------------------------------------------------


    private void finishTranslation() {

        translationRunning = false;

        translationSession++;

        if (translateButton != null) {

            translateButton.setEnabled(
                !pageBitmaps.isEmpty() &&
                hasAtLeastOneLoadedImage() &&
                allImagesFinished()
            );

            translateButton.setText("ترجمة الفصل");
        }

        if (textRecognizer != null) {

            try {
                textRecognizer.close();
            } catch (RuntimeException ignored) {
            }

            textRecognizer = null;
        }

        if (translator != null) {

            try {
                translator.close();
            } catch (RuntimeException ignored) {
            }

            translator = null;
        }
    }


    private boolean hasAtLeastOneLoadedImage() {

        for (Bitmap bitmap : pageBitmaps) {

            if (bitmap != null && !bitmap.isRecycled()) {
                return true;
            }
        }

        return false;
    }


    private boolean allImagesFinished() {

        for (Boolean finished : pageLoadFinished) {

            if (!Boolean.TRUE.equals(finished)) {
                return false;
            }
        }

        return true;
    }


    @Override
    public void onBackPressed() {

        if (readerPanel != null &&
            readerPanel.getVisibility() == View.VISIBLE) {

            showBrowser();

        } else if (browserPanel != null &&
            browserPanel.getVisibility() == View.VISIBLE) {

            showHome();

        } else {

            super.onBackPressed();
        }
    }


    @Override
    protected void onDestroy() {

        translationRunning = false;

        translationSession++;
        readerGeneration++;

        imageExecutor.shutdownNow();

        if (textRecognizer != null) {

            try {
                textRecognizer.close();
            } catch (RuntimeException ignored) {
            }

            textRecognizer = null;
        }

        if (translator != null) {

            try {
                translator.close();
            } catch (RuntimeException ignored) {
            }

            translator = null;
        }

        if (readerContainer != null) {
            readerContainer.removeAllViews();
        }

        clearPageData();

        if (webView != null) {

            webView.stopLoading();
            webView.loadUrl("about:blank");
            webView.destroy();

            webView = null;
        }

        super.onDestroy();
    }
}
