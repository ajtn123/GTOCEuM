// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Two texels per cell, leaving room for a one-texel keyline on either side of the drawing. */
record RecipeGlyph(int accent, String cells, int width) {
    static final String PREFIX = "gui/recipe/";
    static final Map<String, RecipeGlyph> MARKS = read("/recipe_marks.txt", 7);

    BufferedImage slot() {
        var image = new BufferedImage(18, 18, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try {
            paint(new Icon(g) {}, 2, 2, true);
        } finally {
            g.dispose();
        }
        return image;
    }

    static Map<String, RecipeGlyph> read(String resource, int width) {
        var drawings = new LinkedHashMap<String, RecipeGlyph>();
        var shapes = new HashSet<String>();
        var stream = Objects.requireNonNull(RecipeGlyph.class.getResourceAsStream(resource), resource);
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.isBlank() || line.startsWith("//")) continue;
                String[] row = line.split("\\s+");
                if (row.length != 9 || !row[1].matches("[0-9a-f]{6}")) throw new IllegalArgumentException(line);
                StringBuilder cells = new StringBuilder();
                for (int i = 2; i < row.length; i++) {
                    if (row[i].length() != width || !row[i].matches("[.#+=obr*g-]+"))
                        throw new IllegalArgumentException(line);
                    cells.append(row[i]);
                }
                var glyph = new RecipeGlyph(Integer.parseInt(row[1], 16), cells.toString(), width);
                if (!shapes.add(glyph.cells.replaceAll("[^.]", "#")) || drawings.put(row[0], glyph) != null)
                    throw new IllegalArgumentException("Duplicate recipe symbol " + row[0]);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Collections.unmodifiableMap(drawings);
    }

    void paint(Icon canvas, int left, int top, boolean active) {
        for (int i = 0; i < cells.length(); i++) {
            if (cells.charAt(i) != '.')
                canvas.box(0x172331, left + 2 * (i % width) - 1, top + 2 * (i / width) - 1, 4, 4);
        }
        for (int i = 0; i < cells.length(); i++) {
            char cell = cells.charAt(i);
            if (cell == '.') continue;
            int x = left + 2 * (i % width);
            int y = top + 2 * (i / width);
            int rgb = switch (cell) {
                case '+' -> Icon.LIGHT;
                case '-' -> Icon.lo(accent);
                case '=' -> Icon.ICE;
                case 'o' -> Icon.COPPER;
                case 'b' -> Icon.CYAN;
                case 'r' -> 0xff652f;
                case 'g' -> Icon.GREEN;
                case '*' -> Icon.GOLD;
                default -> accent;
            };
            if (!active) rgb = switch (cell) {
                case '+', '*' -> 0xb5c3cb;
                case '=' -> 0x8d9da8;
                case '-', 'o' -> 0x465869;
                default -> 0x65788a;
            };
            canvas.box(rgb, x, y, 2, 2);
            if (i < width || cells.charAt(i - width) == '.')
                canvas.box(Artwork.blend(rgb, Icon.LIGHT, .3), x, y, 2, 1);
        }
    }
}
