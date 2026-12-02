
package com.mangareader.translator;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebView;
import android.webkit.WebViewClient;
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
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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

    private static final int BG = Color.rgb(19, 17, 29);
    private static final int CARD = Color.rgb(34, 30, 49);
    private static final int PURPLE = Color.rgb(135, 75, 245);
    private static final int WHITE = Color.WHITE;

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

    private ArrayList<TranslationOverlayView> pageOverlays =
        new ArrayList<>();

    private ArrayList<TextView> pageTranslationViews =
        new ArrayList<>();

    private ArrayList<ArrayList<TranslatedLine>> pageTranslatedLines =
        new ArrayList<>();

    private ExecutorService imageExecutor =
        Executors.newFixedThreadPool(2);

    private Handler mainHandler =
        new Handler(Looper.getMainLooper());

    private TextRecognizer textRecognizer;
    private Translator translator;

    private boolean translationRunning = false;
    private int translationSession = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        buildInterface();
        showHome();
    }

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
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(24);
        drawable.setStroke(1, Color.rgb(65, 55, 88));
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
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        homePanel.addView(title);

        TextView subtitle = makeText("TRANSLATOR", 15);
        subtitle.setTextColor(Color.rgb(178, 132, 255));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, 4, 0, 30);
        homePanel.addView(subtitle);

        TextView welcome = makeText("اقرأ المانهوا بطريقتك", 19);
        welcome.setTypeface(null, android.graphics.Typeface.BOLD);
        welcome.setPadding(4, 0, 4, 12);
        homePanel.addView(welcome);

        urlInput = new EditText(this);
        urlInput.setSingleLine(true);
        urlInput.setHint("ضع رابط الفصل هنا");
        urlInput.setTextColor(WHITE);
        urlInput.setHintTextColor(Color.LTGRAY);
        urlInput.setPadding(16, 14, 16, 14);
        urlInput.setBackground(roundedBackground(CARD));
        homePanel.addView(urlInput);

        Button openButton = makeButton("فتح الفصل");

        LinearLayout.LayoutParams openParams =
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );

        openParams.setMargins(0, 14, 0, 12);
        homePanel.addView(openButton, openParams);

        Button chooseButton = makeButton("اختيار صورة من الهاتف");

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

        toolbar.addView(browserTitle, new LinearLayout.LayoutParams(
            0,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            1
        ));

        toolbar.addView(extractButton);
        browserPanel.addView(toolbar);

        pageInfo = makeText("افتح الفصل لاستخراج صوره", 13);
        pageInfo.setGravity(Gravity.CENTER);
        pageInfo.setPadding(4, 8, 4, 8);
        browserPanel.addView(pageInfo);

        Button readerButton = makeButton("عرض صور الفصل");
        browserPanel.addView(readerButton);

        webView = new WebView(this);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.setWebViewClient(new WebViewClient());

        browserPanel.addView(webView, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1
        ));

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

        toolbar.addView(backButton);

        toolbar.addView(readerTitle, new LinearLayout.LayoutParams(
            0,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            1
        ));

        toolbar.addView(translateButton);
        readerPanel.addView(toolbar);

        readerStatus = makeText(
            "افتح فصلاً واستخرج صوره أولاً", 12
        );

        readerStatus.setGravity(Gravity.CENTER);
        readerStatus.setPadding(4, 4, 4, 8);
        readerPanel.addView(readerStatus);

        readerScroll = new ScrollView(this);
        readerScroll.setFillViewport(true);

        readerContainer = new LinearLayout(this);
        readerContainer.setOrientation(LinearLayout.VERTICAL);
        readerContainer.setBackgroundColor(BG);

        readerScroll.addView(readerContainer);

        readerPanel.addView(readerScroll, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1
        ));

        backButton.setOnClickListener(v -> showBrowser());
        translateButton.setOnClickListener(v -> translateChapter());
    }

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

        if (!url.startsWith("https://")) {
            Toast.makeText(
                this,
                "استخدم رابط HTTPS آمن",
                Toast.LENGTH_SHORT
            ).show();

            return;
        }

        showBrowser();
        pageInfo.setText("جاري فتح الفصل...");
        webView.loadUrl(url);
    }

    private void extractImages() {
        String script =
            "(function() {" +
            "var imgs = Array.from(document.images);" +
            "return JSON.stringify(imgs.map(function(img) {" +
            "return img.currentSrc || img.src;" +
            "}).filter(function(src) {" +
            "return src && /^https:/i.test(src);" +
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
                pageInfo.setText(
                    "حدث خطأ أثناء استخراج الصور"
                );
            }
        });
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

        readerContainer.removeAllViews();

        pageOverlays.clear();
        pageTranslationViews.clear();
        pageTranslatedLines.clear();

        translateButton.setEnabled(true);

        for (int i = 0; i < extractedImages.length(); i++) {
            final int pageIndex = i;

            String imageUrl = extractedImages.optString(i);

            LinearLayout pageLayout = new LinearLayout(this);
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
            pageImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
            pageImage.setAdjustViewBounds(true);

            FrameLayout.LayoutParams imageParams =
                new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT
                );

            imageFrame.addView(pageImage, imageParams);

            TranslationOverlayView overlay =
                new TranslationOverlayView(this);

            FrameLayout.LayoutParams overlayParams =
                new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                );

            imageFrame.addView(overlay, overlayParams);

            TextView translationStatus = makeText(
                "بانتظار الترجمة",
                12
            );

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
            pageTranslatedLines.add(new ArrayList<>());

            loadImageIntoView(
                imageUrl,
                pageImage,
                loadingText,
                overlay
            );
        }

        readerStatus.setText(
            "تم تجهيز " + extractedImages.length() + " صفحة"
        );

        showReaderScreen();
    }

    private Bitmap downloadBitmap(String imageUrl) {
        Bitmap bitmap = null;
        HttpURLConnection connection = null;

        try {
            URL url = new URL(imageUrl);

            if (!"https".equalsIgnoreCase(url.getProtocol())) {
                throw new Exception("HTTPS required");
            }

            connection = (HttpURLConnection) url.openConnection();

            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setInstanceFollowRedirects(true);

            connection.connect();

            if (connection.getResponseCode() != 200) {
                throw new Exception("Image loading failed");
            }

            try (
                InputStream input = connection.getInputStream();
                java.io.ByteArrayOutputStream output =
                    new java.io.ByteArrayOutputStream()
            ) {
                byte[] buffer = new byte[8192];
                int count;
                int total = 0;

                while ((count = input.read(buffer)) != -1) {
                    total += count;

                    if (total > 12 * 1024 * 1024) {
                        throw new Exception("Image too large");
                    }

                    output.write(buffer, 0, count);
                }

                byte[] data = output.toByteArray();

                BitmapFactory.Options bounds =
                    new BitmapFactory.Options();

                bounds.inJustDecodeBounds = true;

                BitmapFactory.decodeByteArray(
                    data,
                    0,
                    data.length,
                    bounds
                );

                if (bounds.outWidth <= 0 ||
                    bounds.outHeight <= 0) {
                    throw new Exception("Invalid image");
                }

                int sample = 1;

                while (bounds.outWidth / sample > 1200 ||
                       bounds.outHeight / sample > 3500) {
                    sample *= 2;
                }

                BitmapFactory.Options options =
                    new BitmapFactory.Options();

                options.inSampleSize = sample;

                bitmap = BitmapFactory.decodeByteArray(
                    data,
                    0,
                    data.length,
                    options
                );
            }

        } catch (Exception e) {
            bitmap = null;

        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }

        return bitmap;
    }

    private void loadImageIntoView(
        String imageUrl,
        ImageView imageView,
        TextView loadingText,
        TranslationOverlayView overlay
    ) {
        imageExecutor.execute(() -> {
            Bitmap bitmap = downloadBitmap(imageUrl);

            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) {
                    recycleBitmap(bitmap);
                    return;
                }

                if (!pageOverlays.contains(overlay)) {
                    recycleBitmap(bitmap);
                    return;
                }

                if (bitmap != null) {
                    imageView.setImageBitmap(bitmap);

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
            });
        });
    }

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

        if (pageOverlays.size() != extractedImages.length()) {
            readerStatus.setText(
                "تعذر تجهيز طبقات الترجمة. أعد فتح القارئ."
            );

            return;
        }

        translationRunning = true;

        final int session = ++translationSession;

        translateButton.setEnabled(false);
        translateButton.setText("جاري الترجمة...");

        readerStatus.setText(
            "جاري تجهيز الترجمة الإنجليزية ← العربية"
        );

        for (int i = 0; i < pageOverlays.size(); i++) {
            pageOverlays.get(i).clear();

            pageTranslatedLines.get(i).clear();

            pageTranslationViews.get(i).setText(
                "جاري تجهيز الصفحة للترجمة..."
            );
        }

        textRecognizer = TextRecognition.getClient(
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
    }

    private boolean isCurrentTranslation(int session) {
        return translationRunning &&
            session == translationSession &&
            !isFinishing() &&
            !isDestroyed();
    }

    private void translatePageAt(int index, int session) {
        if (!isCurrentTranslation(session)) {
            return;
        }

        if (index >= extractedImages.length()) {
            readerStatus.setText(
                "اكتملت ترجمة صفحات الفصل"
            );

            finishTranslation();
            return;
        }

        readerStatus.setText(
            "جاري تحليل وترجمة الصفحة " +
            (index + 1) +
            " من " +
            extractedImages.length()
        );

        if (index < pageTranslationViews.size()) {
            pageTranslationViews.get(index).setText(
                "جاري تحليل النصوص..."
            );
        }

        String imageUrl = extractedImages.optString(index);

        final int pageIndex = index;

        imageExecutor.execute(() -> {
            Bitmap bitmap = downloadBitmap(imageUrl);

            mainHandler.post(() -> {
                if (!isCurrentTranslation(session)) {
                    recycleBitmap(bitmap);
                    return;
                }

                if (bitmap == null) {
                    if (pageIndex < pageTranslationViews.size()) {
                        pageTranslationViews.get(pageIndex).setText(
                            "تعذر تحميل الصفحة لتحليل النص."
                        );
                    }

                    translatePageAt(pageIndex + 1, session);
                    return;
                }

                recognizeAndTranslate(
                    bitmap,
                    pageIndex,
                    session
                );
            });
        });
    }

    private void recognizeAndTranslate(
        Bitmap bitmap,
        int pageIndex,
        int session
    ) {
        if (!isCurrentTranslation(session)) {
            recycleBitmap(bitmap);
            return;
        }

        InputImage image = InputImage.fromBitmap(bitmap, 0);

        textRecognizer.process(image)
            .addOnSuccessListener(visionText -> {
                if (!isCurrentTranslation(session)) {
                    recycleBitmap(bitmap);
                    return;
                }

                ArrayList<TranslatedLine> lines =
                    new ArrayList<>();

                for (Text.TextBlock block :
                    visionText.getTextBlocks()) {

                    for (Text.Line line : block.getLines()) {
                        Rect bounds = line.getBoundingBox();

                        String original =
                            line.getText().trim();

                        if (bounds != null &&
                            !original.isEmpty()) {

                            lines.add(
                                new TranslatedLine(
                                    original,
                                    bounds
                                )
                            );
                        }
                    }
                }

                if (pageIndex >= pageTranslationViews.size() ||
                    pageIndex >= pageTranslatedLines.size() ||
                    pageIndex >= pageOverlays.size()) {

                    recycleBitmap(bitmap);
                    return;
                }

                TranslationOverlayView overlay =
                    pageOverlays.get(pageIndex);

                overlay.setImageSize(
                    bitmap.getWidth(),
                    bitmap.getHeight()
                );

                if (lines.isEmpty()) {
                    pageTranslationViews.get(pageIndex).setText(
                        "لم يتم العثور على نص في هذه الصفحة."
                    );

                    overlay.clear();

                    recycleBitmap(bitmap);

                    translatePageAt(pageIndex + 1, session);
                    return;
                }

                pageTranslatedLines.set(pageIndex, lines);

                pageTranslationViews.get(pageIndex).setText(
                    "تم العثور على " + lines.size() +
                    " سطر. جاري الترجمة..."
                );

                translateRecognizedLines(
                    lines,
                    0,
                    pageIndex,
                    bitmap,
                    new StringBuilder(),
                    session
                );
            })
            .addOnFailureListener(e -> {
                if (isCurrentTranslation(session) &&
                    pageIndex < pageTranslationViews.size()) {

                    pageTranslationViews.get(pageIndex).setText(
                        "تعذر التعرف على النص في هذه الصفحة."
                    );

                    recycleBitmap(bitmap);

                    translatePageAt(pageIndex + 1, session);

                } else {
                    recycleBitmap(bitmap);
                }
            });
    }

    private void translateRecognizedLines(
        ArrayList<TranslatedLine> lines,
        int lineIndex,
        int pageIndex,
        Bitmap bitmap,
        StringBuilder result,
        int session
    ) {
        if (!isCurrentTranslation(session)) {
            recycleBitmap(bitmap);
            return;
        }

        if (lineIndex >= lines.size()) {
            updatePageOverlay(pageIndex);

            if (pageIndex < pageTranslationViews.size()) {
                pageTranslationViews.get(pageIndex).setText(
                    "اكتملت ترجمة " + lines.size() + " سطر."
                );
            }

            recycleBitmap(bitmap);

            translatePageAt(pageIndex + 1, session);
            return;
        }

        TranslatedLine line = lines.get(lineIndex);

        translator.translate(line.originalText)
            .addOnSuccessListener(translatedText -> {
                if (!isCurrentTranslation(session)) {
                    recycleBitmap(bitmap);
                    return;
                }

                line.translatedText = translatedText;

                result.append(translatedText).append("\n");

                updatePageOverlay(pageIndex);

                if (pageIndex < pageTranslationViews.size()) {
                    pageTranslationViews.get(pageIndex).setText(
                        "ترجمة السطر " +
                        (lineIndex + 1) +
                        " من " +
                        lines.size()
                    );
                }

                translateRecognizedLines(
                    lines,
                    lineIndex + 1,
                    pageIndex,
                    bitmap,
                    result,
                    session
                );
            })
            .addOnFailureListener(e -> {
                if (!isCurrentTranslation(session)) {
                    recycleBitmap(bitmap);
                    return;
                }

                line.translatedText = line.originalText;

                result.append(line.originalText).append("\n");

                updatePageOverlay(pageIndex);

                if (pageIndex < pageTranslationViews.size()) {
                    pageTranslationViews.get(pageIndex).setText(
                        "ترجمة السطر " +
                        (lineIndex + 1) +
                        " من " +
                        lines.size()
                    );
                }

                translateRecognizedLines(
                    lines,
                    lineIndex + 1,
                    pageIndex,
                    bitmap,
                    result,
                    session
                );
            });
    }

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
                line.translatedText.trim().isEmpty()) {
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

    private void recycleBitmap(Bitmap bitmap) {
        if (bitmap != null && !bitmap.isRecycled()) {
            bitmap.recycle();
        }
    }

    private void chooseImage() {
        Intent intent = new Intent(
            Intent.ACTION_OPEN_DOCUMENT
        );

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

                extractedImages = new org.json.JSONArray();

                readerContainer.removeAllViews();

                pageOverlays.clear();
                pageTranslationViews.clear();
                pageTranslatedLines.clear();

                translateButton.setEnabled(false);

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

    private void finishTranslation() {
        translationRunning = false;
        translationSession++;

        if (translateButton != null) {
            translateButton.setEnabled(true);
            translateButton.setText("ترجمة الفصل");
        }

        if (textRecognizer != null) {
            textRecognizer.close();
            textRecognizer = null;
        }

        if (translator != null) {
            translator.close();
            translator = null;
        }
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

        imageExecutor.shutdownNow();

        if (textRecognizer != null) {
            textRecognizer.close();
            textRecognizer = null;
        }

        if (translator != null) {
            translator.close();
            translator = null;
        }

        if (webView != null) {
            webView.destroy();
        }

        super.onDestroy();
    }
}
