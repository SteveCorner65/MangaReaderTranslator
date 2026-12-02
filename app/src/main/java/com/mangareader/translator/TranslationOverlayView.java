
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

        public final String text;
        public final Rect bounds;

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

    private final TextPaint textPaint =
        new TextPaint(Paint.ANTI_ALIAS_FLAG);

    private final RectF drawingRect =
        new RectF();

    private final int minimumTextSize;
    private final int maximumTextSize;

    public TranslationOverlayView(Context context) {
        super(context);

        setWillNotDraw(false);

        float density =
            getResources().getDisplayMetrics().density;

        minimumTextSize =
            Math.max(8, (int) (9 * density));

        maximumTextSize =
            Math.max(16, (int) (28 * density));

        textPaint.setTypeface(
            Typeface.create(
                "sans-serif",
                Typeface.BOLD
            )
        );

        textPaint.setTextAlign(Paint.Align.CENTER);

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
            imageWidth = 0;
            imageHeight = 0;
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
                        line.text.trim(),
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

        /*
         * مطابقة FIT_CENTER:
         * نستخدم مقياساً موحداً ونحسب الإزاحة
         * حتى تبقى إحداثيات OCR فوق الصورة نفسها.
         */
        float scale = Math.min(
            (float) getWidth() / imageWidth,
            (float) getHeight() / imageHeight
        );

        float drawnWidth = imageWidth * scale;
        float drawnHeight = imageHeight * scale;

        float offsetX =
            (getWidth() - drawnWidth) / 2f;

        float offsetY =
            (getHeight() - drawnHeight) / 2f;

        canvas.save();

        canvas.clipRect(
            offsetX,
            offsetY,
            offsetX + drawnWidth,
            offsetY + drawnHeight
        );

        for (OverlayLine line : lines) {

            if (line == null ||
                line.bounds == null ||
                line.text == null) {
                continue;
            }

            drawTranslatedLine(
                canvas,
                line,
                scale,
                offsetX,
                offsetY
            );
        }

        canvas.restore();
    }

    private void drawTranslatedLine(
        Canvas canvas,
        OverlayLine line,
        float scale,
        float offsetX,
        float offsetY
    ) {

        Rect bounds = line.bounds;

        float left =
            bounds.left * scale + offsetX;

        float top =
            bounds.top * scale + offsetY;

        float right =
            bounds.right * scale + offsetX;

        float bottom =
            bounds.bottom * scale + offsetY;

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

        drawingRect.left =
            Math.max(offsetX, drawingRect.left);

        drawingRect.top =
            Math.max(offsetY, drawingRect.top);

        drawingRect.right =
            Math.min(offsetX + imageWidth * scale,
                drawingRect.right);

        drawingRect.bottom =
            Math.min(offsetY + imageHeight * scale,
                drawingRect.bottom);

        if (drawingRect.isEmpty()) {
            return;
        }

        int backgroundColor =
            getBackgroundColor(bounds);

        if (!backgroundErased) {

            backgroundPaint.setColor(backgroundColor);

            float radius = Math.max(
                2f,
                Math.min(8f, boxHeight * 0.15f)
            );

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
            line.text,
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

        if (text == null || text.trim().isEmpty()) {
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
                (int) (availableHeight * 0.72f)
            )
        );

        StaticLayout layout = null;

        while (textSize >= minimumTextSize) {

            textPaint.setTextSize(textSize);
            textPaint.setColor(color);

            layout = createLayout(
                text.trim(),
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
         * إذا بقي النص أطول من المساحة حتى عند أصغر خط،
         * نعرض الجزء الذي تسمح به حدود المنطقة بدلاً من
         * السماح له بالخروج فوق بقية الصورة.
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
                    textPaint,
                    layoutWidth
                )
                .setAlignment(
                    Layout.Alignment.ALIGN_CENTER
                )
                .setTextDirection(
                    TextDirectionHeuristics.RTL
                )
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

        for (int i = 0; i <= 4; i++) {

            float fraction = i / 4f;

            int x = left +
                Math.round((right - left) * fraction);

            int y = top +
                Math.round((bottom - top) * fraction);

            // التصحيح: كل عنصر هنا عبارة عن int[]
            // لذلك نوع المصفوفة الكاملة هو int[][].
            int[][] samples = {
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
