
package com.mangareader.translator;

import android.graphics.Bitmap;
import android.graphics.Rect;

import org.opencv.android.OpenCVLoader;
import org.opencv.android.Utils;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.core.Scalar;
import org.opencv.core.Core;
import org.opencv.imgproc.Imgproc;
import org.opencv.photo.Photo;

import java.util.List;

public final class ImageTextRemover {

    private static volatile boolean initialized = false;

    // الحد الأقصى لحجم الصورة أثناء المعالجة.
    private static final long MAX_PROCESS_PIXELS = 3000000L;

    private ImageTextRemover() {
    }

    public static synchronized boolean initialize() {

        if (initialized) {
            return true;
        }

        try {
            initialized = OpenCVLoader.initLocal();

        } catch (LinkageError | RuntimeException error) {
            initialized = false;
        }

        return initialized;
    }

    public static boolean isReady() {
        return initialized;
    }

    public static Bitmap removeText(
        Bitmap source,
        List<Rect> textRegions
    ) {

        if (source == null ||
            source.isRecycled() ||
            textRegions == null ||
            textRegions.isEmpty() ||
            !initialize()) {
            return null;
        }

        final int originalWidth = source.getWidth();
        final int originalHeight = source.getHeight();

        if (originalWidth <= 0 || originalHeight <= 0) {
            return null;
        }

        long originalPixels =
            (long) originalWidth * originalHeight;

        float scale = 1.0f;

        if (originalPixels > MAX_PROCESS_PIXELS) {

            scale = (float) Math.sqrt(
                (double) MAX_PROCESS_PIXELS /
                (double) originalPixels
            );
        }

        int processWidth = Math.max(
            1,
            Math.round(originalWidth * scale)
        );

        int processHeight = Math.max(
            1,
            Math.round(originalHeight * scale)
        );

        Bitmap workingBitmap = null;
        Bitmap processedBitmap = null;
        Bitmap finalBitmap = null;

        Mat rgba = new Mat();
        Mat rgb = new Mat();
        Mat mask = new Mat();
        Mat restored = new Mat();
        Mat restoredRgba = new Mat();

        try {

            if (processWidth != originalWidth ||
                processHeight != originalHeight) {

                workingBitmap = Bitmap.createScaledBitmap(
                    source,
                    processWidth,
                    processHeight,
                    true
                );

            } else {

                workingBitmap = source;
            }

            Utils.bitmapToMat(
                workingBitmap,
                rgba
            );

            if (rgba.empty()) {
                return null;
            }

            Imgproc.cvtColor(
                rgba,
                rgb,
                Imgproc.COLOR_RGBA2RGB
            );

            mask.create(
                processHeight,
                processWidth,
                CvType.CV_8UC1
            );

            mask.setTo(Scalar.all(0));

            float scaleX =
                (float) processWidth / originalWidth;

            float scaleY =
                (float) processHeight / originalHeight;

            for (Rect region : textRegions) {

                if (region == null || region.isEmpty()) {
                    continue;
                }

                int paddingX = Math.max(
                    3,
                    (int) (region.width() * 0.06f)
                );

                int paddingY = Math.max(
                    3,
                    (int) (region.height() * 0.12f)
                );

                int left = Math.max(
                    0,
                    (int) Math.floor(
                        (region.left - paddingX) * scaleX
                    )
                );

                int top = Math.max(
                    0,
                    (int) Math.floor(
                        (region.top - paddingY) * scaleY
                    )
                );

                int right = Math.min(
                    processWidth - 1,
                    (int) Math.ceil(
                        (region.right + paddingX) * scaleX
                    )
                );

                int bottom = Math.min(
                    processHeight - 1,
                    (int) Math.ceil(
                        (region.bottom + paddingY) * scaleY
                    )
                );

                if (right <= left || bottom <= top) {
                    continue;
                }

                Imgproc.rectangle(
                    mask,
                    new Point(left, top),
                    new Point(right, bottom),
                    new Scalar(255),
                    -1
                );
            }

            if (Core.countNonZero(mask) == 0) {
                return null;
            }

            Photo.inpaint(
                rgb,
                mask,
                restored,
                3.0,
                Photo.INPAINT_TELEA
            );

            if (restored.empty()) {
                return null;
            }

            Imgproc.cvtColor(
                restored,
                restoredRgba,
                Imgproc.COLOR_RGB2RGBA
            );

            processedBitmap = Bitmap.createBitmap(
                processWidth,
                processHeight,
                Bitmap.Config.ARGB_8888
            );

            Utils.matToBitmap(
                restoredRgba,
                processedBitmap
            );

            if (processWidth == originalWidth &&
                processHeight == originalHeight) {

                finalBitmap = processedBitmap;
                processedBitmap = null;

            } else {

                finalBitmap = Bitmap.createScaledBitmap(
                    processedBitmap,
                    originalWidth,
                    originalHeight,
                    true
                );
            }

            return finalBitmap;

        } catch (Exception | LinkageError error) {

            if (finalBitmap != null &&
                !finalBitmap.isRecycled()) {
                finalBitmap.recycle();
            }

            return null;

        } finally {

            rgba.release();
            rgb.release();
            mask.release();
            restored.release();
            restoredRgba.release();

            if (workingBitmap != null &&
                workingBitmap != source &&
                !workingBitmap.isRecycled()) {
                workingBitmap.recycle();
            }

            if (processedBitmap != null &&
                processedBitmap != source &&
                !processedBitmap.isRecycled()) {
                processedBitmap.recycle();
            }
        }
    }
}
