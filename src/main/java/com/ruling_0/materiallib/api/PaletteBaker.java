package com.ruling_0.materiallib.api;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeMap;

/// Recolors shape art through a palette and flattens layers. The README describes the palette format.
final class PaletteBaker {

    private PaletteBaker() {}

    /// A palette png read into the color for each key. Built through [PaletteBaker#palette].
    static final class Palette {

        private final int[] keys;
        private final int[] colors;
        private final int fallback;

        private Palette(int[] keys, int[] colors, int fallback) {
            this.keys = keys;
            this.colors = colors;
            this.fallback = fallback;
        }

        /// The `0xRRGGBB` color for art pixels of color `rgb`, given as `0xRRGGBB`.
        int color(int rgb) {
            int row = Arrays.binarySearch(keys, rgb);
            return row >= 0 ? colors[row] : fallback;
        }

        /// Whether some row's key pixel has color `rgb`, given as `0xRRGGBB`.
        boolean indexes(int rgb) {
            return Arrays.binarySearch(keys, rgb) >= 0;
        }
    }

    /// The palette in a png's first two columns, or null when the png is narrower than two columns or holds no entries.
    static Palette palette(int[] argb, int width, int height) {
        if (width < 2) return null;
        int entries = height;
        while (entries > 0 && (argb[(entries - 1) * width + 1] >>> 24) == 0) {
            entries--;
        }
        if (entries == 0) return null;
        TreeMap<Integer, Integer> rows = new TreeMap<>();
        for (int row = 0; row < entries; row++) {
            int key = argb[row * width];
            if ((key >>> 24) == 0) continue;
            rows.putIfAbsent(key & 0xFFFFFF, argb[row * width + 1] & 0xFFFFFF);
        }
        int[] keys = rows.keySet().stream().mapToInt(Integer::intValue).toArray();
        int[] colors = rows.values().stream().mapToInt(Integer::intValue).toArray();
        return new Palette(keys, colors, argb[(entries - 1) * width + 1] & 0xFFFFFF);
    }

    /// Recolors `art` through `palette`. Each pixel keeps the art's alpha, and a fully transparent pixel stays fully
    /// transparent.
    static int[] bake(int[] art, Palette palette) {
        int[] baked = new int[art.length];
        for (int i = 0; i < baked.length; i++) {
            int alpha = art[i] >>> 24;
            if (alpha == 0) continue;
            baked[i] = (alpha << 24) | palette.color(art[i] & 0xFFFFFF);
        }
        return baked;
    }

    /// The number of distinct colors among the visible pixels of `art` that no row of `palette` indexes.
    static int unmatched(int[] art, Palette palette) {
        Set<Integer> seen = new HashSet<>();
        int unmatched = 0;
        for (int pixel : art) {
            if ((pixel >>> 24) == 0 || !seen.add(pixel & 0xFFFFFF)) continue;
            if (!palette.indexes(pixel & 0xFFFFFF)) unmatched++;
        }
        return unmatched;
    }

    /// Draws `src` over `dst` in place, leaving `dst` holding the flattened result. Both arrays cover the same
    /// pixels in the same order.
    static void compositeOver(int[] dst, int[] src) {
        /*
         * Straight-alpha source-over. The destination survives in proportion to what the source lets through,
         * carried = da * (255 - sa) / 255, and each channel is the alpha-weighted sum of source and destination
         * divided by the resulting alpha. Both divisions round half up by adding half the divisor first, so
         * successive layers do not drift darker. A fully opaque or fully clear source reaches the same result
         * through the general formula; the shortcuts only skip the arithmetic.
         */
        for (int i = 0; i < dst.length; i++) {
            int srcAlpha = src[i] >>> 24;
            if (srcAlpha == 0) continue;
            int dstAlpha = dst[i] >>> 24;
            if (srcAlpha == 255 || dstAlpha == 0) {
                dst[i] = src[i];
                continue;
            }
            int carried = (dstAlpha * (255 - srcAlpha) + 127) / 255;
            int alpha = srcAlpha + carried;
            int half = alpha / 2;
            int red = (((src[i] >> 16) & 0xFF) * srcAlpha + ((dst[i] >> 16) & 0xFF) * carried + half) / alpha;
            int green = (((src[i] >> 8) & 0xFF) * srcAlpha + ((dst[i] >> 8) & 0xFF) * carried + half) / alpha;
            int blue = ((src[i] & 0xFF) * srcAlpha + (dst[i] & 0xFF) * carried + half) / alpha;
            dst[i] = (alpha << 24) | (red << 16) | (green << 8) | blue;
        }
    }
}
