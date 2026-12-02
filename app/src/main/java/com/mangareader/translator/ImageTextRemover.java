
package com.mangareader.translator;

import android.graphics.Bitmap;
import android.graphics.Rect;

import org.opencv.android.OpenCVLoader;
import org.opencv.android.Utils;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.core.Scalar;
import org.opencv.imgproc.Imgproc;
import org.opencv.photo.Photo;

import java.util.List;

public final class ImageTextRemover {

    private static volatile boolean initialized = false;

    private ImageTextRemover() {
        // Utility class.
    }

    public static synchronized boolean initialize() {
        if (initialized) {
            return true;
        }

        try {
            initialized = OpenCVLoader.initLocal();
        } catch (Throwable error) {
            initialized = false;
        }

        return initialized;
    }

    public static boolean isReady() {
        return initialized;
    }

    /**
     * Attempts to remove OCR regions from a bitmap.
     *
     * The original bitmap is never modified.
     * Returns null if processing fails.
     */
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

        Mat rgba = new Mat();
        Mat rgb = new Mat();
        Mat mask = new Mat();
        Mat restored = new Mat();
        Mat restoredRgba = new Mat();

        Bitmap output = null;

        try {
            Utils.bitmapToMat(source, rgba);

            if (rgba.empty()) {
                return null;
            }

            Imgproc.cvtColor(
                rgba,
                rgb,
                Imgproc.COLOR_RGBA2RGB
            );

            mask = Mat.zeros(
                rgb.rows(),
                rgb.cols(),
                CvType.CV_8UC1
            );

            int imageWidth = source.getWidth();
            int imageHeight = source.getHeight();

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
                    region.left - paddingX
                );

                int top = Math.max(
                    0,
                    region.top - paddingY
                );

                int right = Math.min(
                    imageWidth - 1,
                    region.right + paddingX
                );

                int bottom = Math.min(
                    imageHeight - 1,
                    region.bottom + paddingY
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

            if (CoreCount(mask) == 0) {
                return null;
            }

            Photo.inpaint(
                rgb,
                mask,
                restored,
                3.0,
                Photo.INPAINT_TELEA
            );

            Imgproc.cvtColor(
                restored,
                restoredRgba,
                Imgproc.COLOR_RGB2RGBA
            );

            output = Bitmap.createBitmap(
                imageWidth,
                imageHeight,
                Bitmap.Config.ARGB_8888
            );

            Utils.matToBitmap(
                restoredRgba,
                output
            );

            return output;

        } catch (Throwable error) {
            if (output != null &&
                !output.isRecycled()) {
                output.recycle();
            }

            return null;

        } finally {
            rgba.release();
            rgb.release();
            mask.release();
            restored.release();
            restoredRgba.release();
        }
    }

    private static int CoreCount(Mat mask) {
        return (int) org.opencv.core.Core.countNonZero(mask);
    }
}
