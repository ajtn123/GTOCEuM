// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** Two 20-pixel views of each process. ModularUI reveals the lower image from left to right. */
final class ProgressBars extends Icon {
    static final String PREFIX = "gui/progress_bar/progress_bar_";
    private static final Map<String, RecipeGlyph> PROCESSES = RecipeGlyph.read("/processes.txt", 9);
    static final List<String> NAMES;
    static {
        var names = new LinkedHashSet<>(List.of(
                "arc_furnace", "unpacker", "replicator", "recycler", "mining_module", "drilling_module"));
        names.addAll(PROCESSES.keySet());
        NAMES = List.copyOf(names);
    }

    private final int edge, shade, fill, light, glint;

    private ProgressBars(Graphics2D g, int color, boolean active) {
        super(g);
        edge = 0x172331;
        shade = active ? lo(color) : 0x3f5263;
        fill = active ? color : 0x6b7e8c;
        light = active ? hi(color) : 0x8d9da8;
        glint = active ? LIGHT : 0xb5c3cb;
    }

    static BufferedImage sprite(String id) {
        int color = switch (id) {
            case "arc_furnace" -> 0xff8043;
            case "unpacker" -> GOLD;
            case "replicator" -> CYAN;
            case "recycler" -> GREEN;
            case "mining_module" -> 0xc398ff;
            case "drilling_module" -> 0x68b4ff;
            default -> PROCESSES.get(id).accent();
        };
        var image = new BufferedImage(20, 40, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try {
            for (int i = 0; i < 2; i++) {
                var bar = new ProgressBars(g, color, i == 1);
                bar.glyph(id, i == 1);
                g.translate(0, 20);
            }
        } finally {
            g.dispose();
        }
        return image;
    }

    private void glyph(String id, boolean active) {
        // A continuous rail makes even a one-pixel advance visible through gaps in the drawing.
        box(edge, 0, 16, 20, 4);
        box(fill, 1, 17, 18, 2);
        box(light, 1, 17, 18, 1);
        switch (id) {
            case "arc_furnace" -> furnace();
            case "unpacker" -> carton();
            case "replicator" -> copies();
            case "recycler" -> cycle();
            case "mining_module" -> pick();
            case "drilling_module" -> auger();
            default -> PROCESSES.get(id).paint(this, 1, 1, active);
        }
    }

    private void furnace() {
        // Two carbon electrodes, a bright arc and a wide bath of molten metal.
        for (int x : new int[]{4, 12}) {
            box(edge, x, 0, 4, 7);
            box(shade, x + 1, 1, 2, 5);
            box(light, x + 1, 4, 2, 2);
        }
        poly(edge, 1, 7, 19, 7, 15, 15, 5, 15);
        poly(shade, 3, 9, 17, 9, 14, 14, 6, 14);
        box(fill, 3, 8, 14, 3);
        box(light, 5, 8, 9, 1);
        stroke(edge, 11, 2, 8, 6, 4);
        stroke(edge, 11, 6, 8, 10, 4);
        poly(glint, 10, 1, 13, 1, 10, 5, 13, 5, 8, 11, 9, 7, 6, 7);
        box(light, 8, 12, 4, 1);
    }

    private void carton() {
        box(edge, 3, 6, 14, 9);
        box(shade, 4, 7, 12, 7);
        box(fill, 4, 8, 5, 6);
        box(light, 5, 10, 3, 2);
        for (int left : new int[]{0, 13}) {
            int d = left == 0 ? 1 : -1;
            poly(edge, left, 4, left + 7, 4, left + 7 + d * 3, 9, left + d * 3, 9);
            poly(light, left + 2, 5, left + 6, 5, left + 6 + d * 2, 8, left + 2 + d * 2, 8);
        }
        poly(edge, 5, 5, 10, 0, 15, 5, 12, 5, 12, 9, 8, 9, 8, 5);
        poly(glint, 7, 5, 10, 2, 13, 5);
        box(glint, 9, 4, 2, 4);
    }

    private void copies() {
        for (int i = 0; i < 2; i++) {
            int x = 1 + i * 6, y = 1 + i * 4;
            box(edge, x, y, 12, 10);
            box(i == 0 ? shade : fill, x + 1, y + 1, 10, 8);
            box(light, x + 2, y + 1, 8, 1);
            box(edge, x + 3, y + 3, 6, 5);
            box(light, x + 4, y + 4, 4, 3);
        }
        box(glint, 4, 12, 1, 3);
        box(glint, 3, 13, 3, 1);
        box(glint, 15, 0, 2, 5);
        box(glint, 13, 2, 6, 1);
    }

    private void cycle() {
        // Three bent arrows, each built from the same stroke weights.
        for (int width : new int[]{4, 2}) {
            int c = width == 4 ? edge : fill;
            stroke(c, 7, 5, 10, 2, width);
            stroke(c, 10, 2, 13, 5, width);
            stroke(c, 16, 9, 18, 12, width);
            stroke(c, 18, 12, 12, 12, width);
            stroke(c, 7, 12, 3, 12, width);
            stroke(c, 3, 12, 4, 8, width);
        }
        poly(light, 15, 2, 15, 7, 10, 7);
        poly(light, 13, 9, 13, 15, 9, 12);
        poly(light, 0, 8, 5, 5, 7, 10);
    }

    private void pick() {
        stroke(edge, 3, 13, 14, 2, 4);
        stroke(fill, 3, 13, 14, 2, 2);
        poly(edge, 2, 2, 8, 0, 13, 2, 17, 6, 18, 11, 15, 9, 10, 5, 5, 4);
        poly(light, 3, 2, 8, 1, 13, 3, 16, 6, 17, 9, 12, 5, 7, 3);
        box(shade, 9, 2, 3, 3);
        box(glint, 10, 2, 2, 2);
        poly(edge, 9, 15, 11, 10, 15, 10, 19, 15);
        box(shade, 11, 12, 5, 2);
        box(fill, 12, 11, 2, 2);
        box(glint, 15, 13, 2, 1);
    }

    private void auger() {
        box(edge, 4, 0, 12, 5);
        box(fill, 5, 1, 10, 2);
        for (int x : new int[]{7, 11}) box(shade, x, 1, 2, 2);
        poly(edge, 5, 4, 15, 4, 14, 11, 10, 15, 6, 11);
        for (int i = 0; i < 3; i++) {
            int y = 6 + i * 3;
            stroke(fill, 7 + i, y, 13 - i, y - 2, 2);
            stroke(shade, 7 + i, y + 1, 13 - i, y - 1, 1);
            box(glint, 6 + i, y - 1, 2, 1);
        }
        for (int x : new int[]{0, 14}) {
            box(edge, x, 12, 6, 3);
            box(shade, x, 12, 5, 2);
            box(light, x + 2, 9, 2, 2);
        }
    }
}
