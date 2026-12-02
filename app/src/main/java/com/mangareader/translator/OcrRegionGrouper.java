package com.mangareader.translator;

import android.graphics.Rect;

import com.google.mlkit.vision.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * يجمع أسطر OCR المتقاربة في مناطق نصية مستقلة.
 * لا يفترض أن المنطقة المكتشفة هي حدود فقاعة الكلام الحقيقية.
 */
public final class OcrRegionGrouper {

    private static final float MAX_VERTICAL_GAP_RATIO = 0.90f;
    private static final float MIN_HORIZONTAL_OVERLAP_RATIO = 0.20f;
    private static final float MIN_HEIGHT_RATIO = 0.40f;
    private static final float MAX_CENTER_DELTA_RATIO = 0.75f;

    private OcrRegionGrouper() {
    }

    public static final class Region {
        public final String text;
        public final Rect bounds;

        Region(String text, Rect bounds) {
            this.text = text == null ? "" : text;
            this.bounds = bounds == null ? new Rect() : new Rect(bounds);
        }
    }

    private static final class LineData {
        final String text;
        final Rect bounds;

        LineData(String text, Rect bounds) {
            this.text = text;
            this.bounds = new Rect(bounds);
        }
    }

    public static ArrayList<Region> group(
        List<Text.Line> sourceLines,
        int imageWidth,
        int imageHeight
    ) {
        ArrayList<Region> result = new ArrayList<>();

        if (sourceLines == null ||
            sourceLines.isEmpty() ||
            imageWidth <= 0 ||
            imageHeight <= 0) {
            return result;
        }

        ArrayList<LineData> lines = new ArrayList<>();

        for (Text.Line line : sourceLines) {
            if (line == null) {
                continue;
            }

            String text = clean(line.getText());
            Rect box = line.getBoundingBox();

            if (text.isEmpty() ||
                box == null ||
                box.isEmpty() ||
                !containsEnglish(text)) {
                continue;
            }

            Rect safe = new Rect(box);

            if (!safe.intersect(0, 0, imageWidth, imageHeight)) {
                continue;
            }

            lines.add(new LineData(text, safe));
        }

        if (lines.isEmpty()) {
            return result;
        }

        Collections.sort(lines, new Comparator<LineData>() {
            @Override
            public int compare(LineData a, LineData b) {
                int vertical = Integer.compare(
                    a.bounds.top,
                    b.bounds.top
                );

                if (vertical != 0) {
                    return vertical;
                }

                return Integer.compare(
                    a.bounds.left,
                    b.bounds.left
                );
            }
        });

        int count = lines.size();
        int[] parent = new int[count];

        for (int i = 0; i < count; i++) {
            parent[i] = i;
        }

        for (int i = 0; i < count; i++) {
            for (int j = i + 1; j < count; j++) {
                if (shouldMerge(lines.get(i), lines.get(j))) {
                    join(parent, i, j, lines);
                }
            }
        }

        ArrayList<ArrayList<LineData>> groups =
            new ArrayList<>();

        int[] roots = new int[count];

        for (int i = 0; i < count; i++) {
            int root = find(parent, i);
            roots[i] = root;

            ArrayList<LineData> target = null;

            for (int g = 0; g < groups.size(); g++) {
                if (find(parent, indexOfRoot(
                    groups.get(g), lines, parent
                )) == root) {
                    target = groups.get(g);
                    break;
                }
            }

            if (target == null) {
                target = new ArrayList<>();
                groups.add(target);
            }

            target.add(lines.get(i));
        }

        for (ArrayList<LineData> group : groups) {
            if (group.isEmpty()) {
                continue;
            }

            StringBuilder mergedText = new StringBuilder();
            Rect mergedBounds = new Rect(group.get(0).bounds);

            for (LineData line : group) {
                if (mergedText.length() > 0) {
                    mergedText.append('\n');
                }

                mergedText.append(line.text);
                mergedBounds.union(line.bounds);
            }

            String finalText = clean(mergedText.toString());

            if (!finalText.isEmpty()) {
                result.add(new Region(finalText, mergedBounds));
            }
        }

        Collections.sort(result, new Comparator<Region>() {
            @Override
            public int compare(Region a, Region b) {
                int vertical = Integer.compare(
                    a.bounds.top,
                    b.bounds.top
                );

                if (vertical != 0) {
                    return vertical;
                }

                return Integer.compare(
                    a.bounds.left,
                    b.bounds.left
                );
            }
        });

        return result;
    }

    private static boolean shouldMerge(
        LineData first,
        LineData second
    ) {
        Rect upper = first.bounds.centerY() <= second.bounds.centerY()
            ? first.bounds : second.bounds;

        Rect lower = upper == first.bounds
            ? second.bounds : first.bounds;

        int upperHeight = upper.height();
        int lowerHeight = lower.height();

        if (upperHeight <= 0 || lowerHeight <= 0) {
            return false;
        }

        int verticalGap = lower.top - upper.bottom;
        int referenceHeight = Math.max(upperHeight, lowerHeight);

        if (verticalGap > referenceHeight * MAX_VERTICAL_GAP_RATIO) {
            return false;
        }

        int overlap = Math.max(
            0,
            Math.min(upper.right, lower.right) -
            Math.max(upper.left, lower.left)
        );

        int narrowerWidth = Math.min(
            upper.width(),
            lower.width()
        );

        if (narrowerWidth <= 0 ||
            (float) overlap / narrowerWidth <
                MIN_HORIZONTAL_OVERLAP_RATIO) {
            return false;
        }

        float heightRatio =
            (float) Math.min(upperHeight, lowerHeight) /
            Math.max(upperHeight, lowerHeight);

        if (heightRatio < MIN_HEIGHT_RATIO) {
            return false;
        }

        float centerDelta = Math.abs(
            upper.centerX() - lower.centerX()
        );

        float widest = Math.max(upper.width(), lower.width());

        return widest > 0 &&
            centerDelta / widest <= MAX_CENTER_DELTA_RATIO;
    }

    private static void join(
        int[] parent,
        int first,
        int second,
        ArrayList<LineData> lines
    ) {
        int rootA = find(parent, first);
        int rootB = find(parent, second);

        if (rootA == rootB) {
            return;
        }

        float minCenter = Float.MAX_VALUE;
        float maxCenter = -Float.MAX_VALUE;
        int maxWidth = 0;

        for (int i = 0; i < lines.size(); i++) {
            int root = find(parent, i);

            if (root == rootA || root == rootB) {
                Rect box = lines.get(i).bounds;

                minCenter = Math.min(minCenter, box.centerX());
                maxCenter = Math.max(maxCenter, box.centerX());
                maxWidth = Math.max(maxWidth, box.width());
            }
        }

        // يمنع سطرًا وسيطًا من وصل عمودين نصيين متباعدين.
        if (maxWidth <= 0 ||
            maxCenter - minCenter >
                maxWidth * MAX_CENTER_DELTA_RATIO) {
            return;
        }

        parent[Math.max(rootA, rootB)] =
            Math.min(rootA, rootB);
    }

    private static int find(int[] parent, int index) {
        int root = index;

        while (parent[root] != root) {
            parent[root] = parent[parent[root]];
            root = parent[root];
        }

        return root;
    }

    private static String clean(String text) {
        if (text == null) {
            return "";
        }

        return text.replace("\r", "\n")
            .replace('\u00A0', ' ')
            .trim();
    }

    private static boolean containsEnglish(String text) {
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

    /*
     * تُستخدم لتحديد المجموعة التي ينتمي إليها أول عنصر فيها.
     */
    private static int indexOfRoot(
        ArrayList<LineData> group,
        ArrayList<LineData> all,
        int[] parent
    ) {
        if (group == null || group.isEmpty()) {
            return 0;
        }

        LineData first = group.get(0);

        for (int i = 0; i < all.size(); i++) {
            if (all.get(i) == first) {
                return i;
            }
        }

        return 0;
    }
              }
