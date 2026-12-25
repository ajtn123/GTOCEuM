// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;

import static dev.gtoceum.artwork.Artwork.blend;

/** Shared palette and integer primitives for the 32-pixel inventory sprites. Light comes from the upper left. */
abstract class Icon {
    static final int INK = 0x101423, DARK = 0x253044, SLATE = 0x475974, STEEL = 0x8199ae;
    static final int ICE = 0xc0d9e6, LIGHT = 0xf1fcff, GOLD = 0xffcb54, COPPER = 0xd87940;
    static final int RED = 0xfa5554, PINK = 0xf571b2, PURPLE = 0xae86f6, BLUE = 0x5184ee;
    static final int CYAN = 0x48dfea, GREEN = 0x6ada91, LIME = 0xc0e55a, TEAL = 0x28988e;
    private static final java.util.List<String> TIERS = java.util.List.of(
            "ulv", "lv", "mv", "hv", "ev", "iv", "luv", "zpm", "uv", "uhv", "uev", "uiv", "uxv", "opv", "max");
    private static final int[] VOLTAGES = {0x696679, 0xc6d7df, 0xff7739, 0xffe344, 0x8792a1,
            0xffffff, 0xff9699, 0x57cec9, 0x8dda7a, 0xd16ceb, 0x4383ff, 0x9b53c1, 0x459f55, 0xe84450, 0x6055ff};

    static int tier(String name) {
        int index = TIERS.indexOf(name);
        if (index < 0) throw new IllegalArgumentException("Unknown voltage tier " + name);
        return index;
    }

    static int voltage(int tier) {
        return VOLTAGES[tier];
    }

    /** A bank of five segments with a new row at each fifth tier, readable without colour. */
    void gauge(int x, int y, int n, int color) {
        for (int i = 0; i < 5; i++) {
            int height = (n + 4 - i) / 5;
            box(INK, x + i * 4 - 1, y - 6, 4, 7);
            box(SLATE, x + i * 4, y - 2, 2, 2);
            if (height > 0) box(color, x + i * 4, y - 2 * height, 2, 2 * height);
        }
    }

    private final Graphics2D g;

    Icon(Graphics2D g) {
        this.g = g;
    }

    static int hi(int c) {
        return blend(c, LIGHT, .5);
    }

    static int lo(int c) {
        return blend(c, INK, .5);
    }

    void box(int c, int x, int y, int w, int h) {
        g.setColor(new Color(c));
        g.fillRect(x, y, w, h);
    }

    void oval(int c, int x, int y, int w, int h) {
        g.setColor(new Color(c));
        g.fillOval(x, y, w, h);
    }

    void poly(int c, int... xy) {
        var shape = new Polygon();
        for (int i = 0; i < xy.length; i += 2) shape.addPoint(xy[i], xy[i + 1]);
        g.setColor(new Color(c));
        g.fillPolygon(shape);
    }

    void line(int c, int x, int y, int u, int v) {
        g.setColor(new Color(c));
        g.drawLine(x, y, u, v);
    }

    /** A continuous square-ended pixel stroke, including even widths. */
    void stroke(int c, int x, int y, int u, int v, int w) {
        int n = Math.max(1, Math.max(Math.abs(x - u), Math.abs(y - v)));
        for (int i = 0; i <= n; i++)
            box(c, x + Math.round((u - x) * i / (float) n) - w / 2,
                    y + Math.round((v - y) * i / (float) n) - w / 2, w, w);
    }

    void plate(int c, int x, int y, int w, int h) {
        box(INK, x, y, w, h);
        box(hi(c), x + 1, y + 1, w - 2, h - 2);
        box(lo(c), x + 2, y + 2, w - 3, h - 3);
        box(c, x + 2, y + 2, w - 4, h - 4);
    }

    void disc(int c, int x, int y, int r) {
        oval(c, x - r, y - r, r * 2, r * 2);
    }

    void ball(int c, int x, int y, int r) {
        disc(INK, x, y, r);
        disc(lo(c), x, y, r - 1);
        disc(c, x - 1, y - 1, r - 2);
        disc(hi(c), x - r / 3, y - r / 3, Math.max(1, r / 3));
        if (r > 5) box(LIGHT, x - r / 2, y - r / 2, r / 3, 2);
    }

    void diamond(int c, int x, int y, int rx, int ry) {
        poly(c, x, y - ry, x + rx, y, x, y + ry, x - rx, y);
    }

    void spark(int c, int x, int y, int r) {
        box(c, x - r, y, 2 * r + 1, 1);
        box(c, x, y - r, 1, 2 * r + 1);
        if (r > 2) box(c, x - 1, y - 1, 3, 3);
        box(LIGHT, x, y, 1, 1);
    }

    void rivet(int x, int y) {
        box(INK, x - 1, y - 1, 3, 3);
        box(ICE, x - 1, y - 1, 2, 2);
        box(LIGHT, x - 1, y - 1, 1, 1);
    }

    /** Pale glass above a coloured, graduated liquid. */
    void vial(int c, int cap, int x, int y, int w, int h, int level) {
        plate(ICE, x, y + 4, w, h - 4);
        box(DARK, x + 2, y + 6, w - 4, h - 8);
        if (level > 0) {
            box(lo(c), x + 2, y + h - 2 - level, w - 4, level);
            box(c, x + 2, y + h - 2 - level, w - 5, level - 1);
            box(hi(c), x + 2, y + h - 2 - level, w - 4, 1);
        }
        box(LIGHT, x + 2, y + 6, 1, h - 10);
        plate(cap, x + 1, y, w - 2, 5);
        for (int dy = 8; dy < h - 3; dy += 4) box(INK, x + w - 4, y + dy, 2, 1);
    }
}
