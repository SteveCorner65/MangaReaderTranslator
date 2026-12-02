package com.mangareader.translator;

import android.graphics.Bitmap;
import android.graphics.Rect;

import org.opencv.android.OpenCVLoader;
import org.opencv.android.Utils;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.core.Scalar;
import org.opencv.imgproc.Imgproc;
import org.opencv.photo.Photo;

import java.util.List;

public final class ImageTextRemover {

    private static volatile boolean initialized = false;

    private static final long MAX_PROCESS_PIXELS =
        3000000L;

    private static final double INPAINT_RADIUS =
        3.0;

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

        if (originalWidth <= 0 ||
            originalHeight <= 0) {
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

        final int processWidth = Math.max(
            1,
            Math.round(originalWidth * scale)
        );

        final int processHeight = Math.max(
            1,
            Math.round(originalHeight * scale)
        );

        final float scaleX =
            (float) processWidth / originalWidth;

        final float scaleY =
            (float) processHeight / originalHeight;

        Bitmap workingBitmap = null;
        Bitmap processedBitmap = null;
        Bitmap finalBitmap = null;

        Mat rgba = new Mat();
        Mat rgb = new Mat();
        Mat alpha = new Mat();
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

            if (workingBitmap == null ||
                workingBitmap.isRecycled()) {
                return null;
            }

            Utils.bitmapToMat(
                workingBitmap,
                rgba
            );

            if (rgba.empty()) {
                return null;
            }

            if (rgba.channels() == 4) {

                Imgproc.cvtColor(
                    rgba,
                    rgb,
                    Imgproc.COLOR_RGBA2RGB
                );

                Core.extractChannel(
                    rgba,
                    alpha,
                    3
                );

            } else if (rgba.channels() == 3) {

                rgba.copyTo(rgb);

            } else {

                return null;
            }

            mask.create(
                processHeight,
                processWidth,
                CvType.CV_8UC1
            );

            mask.setTo(Scalar.all(0));

            boolean hasValidRegion = false;

            for (Rect sourceRegion : textRegions) {

                if (sourceRegion == null ||
                    sourceRegion.isEmpty()) {
                    continue;
                }

                /*
                 * نقص المنطقة أولاً إلى حدود الصورة الأصلية.
                 * هذا يمنع المناطق الخارجة تماماً من التحول
                 * إلى مستطيل صغير على حافة الصورة.
                 */
                Rect region = new Rect(sourceRegion);

                if (!region.intersect(
                    0,
                    0,
                    originalWidth,
                    originalHeight
                )) {
                    continue;
                }

                int paddingX = Math.max(
                    2,
                    (int) (region.width() * 0.05f)
                );

                int paddingY = Math.max(
                    2,
                    (int) (region.height() * 0.10f)
                );

                int originalLeft = Math.max(
                    0,
                    region.left - paddingX
                );

                int originalTop = Math.max(
                    0,
                    region.top - paddingY
                );

                int originalRight = Math.min(
                    originalWidth,
                    region.right + paddingX
                );

                int originalBottom = Math.min(
                    originalHeight,
                    region.bottom + paddingY
                );

                int left = clamp(
                    (int) Math.floor(
                        originalLeft * (double) scaleX
                    ),
                    0,
                    processWidth - 1
                );

                int top = clamp(
                    (int) Math.floor(
                        originalTop * (double) scaleY
                    ),
                    0,
                    processHeight - 1
                );

                int rightExclusive = clamp(
                    (int) Math.ceil(
                        originalRight * (double) scaleX
                    ),
                    0,
                    processWidth
                );

                int bottomExclusive = clamp(
                    (int) Math.ceil(
                        originalBottom * (double) scaleY
                    ),
                    0,
                    processHeight
                );

                if (rightExclusive <= left ||
                    bottomExclusive <= top) {
                    continue;
                }

                /*
                 * OpenCV يرسم نقطة النهاية ضمن المستطيل،
                 * لذلك نستخدم rightExclusive - 1 و
                 * bottomExclusive - 1.
                 */
                Imgproc.rectangle(
                    mask,
                    new Point(
                        left,
                        top
                    ),
                    new Point(
                        rightExclusive - 1,
                        bottomExclusive - 1
                    ),
                    new Scalar(255),
                    -1
                );

                hasValidRegion = true;
            }

            if (!hasValidRegion ||
                Core.countNonZero(mask) == 0) {
                return null;
            }

            Photo.inpaint(
                rgb,
                mask,
                restored,
                INPAINT_RADIUS,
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

            if (!alpha.empty()) {

                Core.insertChannel(
                    alpha,
                    restoredRgba,
                    3
                );
            }

            processedBitmap = Bitmap.createBitmap(
                processWidth,
                processHeight,
                Bitmap.Config.ARGB_8888
            );

            Utils.matToBitmap(
                restoredRgba,
                processedBitmap
            );

            if (processedBitmap.isRecycled()) {
                return null;
            }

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
            alpha.release();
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

    private static int clamp(
        int value,
        int min,
        int max
    ) {

        return Math.max(
            min,
            Math.min(max, value)
        );
    }
}
