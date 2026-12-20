// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** The arcade cabinets, Minesweeper cells, coins, drinks and the Trading Station. Numbers are drawn from a small pixel font. */
final class Arcade {
    private static final int[] BLOCKS = {0x4fa3d9, 0xe0b23c, 0xb565c9, 0x5cb85c, 0xd9534f, 0x5468c4, 0xe08a3c};
    private static final int[] NUMBERS = {0x2b50d8, 0x2f8f3a, 0xd0342c, 0x23247a, 0x7a1f1f, 0x1f7a7a, 0x202020, 0x707070};
    private static final int[] COINS = {0xd32f2f, 0xf57c00, 0xfbc02d, 0x388e3c, 0x00897b, 0x1976d2, 0x3949ab, 0x8e24aa};
    /** Three columns by five rows, from the top left. */
    private static final int[] DIGITS = {0b111101101101111, 0b010110010010111, 0b111001111100111, 0b111001111001111, 0b101101111001001,
            0b111100111001111, 0b111100111101111, 0b111001001010010, 0b111101111101111, 0b111101111001111};
    /** One for each voltage tier. */
    private static final int[] TIERS = {0xc8c8c8, 0xdcdcdc, 0xff6400, 0xffff1e, 0x808080, 0xf0f0f5, 0xf8a0a0, 0x1e90ff, 0x00d0a0, 0xc01515,
            0x7f3fff, 0x3f9f3f, 0x9f2f6f, 0x3f5fdf, 0xff3030};
    private static final int GLASS = 0x18202c, BODY = 0x343a4a, TRIM = 0x8f99ad;

    private final Graphics2D g;

    private Arcade(BufferedImage image) { g = image.createGraphics(); }

    static BufferedImage paint(String name) {
        var image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        var art = new Arcade(image);
        if (name.startsWith("coin_")) art.coin(Integer.parseInt(name.substring(5)));
        else if (name.startsWith("cell_")) art.cell(name.substring(5));
        else if (name.startsWith("screen_")) art.screen(name.substring(7));
        else if (name.startsWith("coke_")) art.coke(Integer.parseInt(name.substring(5)), false);
        else if (name.startsWith("large_coke_")) art.coke(Integer.parseInt(name.substring(11)), true);
        else if (name.startsWith("station_")) art.station(name.substring(8));
        else if (name.equals("card")) art.card();
        else if (name.equals("bank")) art.bank();
        else if (name.equals("marquee")) art.marquee();
        else art.body();
        art.g.dispose();
        return image;
    }

    private void box(int color, int x, int y, int w, int h) {
        g.setColor(new Color(color));
        g.fillRect(x, y, w, h);
    }

    private void tile(int color, int x, int y, int w, int h) {
        box(Artwork.blend(color, 0, .45), x, y, w, h);
        box(Artwork.blend(color, 0xffffff, .45), x, y, w - 1, h - 1);
        box(color, x + 1, y + 1, w - 2, h - 2);
    }

    private void digit(int value, int color, int x, int y, int size) {
        for (int i = 0; i < 15; i++) {
            if ((DIGITS[value] >> 14 - i & 1) != 0) box(color, x + i % 3 * size, y + i / 3 * size, size, size);
        }
    }

    private void body() {
        box(BODY, 0, 0, 32, 32);
        for (int y = 0; y < 32; y += 8) {
            box(Artwork.blend(BODY, 0xffffff, .12), 0, y, 32, 1);
            box(Artwork.blend(BODY, 0, .35), 0, y + 7, 32, 1);
        }
        box(TRIM, 0, 0, 2, 32);
        box(TRIM, 30, 0, 2, 32);
    }

    private void marquee() {
        box(0xc23a4a, 0, 0, 32, 32);
        box(0xffc83d, 0, 8, 32, 2);
        box(0xffc83d, 0, 22, 32, 2);
        for (int i = 0; i < 4; i++) tile(BLOCKS[i], 3 + i * 7, 13, 5, 6);
        for (int x = 1; x < 32; x += 4) {
            box(0xfff2c0, x, 5, 2, 2);
            box(0xfff2c0, x, 25, 2, 2);
        }
    }

    private void coin(int tier) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        int color = COINS[tier];
        g.setColor(new Color(Artwork.blend(color, 0, .55)));
        g.fillOval(2, 2, 28, 28);
        g.setColor(new Color(Artwork.blend(color, 0xffffff, .5)));
        g.fillOval(3, 3, 26, 26);
        g.setColor(new Color(color));
        g.fillOval(5, 5, 22, 22);
        g.setColor(new Color(Artwork.blend(color, 0, .25)));
        g.setStroke(new BasicStroke(1));
        g.drawOval(7, 7, 17, 17);
        digit(tier + 1, 0xffffff, 13, 11, 2);
    }

    private void coke(int tier, boolean large) {
        int color = TIERS[tier], top = large ? 2 : 7, left = large ? 8 : 10, width = 32 - 2 * left;
        if (!large) box(0xf2f2f2, 18, 1, 2, 8);
        box(0x9c2020, 13, top, 6, 3);
        box(0x5b2a1c, 12, top + 3, 8, 4);
        tile(0x5b2a1c, left, top + 6, width, 24 - top + 2);
        box(0x8a4a34, left + 2, top + 8, 2, 20 - top);
        tile(color, left, 16, width, 8);
        int x = tier >= 10 ? 13 : 15;
        if (tier >= 10) digit(1, 0x202028, x - 1, 17, 1);
        digit(tier % 10, 0x202028, tier >= 10 ? 17 : x, 17, 1);
    }

    private void card() {
        tile(0xd8b24a, 2, 7, 28, 19);
        box(0x3a2f18, 2, 11, 28, 3);
        tile(0xf2e2b0, 5, 17, 7, 6);
        for (int i = 0; i < 3; i++) box(0x7a5f20, 15, 17 + 2 * i, 12 - 3 * i, 1);
    }

    private void bank() {
        tile(0x3c4454, 6, 1, 20, 30);
        box(GLASS, 8, 4, 16, 12);
        g.setColor(new Color(0xffc83d));
        g.fillOval(12, 6, 8, 8);
        box(0x9a7418, 15, 8, 2, 4);
        for (int i = 0; i < 9; i++) tile(i == 8 ? 0x5cb85c : 0x8f99ad, 8 + i % 3 * 6, 18 + i / 3 * 4, 4, 3);
    }

    private void station(String side) {
        body();
        if (side.equals("side")) return;
        if (side.equals("top")) {
            tile(0x4c5466, 4, 4, 24, 24);
            tile(0xffc83d, 12, 12, 8, 8);
            return;
        }
        box(GLASS, 4, 3, 24, 15);
        for (int i = 0; i < 4; i++) {
            tile(BLOCKS[i], 6 + i * 5, 5, 4, 4);
            box(0x5cb85c, 6 + i * 5, 11, 3 - i % 2, 1);
            box(0xe0e4ee, 6 + i * 5, 14, 4, 1);
        }
        box(0x15181f, 6, 21, 20, 6);
        box(0x5d677d, 6, 27, 20, 1);
        tile(0xffc83d, 13, 22, 5, 4);
    }

    private void cell(String kind) {
        boolean open = kind.matches("[1-9]") || kind.equals("blast");
        if (kind.equals("frame")) {
            tile(0x4c5466, 0, 0, 32, 32);
            tile(0x5d677d, 4, 4, 24, 24);
            return;
        }
        if (open) {
            box(kind.equals("blast") ? 0xe03030 : 0xd8d8e0, 0, 0, 32, 32);
            box(0xa9a9b4, 0, 0, 32, 1);
            box(0xa9a9b4, 0, 0, 1, 32);
        } else {
            tile(0xa9a9b4, 0, 0, 32, 32);
            tile(0xb6b6c2, 2, 2, 28, 28);
        }
        switch (kind) {
            case "flag" -> {
                box(0x303038, 14, 6, 2, 18);
                box(0x303038, 9, 24, 13, 3);
                for (int i = 0; i < 6; i++) box(0xd0342c, 16, 6 + i, 11 - 2 * Math.abs(i - 3), 1);
            }
            case "mine", "blast" -> {
                box(0x202028, 15, 4, 2, 24);
                box(0x202028, 4, 15, 24, 2);
                g.setColor(new Color(0x202028));
                g.fillOval(8, 8, 16, 16);
                box(0xffffff, 12, 11, 3, 3);
            }
            case "1", "2", "3", "4", "5", "6", "7", "8" -> {
                int value = kind.charAt(0) - '0';
                digit(value, NUMBERS[value - 1], 10, 6, 4);
            }
            default -> {}
        }
    }

    /** A still picture of the game. */
    private void screen(String game) {
        box(GLASS, 0, 0, 32, 32);
        switch (game) {
            case "slots" -> {
                for (int i = 0; i < 3; i++) {
                    box(0xe9e4d4, 2 + i * 10, 6, 8, 20);
                    box(0xb9b29c, 2 + i * 10, 12, 8, 1);
                    box(0xb9b29c, 2 + i * 10, 20, 8, 1);
                    digit(7, 0xd0342c, 4 + i * 10, 14, 1);
                }
            }
            case "wide_slots" -> {
                for (int i = 0; i < 5; i++) {
                    box(0xe9e4d4, 1 + i * 6, 8, 5, 16);
                    box(BLOCKS[i], 2 + i * 6, 14, 3, 4);
                }
            }
            case "2048" -> {
                for (int i = 0; i < 16; i++) tile(BLOCKS[(i * 5 + i / 4) % 7], 2 + i % 4 * 7, 2 + i / 4 * 7, 6, 6);
            }
            case "just_get_10" -> {
                for (int i = 0; i < 16; i++) tile(BLOCKS[(i / 3 + i / 5) % 4], 2 + i % 4 * 7, 2 + i / 4 * 7, 7, 7);
                digit(1, 0xffffff, 7, 10, 2);
                digit(0, 0xffffff, 17, 10, 2);
            }
            case "game_24" -> {
                box(0x2f6b4a, 1, 1, 30, 30);
                box(0xf6f1e4, 4, 5, 11, 20);
                box(0xf6f1e4, 17, 7, 11, 20);
                digit(2, 0xb03030, 6, 10, 2);
                digit(4, 0x26262c, 19, 12, 2);
            }
            case "number_puzzle" -> {
                for (int i = 0; i < 8; i++) {
                    int x = 2 + i % 3 * 10, y = 2 + i / 3 * 10;
                    tile(0xd8c39a, x, y, 9, 9);
                    digit(i + 1, 0x2b2b33, x + 3, y + 2, 1);
                }
            }
            case "klotski" -> {
                tile(0xd9423c, 2, 12, 14, 7);
                tile(BLOCKS[0], 17, 2, 6, 18);
                tile(BLOCKS[1], 2, 2, 14, 8);
                tile(BLOCKS[3], 2, 21, 20, 7);
                tile(BLOCKS[2], 24, 14, 6, 14);
                box(0xffc83d, 30, 12, 2, 7);
            }
            case "tetris" -> {
                int[][] cells = {{3, 1, 2}, {4, 1, 2}, {5, 1, 2}, {4, 0, 2}, {0, 7, 0}, {1, 7, 0}, {2, 7, 4}, {3, 7, 4}, {5, 7, 1}, {6, 7, 1},
                        {7, 7, 1}, {0, 6, 0}, {1, 6, 0}, {2, 6, 5}, {5, 6, 3}, {6, 6, 3}, {7, 6, 1}, {7, 5, 3}};
                for (var cell : cells) tile(BLOCKS[cell[2]], cell[0] * 4, cell[1] * 4, 4, 4);
            }
            case "slidey" -> {
                int[][] bars = {{1, 26, 10, 1}, {12, 26, 14, 4}, {4, 20, 14, 0}, {20, 20, 10, 3}, {1, 14, 10, 2}, {16, 14, 6, 6}, {8, 8, 10, 5}};
                for (var bar : bars) tile(BLOCKS[bar[3]], bar[0], bar[1], bar[2], 5);
            }
            case "sudoku" -> {
                box(0xf4f4f8, 2, 2, 28, 28);
                for (int i = 0; i < 4; i++) {
                    box(0x2b2b33, 2 + i * 9, 2, 1, 28);
                    box(0x2b2b33, 2, 2 + i * 9, 28, 1);
                }
                for (int i = 0; i < 9; i++) if (i % 4 != 1) digit((i * 5 + 3) % 9 + 1, 0x2b62c8, 5 + i % 3 * 9, 4 + i / 3 * 9, 1);
            }
            case "sokoban" -> {
                box(0xcfc8b8, 4, 4, 24, 24);
                for (int i = 0; i < 8; i++) {
                    tile(0x8a6f5a, i * 4, 0, 4, 4);
                    tile(0x8a6f5a, i * 4, 28, 4, 4);
                    tile(0x8a6f5a, 0, i * 4, 4, 4);
                    tile(0x8a6f5a, 28, i * 4, 4, 4);
                }
                tile(0xd9a441, 15, 12, 7, 7);
                box(0xd9423c, 24, 14, 3, 3);
                box(0xe9b995, 9, 11, 3, 3);
                box(0x3f7fbf, 8, 14, 5, 5);
            }
            default -> throw new IllegalArgumentException(game);
        }
    }
}
