package com.mangareader.translator;

import android.graphics.Rect;

import com.google.mlkit.vision.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class OcrRegionGrouper {

    private static final float MAX_VERTICAL_GAP_RATIO = 0.85f;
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

            this.bounds = bounds == null
                ? new Rect()
                : new Rect(bounds);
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

        ArrayList<Region> result =
            new ArrayList<>();

        if (sourceLines == null ||
            sourceLines.isEmpty() ||
            imageWidth <= 0 ||
            imageHeight <= 0) {
            return result;
        }

        ArrayList<LineData> lines =
            new ArrayList<>();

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

            Rect safeBounds = new Rect(box);

            if (!safeBounds.intersect(
                0,
                0,
                imageWidth,
                imageHeight
            )) {
                continue;
            }

            lines.add(
                new LineData(
                    text,
                    safeBounds
                )
            );
        }

        if (lines.isEmpty()) {
            return result;
        }

        Collections.sort(
            lines,
            new Comparator<LineData>() {

                @Override
                public int compare(
                    LineData first,
                    LineData second
                ) {

                    int vertical = Integer.compare(
                        first.bounds.top,
                        second.bounds.top
                    );

                    if (vertical != 0) {
                        return vertical;
                    }

                    return Integer.compare(
                        first.bounds.left,
                        second.bounds.left
                    );
                }
            }
        );

        int count = lines.size();

        int[] parent = new int[count];

        for (int i = 0; i < count; i++) {
            parent[i] = i;
        }

        /*
         * دمج الأسطر التي تبدو متصلة هندسياً.
         * ترتيب الأسطر مسبقاً يقلل المقارنات غير الضرورية.
         */
        for (int i = 0; i < count; i++) {

            LineData first = lines.get(i);

            for (int j = i + 1; j < count; j++) {

                LineData second = lines.get(j);

                int verticalDistance =
                    second.bounds.top - first.bounds.bottom;

                int maxHeight = Math.max(
                    first.bounds.height(),
                    second.bounds.height()
                );

                if (verticalDistance >
                    maxHeight * MAX_VERTICAL_GAP_RATIO) {
                    break;
                }

                if (shouldMerge(first, second)) {
                    join(parent, i, j);
                }
            }
        }

        /*
         * تجميع مباشر حسب الجذر النهائي.
         * هذا أبسط وأضمن من البحث داخل قائمة المجموعات
         * في كل مرة تتم إضافة سطر.
         */
        Map<Integer, ArrayList<LineData>> groups =
            new LinkedHashMap<>();

        for (int i = 0; i < count; i++) {

            int root = find(parent, i);

            ArrayList<LineData> group =
                groups.get(root);

            if (group == null) {

                group = new ArrayList<>();

                groups.put(
                    root,
                    group
                );
            }

            group.add(lines.get(i));
        }

        for (ArrayList<LineData> group : groups.values()) {

            if (group == null || group.isEmpty()) {
                continue;
            }

            StringBuilder mergedText =
                new StringBuilder();

            Rect mergedBounds =
                new Rect(group.get(0).bounds);

            for (LineData line : group) {

                if (mergedText.length() > 0) {
                    mergedText.append('\n');
                }

                mergedText.append(line.text);

                mergedBounds.union(line.bounds);
            }

            String finalText =
                clean(mergedText.toString());

            if (!finalText.isEmpty() &&
                !mergedBounds.isEmpty()) {

                result.add(
                    new Region(
                        finalText,
                        mergedBounds
                    )
                );
            }
        }

        Collections.sort(
            result,
            new Comparator<Region>() {

                @Override
                public int compare(
                    Region first,
                    Region second
                ) {

                    int vertical = Integer.compare(
                        first.bounds.top,
                        second.bounds.top
                    );

                    if (vertical != 0) {
                        return vertical;
                    }

                    return Integer.compare(
                        first.bounds.left,
                        second.bounds.left
                    );
                }
            }
        );

        return result;
    }

    private static boolean shouldMerge(
        LineData first,
        LineData second
    ) {

        Rect upper;
        Rect lower;

        if (first.bounds.centerY() <=
            second.bounds.centerY()) {

            upper = first.bounds;
            lower = second.bounds;

        } else {

            upper = second.bounds;
            lower = first.bounds;
        }

        int upperHeight = upper.height();
        int lowerHeight = lower.height();

        if (upperHeight <= 0 ||
            lowerHeight <= 0) {
            return false;
        }

        int verticalGap =
            lower.top - upper.bottom;

        int referenceHeight = Math.max(
            upperHeight,
            lowerHeight
        );

        if (verticalGap >
            referenceHeight * MAX_VERTICAL_GAP_RATIO) {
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

        if (narrowerWidth <= 0) {
            return false;
        }

        float overlapRatio =
            (float) overlap / narrowerWidth;

        if (overlapRatio <
            MIN_HORIZONTAL_OVERLAP_RATIO) {
            return false;
        }

        float heightRatio =
            (float) Math.min(
                upperHeight,
                lowerHeight
            ) /
            Math.max(
                upperHeight,
                lowerHeight
            );

        if (heightRatio < MIN_HEIGHT_RATIO) {
            return false;
        }

        float centerDelta = Math.abs(
            upper.centerX() - lower.centerX()
        );

        float widest = Math.max(
            upper.width(),
            lower.width()
        );

        return widest > 0 &&
            centerDelta / widest <=
                MAX_CENTER_DELTA_RATIO;
    }

    private static void join(
        int[] parent,
        int first,
        int second
    ) {

        int rootA = find(parent, first);
        int rootB = find(parent, second);

        if (rootA == rootB) {
            return;
        }

        int smaller = Math.min(rootA, rootB);
        int larger = Math.max(rootA, rootB);

        parent[larger] = smaller;
    }

    private static int find(
        int[] parent,
        int index
    ) {

        int root = index;

        while (parent[root] != root) {

            parent[root] =
                parent[parent[root]];

            root = parent[root];
        }

        return root;
    }

    private static String clean(String text) {

        if (text == null) {
            return "";
        }

        return text
            .replace("\r", "\n")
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
}
