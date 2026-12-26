// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static dev.gtoceum.artwork.Artwork.blend;

/** The glass, fitted trim and indicators of a controller. GT draws the casing and rotates the complete face. */
final class ControllerFaces extends Icon {
    static final String PREFIX = "block/controllers/";

    private enum Frame {
        STAR(0x85709d, 6), SPACE(0x95aacd, 4), ATOM(0x697f8c, 5), FIELD(0x55719c, 5),
        POWER(0x747991, 3), STEAM(0xb57241, 3), KILN(0x956359, 5), MILL(0x8399a3, 2),
        MINE(0x7f7665, 3), TANK(0x71919e, 4), COLD(0x76acc4, 4), WATER(0x5294b0, 5),
        DATA(0x627494, 2), VAULT(0x7f889d, 2), GREEN(0x739579, 5), RUNE(0x9b7095, 5),
        FAB(0x758ba0, 2), LAB(0x82a3ac, 3);

        final int metal, cut;

        Frame(int metal, int cut) {
            this.metal = metal;
            this.cut = cut;
        }
    }

    private enum Status {
        IDLE(0x87acc6, "...... ...... ###### ###### ...... ......"),
        ACTIVE(0x5ff9b9, "##.... ####.. ###### ###### ####.. ##...."),
        WAITING(0xffce56, "###### .#..#. ..##.. ..##.. .####. ######"),
        PAUSED(0xff8669, "##..## ##..## ##..## ##..## ##..## ##..##");

        final int color;
        final String mark;

        Status(int color, String mark) {
            this.color = color;
            this.mark = mark.replace(" ", "");
        }
    }

    private record Design(Frame frame, int tier, int accent, String drawing) {}

    private static final Map<String, Design> DESIGNS = readDesigns();

    private static List<String[]> table(String resource) {
        var stream = Objects.requireNonNull(ControllerFaces.class.getResourceAsStream(resource), resource);
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            return reader.lines().map(String::strip).filter(s -> !s.isEmpty() && !s.startsWith("//"))
                    .map(s -> s.split("\\s+")).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String drawing(String[] words, int start) {
        if (words.length != start + 9) throw new IllegalArgumentException("Expected nine rows for " + words[0]);
        var pixels = new StringBuilder();
        for (int i = start; i < words.length; i++) {
            if (!words[i].matches("[.+=:#o*bgr-]{10}"))
                throw new IllegalArgumentException("Invalid row " + words[i] + " on " + words[0]);
            pixels.append(words[i]);
        }
        return pixels.toString();
    }

    private static Map<String, Design> readDesigns() {
        var result = new HashMap<String, Design>();
        for (String[] words : table("/controllers.txt")) {
            String pixels = drawing(words, 3);
            if (!words[1].matches("[A-Z]+(/[a-z]+)?") || !words[2].matches("[0-9a-f]{6}"))
                throw new IllegalArgumentException("Invalid frame or accent on " + words[0]);
            String[] type = words[1].split("/");
            int tier = type.length == 1 ? -1 : Icon.tier(type[1]);
            var design = new Design(Frame.valueOf(type[0]), tier, Integer.parseInt(words[2], 16), pixels);
            if (result.put(words[0], design) != null)
                throw new IllegalArgumentException("Duplicate controller " + words[0]);
        }
        for (String[] words : table("/controller_fittings.txt")) {
            String key = words[0];
            if (!key.matches("[a-z0-9_]+/(side|top|back|bottom)"))
                throw new IllegalArgumentException("Invalid controller panel " + key);
            Design front = result.get(key.split("/")[0]);
            if (front == null) throw new IllegalArgumentException("No matching controller for " + key);
            var design = new Design(front.frame, front.tier, front.accent, drawing(words, 1));
            if (result.put(key, design) != null) throw new IllegalArgumentException("Duplicate panel " + key);
        }
        return Map.copyOf(result);
    }

    static boolean hasFitting(String id, String face) {
        return DESIGNS.containsKey(id + "/" + face);
    }

    static void draw(String key, Graphics2D g) {
        int split = key.lastIndexOf("/overlay_");
        String id = key.substring(PREFIX.length(), split);
        boolean glow = key.endsWith("_emissive");
        String[] suffix = key.substring(split + "/overlay_".length(), key.length() - (glow ? "_emissive".length() : 0))
                .split("_", 2);
        Design design = DESIGNS.get(suffix[0].equals("front") ? id : id + "/" + suffix[0]);
        if (design == null) throw new IllegalArgumentException("No controller drawing for " + key);
        Status status = switch (suffix.length == 1 ? "" : suffix[1]) {
            case "" -> Status.IDLE;
            case "active" -> Status.ACTIVE;
            case "waiting" -> Status.WAITING;
            case "paused" -> Status.PAUSED;
            default -> throw new IllegalArgumentException(key);
        };
        var panel = new ControllerFaces(g, design, status, glow);
        if (suffix[0].equals("front")) panel.console();
        else panel.auxiliary(suffix[0]);
    }

    private final Design design;
    private final Status status;
    private final boolean glow;
    private final int tint, metal, edge, shade, glass;

    private ControllerFaces(Graphics2D g, Design design, Status status, boolean glow) {
        super(g);
        this.design = design;
        this.status = status;
        this.glow = glow;
        tint = design.accent;
        metal = blend(design.frame.metal, tint, .14);
        edge = blend(metal, LIGHT, .66);
        shade = blend(metal, INK, .59);
        glass = blend(0x091322, tint, status == Status.ACTIVE ? .13 : .065);
    }

    @Override
    void box(int color, int x, int y, int w, int h) {
        if (!glow) super.box(color, x, y, w, h);
    }

    private void light(int color, int x, int y, int w, int h) {
        super.box(color, x, y, w, h);
    }

    private void bevel(int c, int x, int y, int w, int h, int cut) {
        for (int d = 0; d < cut; d++) {
            int margin = cut - d;
            box(c, x + margin, y + d, w - 2 * margin, 1);
            box(c, x + margin, y + h - 1 - d, w - 2 * margin, 1);
        }
        box(c, x, y + cut, w, h - 2 * cut);
    }

    private void rim(int x, int y, int w, int h, int cut) {
        bevel(INK, x, y, w, h, cut);
        bevel(shade, x + 1, y + 1, w - 2, h - 2, cut - 1);
        bevel(edge, x + 1, y + 1, w - 3, h - 4, cut - 1);
        bevel(metal, x + 2, y + 2, w - 4, h - 5, Math.max(0, cut - 2));
        bevel(glass, x + 3, y + 3, w - 6, h - 6, Math.max(0, cut - 3));
    }

    private void console() {
        rim(2, 1, 28, 25, design.frame.cut);
        // Square corners on the glass leave a full 10 by 9 grid even on the circular instruments.
        box(glass, 6, 4, 20, 18);
        if (design.frame == Frame.DATA || design.frame == Frame.LAB)
            for (int y = 5; y < 22; y += 2) box(blend(glass, tint, .07), 6, y, 20, 1);
        for (int x : new int[]{1, 26}) mounting(x);
        symbol(4);
        readout();
    }

    private void mounting(int x) {
        switch (design.frame) {
            case STAR, RUNE -> {
                int trim = design.frame == Frame.STAR ? GOLD : 0xffc18e;
                box(INK, x + 1, 7, 3, 13);
                box(trim, x + 2, 7, 1, 13);
                for (int y : new int[]{8, 16}) {
                    box(trim, x + 1, y, 3, 2);
                    box(LIGHT, x + 2, y, 1, 1);
                }
                bevel(INK, x, 10, 5, 6, 2);
                bevel(trim, x + 1, 11, 3, 4, 1);
                box(tint, x + 2, 12, 1, 2);
            }
            case SPACE -> {
                bevel(INK, x, 6, 5, 14, 1);
                for (int y = 7; y <= 16; y += 3) {
                    box(metal, x + 1, y, 3, 2);
                    box(edge, x + 1, y, 2, 1);
                }
            }
            case ATOM, MINE -> {
                int warning = design.frame == Frame.MINE ? 0xffb22f : 0xffe574;
                bevel(INK, x, 6, 5, 15, 1);
                for (int y = 7; y <= 17; y += 5) for (int i = 0; i < 3; i++)
                    box(warning, x + 1 + i, y + (x == 1 ? 2 - i : i) / 2, 1, 2);
            }
            case FIELD -> {
                for (int y : new int[]{6, 15}) {
                    bevel(INK, x, y, 5, 6, 1);
                    box(edge, x + 1, y + 1, 3, 4);
                    box(metal, x + 1, y + 2, 3, 3);
                    box(tint, x + 1, y == 6 ? 9 : 16, 3, 2);
                }
            }
            case POWER, STEAM -> {
                bevel(INK, x, 5, 5, 16, 1);
                box(shade, x + 1, 6, 3, 14);
                for (int y = 6; y <= 18; y += 3) {
                    box(COPPER, x, y, 5, 2);
                    box(0xffda8d, x + 1, y, 2, 1);
                }
            }
            case KILN, MILL, FAB -> {
                int trim = design.frame == Frame.KILN ? COPPER : metal;
                for (int y = 6; y < 20; y += 5) {
                    bevel(INK, x, y, 5, 5, 1);
                    box(trim, x + 1, y + 1, 3, 3);
                    box(edge, x + 1, y + 1, 2, 1);
                    if (design.frame == Frame.FAB) box(tint, x + 1, y + 3, 3, 1);
                }
            }
            case TANK, WATER, LAB -> {
                bevel(INK, x, 5, 5, 16, 1);
                box(metal, x + 1, 6, 3, 14);
                box(glass, x + 1, 8, 3, 10);
                int level = status == Status.ACTIVE ? 9 : x == 1 ? 6 : 4;
                box(lo(tint), x + 1, 18 - level, 3, level);
                box(tint, x + 1, 18 - level, 3, 2);
                box(edge, x + 1, 8, 1, 8);
            }
            case COLD -> {
                bevel(INK, x, 6, 5, 14, 2);
                for (int y = 7; y < 19; y += 2) box(edge, x + 1, y, 3, 1);
            }
            case DATA, VAULT -> {
                bevel(INK, x, 5, 5, 16, 1);
                if (design.frame == Frame.DATA) {
                    for (int y = 6; y < 20; y += 4) box(tint, x + 1, y, 3, 2);
                } else {
                    box(metal, x + 1, 6, 3, 14);
                    for (int y : new int[]{7, 16}) rivet(x + 2, y + 1);
                }
            }
            case GREEN -> {
                box(INK, x + 2, 6, 2, 14);
                for (int y = 6; y < 20; y += 5) {
                    box(0x487747, x + 1, y + 1, 3, 3);
                    box(0x9dd562, x, y, 3, 2);
                    box(0xd2f790, x, y, 1, 1);
                }
            }
        }
    }

    // Keep highlights inside a cell. Its entire 2 by 2 footprint has the same silhouette at inventory scale.
    private void symbol(int top) {
        String drawing = design.drawing;
        for (int i = 0; i < drawing.length(); i++) {
            char cell = drawing.charAt(i);
            if (cell == '.') continue;
            int x = 6 + 2 * (i % 10), y = top + 2 * (i / 10);
            int c = switch (cell) {
                case '+' -> blend(tint, LIGHT, status == Status.ACTIVE ? .91 : .63);
                case '#' -> tint;
                case '-' -> blend(tint, glass, .41);
                case '=' -> 0xdef0fa;
                case ':' -> 0x8294a9;
                case 'o' -> 0xd87b46;
                case '*' -> 0xffc759;
                case 'b' -> 0x59bcf3;
                case 'g' -> 0x8cdb65;
                case 'r' -> 0xfc6545;
                default -> throw new IllegalArgumentException("Unknown material " + cell);
            };
            if (cell == '+' || cell == '#' && status == Status.ACTIVE) {
                light(c, x, y, 2, 2);
            } else {
                box(c, x, y, 2, 2);
                if (i < 10 || drawing.charAt(i - 10) != cell) box(blend(c, LIGHT, .25), x, y, 2, 1);
                if (i >= 80 || drawing.charAt(i + 10) != cell) box(blend(c, INK, .27), x, y + 1, 2, 1);
            }
        }
    }

    private void readout() {
        bevel(INK, 3, 22, 26, 9, 2);
        bevel(shade, 4, 23, 24, 7, 1);
        box(INK, 5, 24, 14, 6);
        if (design.tier >= 0) {
            int color = blend(voltage(design.tier), LIGHT, .28);
            for (int i = 0; i < 15; i++) {
                int x = 5 + 3 * (i % 5), y = 24 + 2 * (i / 5);
                if (i <= design.tier) {
                    light(color, x, y, 2, 1);
                    light(blend(color, tint, .45), x, y + 1, 2, 1);
                } else box(SLATE, x, y, 2, 1);
            }
        } else {
            int lit = switch (status) {
                case ACTIVE -> 5;
                case WAITING -> 3;
                case PAUSED -> 2;
                case IDLE -> 1;
            };
            for (int i = 0; i < 5; i++) {
                int x = 5 + 3 * i;
                if (i < lit) light(tint, x, 25, 2, 4);
                else box(shade, x, 25, 2, 4);
            }
        }
        box(INK, 19, 23, 8, 7);
        for (int i = 0; i < status.mark.length(); i++) if (status.mark.charAt(i) == '#')
            light(status.color, 20 + i % 6, 24 + i / 6, 1, 1);
    }

    // Ports, service hatches and vents keep the controller's alloy and accent, with a smaller status light.
    private void auxiliary(String face) {
        int cut = switch (face) {
            case "side" -> 2;
            case "top" -> 5;
            case "bottom" -> 4;
            case "back" -> 3;
            default -> throw new IllegalArgumentException(face);
        };
        rim(3, 3, 26, 26, cut);
        for (int x : new int[]{1, 26}) {
            if (face.equals("top") || face.equals("bottom")) {
                for (int y : new int[]{8, 20}) {
                    bevel(INK, x, y, 5, 4, 1);
                    box(metal, x + 1, y + 1, 3, 2);
                    box(edge, x + 1, y + 1, 2, 1);
                }
            } else {
                bevel(INK, x, 9, 5, 14, 1);
                box(shade, x + 1, 10, 3, 12);
                for (int y : new int[]{12, 20}) rivet(x + 2, y);
            }
        }
        symbol(7);
        box(INK, 11, 25, 10, 4);
        light(status.color, 13, 26, 6, 2);
    }
}
