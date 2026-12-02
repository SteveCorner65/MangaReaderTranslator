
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
import java.util.Collections;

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

    private final Paint backgroundPaint =
        new Paint(Paint.ANTI_ALIAS_FLAG);

    private final TextPaint textPaint =
        new TextPaint(Paint.ANTI_ALIAS_FLAG);

    private Bitmap sourceBitmap;

    private int imageWidth;
    private int imageHeight;

    private boolean backgroundErased = false;

    public TranslationOverlayView(Context context) {
        super(context);

        setWillNotDraw(false);

        backgroundPaint.setColor(
            Color.rgb(250, 248, 242)
        );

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
        sourceBitmap = bitmap;
        invalidate();
    }

    public void setBackgroundErased(boolean erased) {
        backgroundErased = erased;
        invalidate();
    }

    public void setLines(ArrayList<OverlayLine> newLines) {
        lines.clear();

        if (newLines != null) {
            lines.addAll(newLines);
        }

        invalidate();
    }

    public void clear() {
        lines.clear();
        invalidate();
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

    private int medianColor(int[] values) {
        java.util.Arrays.sort(values);
        return values[values.length / 2];
    }

    private int estimateBackgroundColor(Rect bounds) {

        if (sourceBitmap == null ||
            sourceBitmap.isRecycled()) {
            return Color.rgb(250, 248, 242);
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

        ArrayList<Integer> red = new ArrayList<>();
        ArrayList<Integer> green = new ArrayList<>();
        ArrayList<Integer> blue = new ArrayList<>();

        for (int[] point : positions) {

            int x = point[0];
            int y = point[1];

            if (x < 0 || y < 0 ||
                x >= sourceBitmap.getWidth() ||
                y >= sourceBitmap.getHeight()) {
                continue;
            }

            int color = sourceBitmap.getPixel(x, y);

            red.add(Color.red(color));
            green.add(Color.green(color));
            blue.add(Color.blue(color));
        }

        if (red.isEmpty()) {
            return Color.rgb(250, 248, 242);
        }

        int[] r = new int[red.size()];
        int[] g = new int[green.size()];
        int[] b = new int[blue.size()];

        for (int i = 0; i < red.size(); i++) {
            r[i] = red.get(i);
            g[i] = green.get(i);
            b[i] = blue.get(i);
        }

        return Color.rgb(
            medianColor(r),
            medianColor(g),
            medianColor(b)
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

        for (OverlayLine line : lines) {

            if (line == null ||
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
                estimateBackgroundColor(line.bounds);

            textPaint.setColor(
                getTextColor(sampledColor)
            );

            if (!backgroundErased) {

                backgroundPaint.setColor(
                    sampledColor
                );

                canvas.drawRoundRect(
                    background,
                    Math.max(3f, box.height() * 0.12f),
                    Math.max(3f, box.height() * 0.12f),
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
                8f,
                Math.min(box.height() * 0.72f, 42f)
            );

            StaticLayout layout = createLayout(
                line.text,
                (int) availableWidth,
                textSize
            );

            while (
                layout.getHeight() > availableHeight &&
                textSize > 8f
            ) {
                textSize -= 1f;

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
