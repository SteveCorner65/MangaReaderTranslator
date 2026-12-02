
package com.mangareader.translator;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.view.View;

import java.util.ArrayList;

public class TranslationOverlayView extends View {

    public static class OverlayLine {

        public String text;
        public Rect bounds;

        public OverlayLine(String text, Rect bounds) {
            this.text = text == null ? "" : text;
            this.bounds = bounds == null
                ? new Rect()
                : new Rect(bounds);
        }
    }

    private final ArrayList<OverlayLine> lines =
        new ArrayList<>();

    private Bitmap sourceBitmap;

    private int imageWidth;
    private int imageHeight;

    private boolean backgroundErased = false;

    private final Paint backgroundPaint =
        new Paint(Paint.ANTI_ALIAS_FLAG);

    private final TextPaint layoutPaint =
        new TextPaint(Paint.ANTI_ALIAS_FLAG);

    private final RectF drawingRect = new RectF();

    private final int minimumTextSize;
    private final int maximumTextSize;

    public TranslationOverlayView(Context context) {
        super(context);

        setWillNotDraw(false);

        float density =
            getResources().getDisplayMetrics().density;

        minimumTextSize =
            Math.max(7, (int) (8 * density));

        maximumTextSize =
            Math.max(16, (int) (30 * density));

        layoutPaint.setTypeface(
            Typeface.create("sans-serif", Typeface.BOLD)
        );

        // StaticLayout يتولى محاذاة النص بنفسه.
        layoutPaint.setTextAlign(Paint.Align.LEFT);

        backgroundPaint.setStyle(Paint.Style.FILL);
    }

    public void setImageSize(int width, int height) {

        if (width <= 0 || height <= 0) {
            return;
        }

        imageWidth = width;
        imageHeight = height;

        invalidate();
    }

    public void setSourceBitmap(Bitmap bitmap) {

        if (bitmap == null || bitmap.isRecycled()) {
            sourceBitmap = null;
            invalidate();
            return;
        }

        sourceBitmap = bitmap;

        imageWidth = bitmap.getWidth();
        imageHeight = bitmap.getHeight();

        invalidate();
    }

    public void setBackgroundErased(boolean erased) {

        backgroundErased = erased;
        invalidate();
    }

    public void setLines(ArrayList<OverlayLine> newLines) {

        lines.clear();

        if (newLines != null) {

            for (OverlayLine line : newLines) {

                if (line == null ||
                    line.text == null ||
                    line.text.trim().isEmpty() ||
                    line.bounds == null ||
                    line.bounds.isEmpty()) {
                    continue;
                }

                lines.add(
                    new OverlayLine(
                        line.text,
                        line.bounds
                    )
                );
            }
        }

        invalidate();
    }

    public void clear() {

        lines.clear();
        invalidate();
    }

    public void releaseSourceBitmap() {

        // الصورة مملوكة لـ MainActivity.
        // نفصل المرجع فقط ولا نستدعي recycle.

        sourceBitmap = null;

        imageWidth = 0;
        imageHeight = 0;

        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {

        super.onDraw(canvas);

        if (lines.isEmpty() ||
            imageWidth <= 0 ||
            imageHeight <= 0 ||
            getWidth() <= 0 ||
            getHeight() <= 0) {
            return;
        }

        // نحافظ على طريقة القياس الحالية.
        float scaleX =
            (float) getWidth() / imageWidth;

        float scaleY =
            (float) getHeight() / imageHeight;

        canvas.save();

        for (OverlayLine line : lines) {

            if (line == null ||
                line.bounds == null ||
                line.text == null) {
                continue;
            }

            drawTranslatedLine(
                canvas,
                line,
                scaleX,
                scaleY
            );
        }

        canvas.restore();
    }

    private void drawTranslatedLine(
        Canvas canvas,
        OverlayLine line,
        float scaleX,
        float scaleY
    ) {

        Rect bounds = line.bounds;

        float left = bounds.left * scaleX;
        float top = bounds.top * scaleY;
        float right = bounds.right * scaleX;
        float bottom = bounds.bottom * scaleY;

        if (right <= left || bottom <= top) {
            return;
        }

        float boxWidth = right - left;
        float boxHeight = bottom - top;

        float horizontalPadding =
            Math.max(2f, boxWidth * 0.07f);

        float verticalPadding =
            Math.max(2f, boxHeight * 0.08f);

        drawingRect.set(
            left - horizontalPadding,
            top - verticalPadding,
            right + horizontalPadding,
            bottom + verticalPadding
        );

        // منع الرسم خارج حدود الصورة.
        drawingRect.left =
            Math.max(0, drawingRect.left);

        drawingRect.top =
            Math.max(0, drawingRect.top);

        drawingRect.right =
            Math.min(getWidth(), drawingRect.right);

        drawingRect.bottom =
            Math.min(getHeight(), drawingRect.bottom);

        if (drawingRect.isEmpty()) {
            return;
        }

        int backgroundColor =
            getBackgroundColor(bounds);

        if (!backgroundErased) {

            backgroundPaint.setColor(backgroundColor);

            float radius =
                Math.max(2f, Math.min(8f, boxHeight * 0.15f));

            canvas.drawRoundRect(
                drawingRect,
                radius,
                radius,
                backgroundPaint
            );
        }

        int textColor =
            getReadableTextColor(backgroundColor);

        drawArabicText(
            canvas,
            line.text.trim(),
            drawingRect,
            textColor
        );
    }

    private void drawArabicText(
        Canvas canvas,
        String text,
        RectF area,
        int color
    ) {

        if (text == null || text.isEmpty()) {
            return;
        }

        float horizontalPadding =
            Math.max(2f, area.width() * 0.06f);

        float verticalPadding =
            Math.max(1f, area.height() * 0.04f);

        float availableWidth =
            area.width() - horizontalPadding * 2;

        float availableHeight =
            area.height() - verticalPadding * 2;

        if (availableWidth <= 2 ||
            availableHeight <= 2) {
            return;
        }

        int textSize = Math.min(
            maximumTextSize,
            Math.max(
                minimumTextSize,
                (int) (availableHeight * 0.75f)
            )
        );

        StaticLayout layout = null;

        // نحاول تصغير الخط تدريجياً حتى يتناسب.
        while (textSize >= minimumTextSize) {

            layoutPaint.setTextSize(textSize);
            layoutPaint.setColor(color);

            layout = createLayout(
                text,
                availableWidth
            );

            if (layout != null &&
                layout.getHeight() <= availableHeight) {
                break;
            }

            textSize--;
        }

        if (layout == null) {
            return;
        }

        /*
         * إذا لم تتسع الترجمة حتى بأصغر حجم:
         * نعرضها داخل المنطقة مع قص الجزء الزائد،
         * بدلاً من إخفائها بالكامل.
         */
        float x =
            area.centerX() - layout.getWidth() / 2f;

        float y =
            area.centerY() - layout.getHeight() / 2f;

        canvas.save();

        canvas.clipRect(area);

        canvas.translate(x, y);

        layout.draw(canvas);

        canvas.restore();
    }

    private StaticLayout createLayout(
        String text,
        float width
    ) {

        try {

            int layoutWidth =
                Math.max(1, (int) width);

            return StaticLayout.Builder
                .obtain(
                    text,
                    0,
                    text.length(),
                    layoutPaint,
                    layoutWidth
                )
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setIncludePad(false)
                .setLineSpacing(0f, 1.0f)
                .setBreakStrategy(
                    Layout.BREAK_STRATEGY_SIMPLE
                )
                .setHyphenationFrequency(
                    Layout.HYPHENATION_FREQUENCY_NONE
                )
                .build();

        } catch (Exception error) {

            return null;
        }
    }

    private int getBackgroundColor(Rect bounds) {

        if (sourceBitmap == null ||
            sourceBitmap.isRecycled()) {
            return Color.WHITE;
        }

        int width = sourceBitmap.getWidth();
        int height = sourceBitmap.getHeight();

        if (width <= 0 || height <= 0) {
            return Color.WHITE;
        }

        int left = Math.max(0, bounds.left);
        int top = Math.max(0, bounds.top);

        int right = Math.min(width - 1, bounds.right);
        int bottom = Math.min(height - 1, bounds.bottom);

        if (right <= left || bottom <= top) {
            return Color.WHITE;
        }

        int sampleX = Math.max(
            1,
            Math.min(12, (right - left) / 3)
        );

        int sampleY = Math.max(
            1,
            Math.min(12, (bottom - top) / 3)
        );

        long red = 0;
        long green = 0;
        long blue = 0;

        int count = 0;

        // أخذ عينات من محيط منطقة النص.
        for (int i = 0; i <= 4; i++) {

            float fraction = i / 4f;

            int x = left +
                Math.round((right - left) * fraction);

            int y = top +
                Math.round((bottom - top) * fraction);

            int[] samples = {
                getPixelColor(x, top - sampleY),
                getPixelColor(x, bottom + sampleY),
                getPixelColor(left - sampleX, y),
                getPixelColor(right + sampleX, y)
            };

            for (int[] sample : samples) {

                if (sample == null) {
                    continue;
                }

                red += sample[0];
                green += sample[1];
                blue += sample[2];

                count++;
            }
        }

        if (count == 0) {
            return Color.WHITE;
        }

        return Color.rgb(
            (int) (red / count),
            (int) (green / count),
            (int) (blue / count)
        );
    }

    private int[] getPixelColor(int x, int y) {

        if (sourceBitmap == null ||
            sourceBitmap.isRecycled()) {
            return null;
        }

        if (x < 0 ||
            y < 0 ||
            x >= sourceBitmap.getWidth() ||
            y >= sourceBitmap.getHeight()) {
            return null;
        }

        try {

            int color = sourceBitmap.getPixel(x, y);

            return new int[] {
                Color.red(color),
                Color.green(color),
                Color.blue(color)
            };

        } catch (Exception error) {

            return null;
        }
    }

    private int getReadableTextColor(int backgroundColor) {

        double luminance =
            0.299 * Color.red(backgroundColor) +
            0.587 * Color.green(backgroundColor) +
            0.114 * Color.blue(backgroundColor);

        return luminance >= 145
            ? Color.rgb(25, 23, 28)
            : Color.WHITE;
    }
}
