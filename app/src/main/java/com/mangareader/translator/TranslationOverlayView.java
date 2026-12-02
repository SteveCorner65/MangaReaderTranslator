
package com.mangareader.translator;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.view.View;

import java.util.ArrayList;
import java.util.Arrays;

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

    private final ArrayList<Integer> backgroundColors =
        new ArrayList<>();

    private final Paint backgroundPaint =
        new Paint(Paint.ANTI_ALIAS_FLAG);

    private final TextPaint textPaint =
        new TextPaint(Paint.ANTI_ALIAS_FLAG);

    private Bitmap sourceBitmap;

    private int imageWidth;
    private int imageHeight;

    private boolean backgroundErased = false;

    private static final int DEFAULT_BACKGROUND =
        Color.rgb(250, 248, 242);

    private static final int MIN_TEXT_SIZE = 8;

    private static final int MAX_TEXT_SIZE = 42;

    public TranslationOverlayView(Context context) {
        super(context);

        setWillNotDraw(false);

        backgroundPaint.setColor(DEFAULT_BACKGROUND);

        textPaint.setColor(Color.BLACK);

        textPaint.setTypeface(
            android.graphics.Typeface.create(
                "sans-serif",
                android.graphics.Typeface.NORMAL
            )
        );
    }

    public void setImageSize(int width, int height) {

        imageWidth = Math.max(0, width);
        imageHeight = Math.max(0, height);

        invalidate();
    }

    public void setSourceBitmap(Bitmap bitmap) {

        if (sourceBitmap == bitmap) {
            return;
        }

        sourceBitmap = bitmap;

        rebuildBackgroundColors();

        invalidate();
    }

    public void setBackgroundErased(boolean erased) {

        backgroundErased = erased;

        invalidate();
    }

    public void setLines(ArrayList<OverlayLine> newLines) {

        lines.clear();
        backgroundColors.clear();

        if (newLines != null) {

            for (OverlayLine line : newLines) {

                if (line == null ||
                    line.bounds == null ||
                    line.text.trim().isEmpty()) {
                    continue;
                }

                lines.add(line);
            }
        }

        rebuildBackgroundColors();

        invalidate();
    }

    public void clear() {

        lines.clear();
        backgroundColors.clear();

        invalidate();
    }

    public void releaseSourceBitmap() {

        sourceBitmap = null;

        imageWidth = 0;
        imageHeight = 0;

        lines.clear();
        backgroundColors.clear();

        invalidate();
    }

    private void rebuildBackgroundColors() {

        backgroundColors.clear();

        for (OverlayLine line : lines) {

            if (line == null || line.bounds == null) {

                backgroundColors.add(DEFAULT_BACKGROUND);
                continue;
            }

            backgroundColors.add(
                estimateBackgroundColor(line.bounds)
            );
        }
    }

    private int medianColor(int[] values) {

        if (values.length == 0) {
            return DEFAULT_BACKGROUND;
        }

        Arrays.sort(values);

        return values[values.length / 2];
    }

    private int estimateBackgroundColor(Rect bounds) {

        Bitmap bitmap = sourceBitmap;

        if (bitmap == null || bitmap.isRecycled()) {
            return DEFAULT_BACKGROUND;
        }

        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        if (width <= 0 || height <= 0) {
            return DEFAULT_BACKGROUND;
        }

        int gap = Math.max(
            2,
            Math.min(8, bounds.height() / 10)
        );

        int centerX = bounds.centerX();
        int centerY = bounds.centerY();

        int[][] positions = {
            {bounds.left - gap, centerY},
            {bounds.right + gap, centerY},
            {centerX, bounds.top - gap},
            {centerX, bounds.bottom + gap},
            {bounds.left - gap, bounds.top - gap},
            {bounds.right + gap, bounds.top - gap},
            {bounds.left - gap, bounds.bottom + gap},
            {bounds.right + gap, bounds.bottom + gap}
        };

        int[] red = new int[positions.length];
        int[] green = new int[positions.length];
        int[] blue = new int[positions.length];

        int count = 0;

        for (int[] point : positions) {

            int x = point[0];
            int y = point[1];

            if (x < 0 || y < 0 ||
                x >= width || y >= height) {
                continue;
            }

            try {

                int color = bitmap.getPixel(x, y);

                red[count] = Color.red(color);
                green[count] = Color.green(color);
                blue[count] = Color.blue(color);

                count++;

            } catch (RuntimeException ignored) {
                // Keep the default color if sampling fails.
            }
        }

        if (count == 0) {
            return DEFAULT_BACKGROUND;
        }

        return Color.rgb(
            medianColor(Arrays.copyOf(red, count)),
            medianColor(Arrays.copyOf(green, count)),
            medianColor(Arrays.copyOf(blue, count))
        );
    }

    private int getTextColor(int background) {

        double luminance =
            0.299 * Color.red(background) +
            0.587 * Color.green(background) +
            0.114 * Color.blue(background);

        return luminance < 125
            ? Color.WHITE
            : Color.BLACK;
    }

    private StaticLayout createLayout(
        String text,
        int width,
        float textSize
    ) {

        textPaint.setTextSize(textSize);

        return StaticLayout.Builder
            .obtain(
                text,
                0,
                text.length(),
                textPaint,
                Math.max(1, width)
            )
            .setAlignment(
                Layout.Alignment.ALIGN_CENTER
            )
            .setTextDirection(
                TextDirectionHeuristics.RTL
            )
            .setIncludePad(false)
            .setMaxLines(6)
            .setBreakStrategy(
                Layout.BREAK_STRATEGY_SIMPLE
            )
            .build();
    }

    @Override
    protected void onDraw(Canvas canvas) {

        super.onDraw(canvas);

        if (imageWidth <= 0 ||
            imageHeight <= 0 ||
            getWidth() <= 0 ||
            getHeight() <= 0 ||
            lines.isEmpty()) {
            return;
        }

        float scale = Math.min(
            (float) getWidth() / imageWidth,
            (float) getHeight() / imageHeight
        );

        float offsetX =
            (getWidth() - imageWidth * scale) / 2f;

        float offsetY =
            (getHeight() - imageHeight * scale) / 2f;

        canvas.save();

        canvas.translate(offsetX, offsetY);
        canvas.scale(scale, scale);

        for (int i = 0; i < lines.size(); i++) {

            OverlayLine line = lines.get(i);

            if (line == null ||
                line.bounds == null ||
                line.text.trim().isEmpty() ||
                line.bounds.isEmpty()) {
                continue;
            }

            RectF box = new RectF(line.bounds);

            if (!box.intersect(
                0,
                0,
                imageWidth,
                imageHeight
            )) {
                continue;
            }

            float padding = Math.max(
                3f,
                box.height() * 0.10f
            );

            RectF background = new RectF(box);

            background.inset(
                -padding,
                -padding * 0.65f
            );

            int sampledColor =
                i < backgroundColors.size()
                ? backgroundColors.get(i)
                : DEFAULT_BACKGROUND;

            textPaint.setColor(
                getTextColor(sampledColor)
            );

            if (!backgroundErased) {

                backgroundPaint.setColor(sampledColor);

                float radius = Math.max(
                    3f,
                    box.height() * 0.12f
                );

                canvas.drawRoundRect(
                    background,
                    radius,
                    radius,
                    backgroundPaint
                );
            }

            float availableWidth = Math.max(
                1f,
                box.width() - padding * 2f
            );

            float availableHeight = Math.max(
                1f,
                box.height() - padding
            );

            float textSize = Math.max(
                MIN_TEXT_SIZE,
                Math.min(
                    box.height() * 0.72f,
                    MAX_TEXT_SIZE
                )
            );

            StaticLayout layout = createLayout(
                line.text,
                (int) availableWidth,
                textSize
            );

            while (
                layout.getHeight() > availableHeight &&
                textSize > MIN_TEXT_SIZE
            ) {

                textSize = Math.max(
                    MIN_TEXT_SIZE,
                    textSize - 1f
                );

                layout = createLayout(
                    line.text,
                    (int) availableWidth,
                    textSize
                );
            }

            float x = box.left + padding;

            float y = box.centerY() -
                layout.getHeight() / 2f;

            canvas.save();

            canvas.clipRect(background);

            canvas.translate(x, y);

            layout.draw(canvas);

            canvas.restore();
        }

        canvas.restore();
    }
}
