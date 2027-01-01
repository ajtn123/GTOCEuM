// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.building;

import java.util.function.Consumer;

/** A relief pass on one frame. The same 16-unit marks follow every frame, with the source alpha intact. */
final class Masonry {
    enum Finish { POLISHED, CRACKED, MOSSY, CHISELED }

    private final int width;
    private final int height;
    private final int seed;
    private final int[] light;
    private final int[] marks = new int[16 * 16];

    // Compile once per layer, then reuse the brush on every animation frame.
    static Consumer<int[]> brush(int width, int height, String name, Finish finish, int[] paint) {
        if (paint != null) return pixels -> paint(width, height, pixels, paint);
        var art = new Masonry(width, height, name, finish);
        return pixels -> art.apply(finish, pixels);
    }

    private Masonry(int width, int height, String name, Finish finish) {
        this.width = width;
        this.height = height;
        seed = name.hashCode();
        light = new int[width * height];
        switch (finish) {
            case CRACKED -> split();
            case MOSSY -> grow();
            case CHISELED -> carve(name.equals("chiseled_bricks") ? "0f8nhnnv10" : "019d371910");
            case POLISHED -> {}
        }
    }

    // Coverage changes the pigment, never the parent's opacity (especially ice).
    private static void paint(int width, int height, int[] pixels, int[] mask) {
        for (int y = 0; y < height; y++) {
            int row = (y * 16 / height) * 16;
            for (int x = 0; x < width; x++) {
                int color = mask[row + x * 16 / width], weight = color >>> 24;
                if (weight == 0) continue;
                int i = y * width + x;
                pixels[i] = (pixels[i] & 0xff000000) | blend(pixels[i], color, weight, 255);
            }
        }
    }

    private void apply(Finish finish, int[] pixels) {
        long sum = 0;
        for (int i = 0; i < pixels.length; i++) {
            int c = pixels[i];
            light[i] = (3 * (c >> 16 & 255) + 4 * (c >> 8 & 255) + (c & 255)) / 8;
            sum += light[i];
        }
        int mean = (int) (sum / pixels.length);
        int dx = Math.max(1, width / 16), dy = Math.max(1, height / 16);
        for (int y = 0; y < height; y++) {
            int v = y * 16 / height;
            for (int x = 0; x < width; x++) {
                int u = x * 16 / width, i = y * width + x;
                int mark = marks[v * 16 + u];
                if (finish != Finish.POLISHED && mark == 0) continue;
                int c = pixels[i], value = light[i];
                int left = at(x - dx, y), right = at(x + dx, y);
                int up = at(x, y - dy), down = at(x, y + dy);
                int inset = Math.max(Math.min(up, down), Math.min(left, right)) - value;
                int rgb = switch (finish) {
                    case POLISHED -> {
                        // Highlight the lip along an existing joint. Soften the grain away from it.
                        int nw = at(x - dx, y - dy), ne = at(x + dx, y - dy);
                        int sw = at(x - dx, y + dy), se = at(x + dx, y + dy);
                        int bevel = Math.max(sw + 2 * left + nw, nw + 2 * up + ne);
                        int shadow = Math.min(ne + 2 * right + se, sw + 2 * down + se);
                        // A long groove catches light. An isolated dark fleck should not grow a bevel.
                        int top = Math.min(nw + 2 * up + ne, nw + 2 * left + sw) / 4;
                        int lift = Math.clamp((bevel / 4 - top) * 2 - 12, 0, 21);
                        int edge = Math.clamp((shadow / 4 - top), -14, 16);
                        int plane = (left + right + up + down - 4 * value) / 6;
                        yield shade(c, inset > 11 ? -4 : 5 + plane + edge + lift / 2);
                    }
                    case CHISELED -> shade(c, mark + (mean - value) / 2);
                    case CRACKED -> {
                        int cut = mark + noise(u, v, 6);
                        // Break into the joint instead of painting a bright line across it.
                        if (inset > 10 || inset < -18 && value > mean + 16) cut = Math.min(0, cut / 3);
                        yield shade(c, cut);
                    }
                    case MOSSY -> {
                        int strength = Math.clamp(mark + Math.clamp(inset / 6, -1, 3), 0, 10);
                        int tone = Math.clamp((value - mean) / 2 + (mean - 115) / 6, -29, 20);
                        int leaf = shade(0xff6e814c, tone + noise(u, v, 19) - (inset > 8 ? 8 : 0));
                        yield blend(c, leaf, strength, 10);
                    }
                };
                pixels[i] = (c & 0xff000000) | (rgb & 0xffffff);
            }
        }
    }

    private int at(int x, int y) {
        return light[Math.floorMod(y, height) * width + Math.floorMod(x, width)];
    }

    // Short stepped faults and a flake along the lower edge. Mirror the cuts and stagger their origins.
    private static final String[] FAULT = {
            "   #", "   #", "  ##", " #  #", " #   ##", "      #", "     #", "",
            "           #", "          #", "         ##", "         #", "  #     #", " #", " ##", ""
    };

    private void split() {
        int start = 5 + noise(82, 2, 2);
        int sign = (seed & 1) == 0 ? 1 : -1;
        for (int y = 0; y < 16; y++) {
            String row = FAULT[y];
            for (int x = 0; x < row.length(); x++) {
                if (row.charAt(x) == '#') {
                    int u = (start + x * sign) & 15;
                    marks[y * 16 + u] = -46;
                    int lip = y * 16 + ((u + 1) & 15);
                    if (marks[lip] == 0) marks[lip] = 14;
                }
            }
        }
    }

    // Mirrored half-rows of the kiln and reed reliefs. Keep the outer mortar and a little grain inside.
    private void carve(String motif) {
        for (int v = 1; v < 15; v++) {
            for (int u = 1; u < 15; u++) {
                int i = v * 16 + u;
                int x = Math.min(u, 15 - u);
                if (x == 1 || v == 1 || v == 14) marks[i] = u == 14 || v == 14 ? 19 : -30;
                else if (x >= 3 && v >= 3 && v <= 12 &&
                        (Character.digit(motif.charAt(v - 3), 32) & 1 << (7 - x)) != 0) {
                    marks[i] = marks[i - 16] < 0 ? -32 : -52;
                } else marks[i] = marks[i - 16] < 0 || marks[i - 1] < 0 ? 29 : 3;
            }
        }
    }

    // Start at a damp joint. Run along the bed, then trail down a few courses in broken strands.
    private void grow() {
        int origin = seed & 15, row = (seed & 16) == 0 ? 7 : 15;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int u = (x - origin) & 15, v = (y - row) & 15;
                int dx = Math.abs(u - 7), dy = Math.min(v, 16 - v);
                int bed = 12 - 2 * dx - 3 * dy;
                int trail = 15 - v - 4 * Math.abs(u - 4 - noise(17, v / 2, 1));
                int patch = 12 - 3 * Math.abs(u - 11 - noise(18, v / 3, 1)) - 2 * Math.abs(v - 8 + noise(12, u / 2, 2));
                int fringe = noise(x, y + 41, 5) + noise(x / 2, y / 2 + 23, 3);
                marks[y * 16 + x] = Math.max(0, Math.max(bed, Math.max(trail, patch)) + fringe - 2);
            }
        }
    }

    private int noise(int x, int y, int strength) {
        int n = seed ^ x * 0x632be5ab ^ y * 0x85157af5;
        n = (n ^ (n >>> 16)) * 0x7feb352d;
        n = (n ^ (n >>> 15)) * 0x846ca68b;
        return Math.floorMod(n ^ n >>> 16, 2 * strength + 1) - strength;
    }

    private static int shade(int c, int delta) {
        if (delta < 0) delta = delta * Math.min(100, 18 + Math.max(c >> 16 & 255, Math.max(c >> 8 & 255, c & 255))) / 100;
        return Math.clamp((c >> 16 & 255) + delta, 0, 255) << 16 |
                Math.clamp((c >> 8 & 255) + delta, 0, 255) << 8 | Math.clamp((c & 255) + delta, 0, 255);
    }

    private static int blend(int c, int paint, int weight, int scale) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (c >> shift) & 255, b = (paint >> shift) & 255;
            result |= (a * (scale - weight) + b * weight + scale / 2) / scale << shift;
        }
        return result;
    }
}
