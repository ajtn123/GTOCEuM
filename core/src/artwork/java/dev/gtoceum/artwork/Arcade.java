// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** The cabinets and their games, board cells, Trading Station and pocket items. */
final class Arcade extends Icon {
    private static final int BODY = 0x302c50, EDGE = 0x5c5b89, GLASS = 0x12182c, CREAM = 0xffedbf;
    private static final int CORAL = 0xf45167, PEACH = 0xff9958, AQUA = 0x52edcb, VIOLET = 0x9666ff;
    private static final int[] COINS = {CORAL, PEACH, GOLD, GREEN, AQUA, CYAN, BLUE, VIOLET};
    private static final String[] AMOUNTS = {"1", "10", "100", "1K", "10K", "100K", "1M", "10M"};
    private static final int[] NUMBERS = {0x1b55bc, 0x116640, 0xbc263d, 0x422689, 0x7a281d, 0x116577, INK, 0x565670};
    // Three columns by five rows, with K and M for coin denominations.
    private static final int[] DIGITS = {
            0b111_101_101_101_111, 0b010_110_010_010_111, 0b111_001_111_100_111, 0b111_001_111_001_111,
            0b101_101_111_001_001, 0b111_100_111_001_111, 0b111_100_111_101_111, 0b111_001_001_010_010,
            0b111_101_111_101_111, 0b111_101_111_001_111, 0b101_101_110_101_101, 0b10001_11011_10101_10001_10001
    };

    private Arcade(Graphics2D g) {
        super(g);
    }

    static BufferedImage paint(String name) {
        var image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try {
            var art = new Arcade(g);
            if (name.startsWith("coin_")) art.coin(Integer.parseInt(name.substring(5)));
            else if (name.startsWith("cell_")) art.cell(name.substring(5));
            else if (name.startsWith("screen_")) art.screen(name.substring(7));
            else if (name.startsWith("coke_")) art.coke(Integer.parseInt(name.substring(5)), false);
            else if (name.startsWith("large_coke_")) art.coke(Integer.parseInt(name.substring(11)), true);
            else if (name.startsWith("station_")) art.station(name.substring(8));
            else switch (name) {
                case "card" -> art.card();
                case "bank" -> art.bank();
                case "marquee" -> art.marquee();
                case "body" -> art.body();
                case "trim" -> art.trim();
                case "button" -> art.buttons();
                default -> throw new IllegalArgumentException(name);
            }
            return image;
        } finally {
            g.dispose();
        }
    }

    private void digit(int value, int color, int x, int y, int size) {
        int width = value == 11 ? 5 : 3;
        for (int i = 0; i < width * 5; i++) {
            if ((DIGITS[value] >> (width * 5 - 1 - i) & 1) != 0)
                box(color, x + i % width * size, y + i / width * size, size, size);
        }
    }

    private void tile(int color, int x, int y, int w, int h) {
        box(lo(color), x, y, w, h);
        box(color, x, y, w - 1, h - 1);
        box(hi(color), x, y, w - 1, 1);
        box(hi(color), x, y, 1, h - 2);
    }

    // The two cabinet sections sample the first 28 columns and, respectively, 30 and 12 rows.
    private void body() {
        box(BODY, 0, 0, 32, 32);
        for (int x : new int[]{0, 25}) {
            box(INK, x, 0, 3, 32);
            box(EDGE, x, 0, 1, 32);
            box(VIOLET, x + 1, 2, 1, 24);
        }
        for (int y : new int[]{2, 5, 8}) {
            box(INK, 6, y, 16, 2);
            box(EDGE, 6, y + 2, 16, 1);
        }
        box(GLASS, 3, 12, 22, 16);
        box(PINK, 3, 12, 22, 1);
        disc(CORAL, 14, 21, 7);
        box(GOLD, 11, 14, 6, 2);
        box(PEACH, 9, 16, 10, 2);
        for (int y : new int[]{19, 22, 25}) box(GLASS, 5, y, 18, 1);
        poly(PURPLE, 3, 27, 3, 22, 8, 19, 16, 27);
        poly(VIOLET, 9, 27, 19, 20, 25, 24, 25, 27);
        poly(BODY, 4, 27, 8, 21, 14, 27, 19, 22, 25, 27);
        box(CYAN, 3, 27, 22, 1);
        box(INK, 0, 29, 32, 3);
    }

    private void trim() {
        plate(BODY, 0, 0, 32, 32);
        box(INK, 0, 0, 32, 4);
        box(EDGE, 0, 0, 32, 1);
        box(BODY, 0, 1, 32, 2);
        for (int x : new int[]{4, 18}) {
            for (int y = 8; y < 24; y += 3) box(INK, x, y, 8, 2);
        }
        for (int x : new int[]{3, 26}) for (int y : new int[]{5, 26}) rivet(x, y);
    }

    private void buttons() {
        for (int y : new int[]{0, 16}) {
            int color = y == 0 ? CORAL : AQUA;
            box(lo(color), 0, y, 32, 16);
            box(color, 1, y, 30, 12);
            box(hi(color), 2, y, 28, 4);
            box(LIGHT, 4, y + 1, 5, 2);
        }
    }

    // The marquee is 13.5 units wide and only four high. Stretch the emblem vertically in the atlas.
    private void marquee() {
        box(INK, 0, 0, 32, 32);
        box(0x552668, 0, 3, 32, 26);
        box(PINK, 0, 3, 32, 3);
        box(VIOLET, 0, 26, 32, 3);
        for (int x : new int[]{0, 22}) {
            box(CORAL, x, 11, 10, 11);
            box(GOLD, x, 13, 10, 5);
        }
        for (int i = 0; i < 4; i++) {
            box(CREAM, 4 + i, 7 + 3 * i, 2, 3);
            box(CREAM, 26 - i, 7 + 3 * i, 2, 3);
            box(CREAM, 7 - i, 16 + 3 * i, 2, 3);
            box(CREAM, 23 + i, 16 + 3 * i, 2, 3);
        }
        diamond(AQUA, 16, 16, 7, 16);
        diamond(INK, 16, 16, 5, 13);
        diamond(GOLD, 16, 16, 3, 10);
        box(CREAM, 15, 12, 2, 8);
    }

    private void coin(int tier) {
        int color = COINS[tier];
        disc(INK, 16, 16, 15);
        disc(lo(GOLD), 16, 16, 14);
        disc(GOLD, 16, 15, 13);
        disc(CREAM, 15, 14, 11);
        disc(INK, 16, 15, 10);
        disc(color, 16, 15, 9);
        for (int x = 10; x <= 22; x += 4) box(lo(GOLD), x, 26, 2, 2);
        spark(LIGHT, 8, 7, 2);
        // The narrow leading 1 leaves room for the complete amount, including 100K.
        String label = AMOUNTS[tier];
        boolean narrow = label.length() > 1;
        int width = label.length() * 8 - 2 - (narrow ? 4 : 0) + (label.endsWith("M") ? 4 : 0);
        int x = (32 - width) / 2;
        box(INK, x - 2, 9, width + 4, 14);
        box(lo(color), x - 1, 10, width + 2, 12);
        for (int i = 0; i < label.length(); i++) {
            char c = label.charAt(i);
            if (narrow && i == 0) {
                box(LIGHT, x, 11, 2, 10);
                x += 4;
            } else {
                digit(c == 'K' ? 10 : c == 'M' ? 11 : c - '0', LIGHT, x, 11, 2);
                x += 8;
            }
        }
    }

    private void coke(int tier, boolean large) {
        int color = voltage(tier);
        int left = large ? 4 : 6, width = 32 - 2 * left;
        if (large) {
            plate(RED, 10, 1, 12, 5);
            box(INK, 11, 6, 10, 3);
            box(0x934034, 13, 6, 6, 3);
            box(INK, 8, 8, 16, 3);
            box(0xc16438, 10, 8, 12, 3);
        } else {
            box(INK, 19, 1, 7, 4);
            box(INK, 18, 2, 4, 7);
            box(CREAM, 20, 2, 5, 2);
            box(CREAM, 19, 3, 2, 5);
        }
        int top = large ? 10 : 7;
        plate(large ? 0x71311f : RED, left, top, width, 30 - top);
        box(large ? PEACH : CORAL, left + 2, top + 2, 2, 26 - top);
        if (!large) {
            box(ICE, left + 1, 8, width - 2, 2);
            box(STEEL, left + 1, 27, width - 2, 2);
        }
        box(lo(color), left, 12, width, 14);
        box(color, left + 1, 12, width - 3, 13);
        box(hi(color), left + 2, 12, 2, 13);
        int x = tier < 10 ? 11 : 8;
        box(lo(color), x, 13, 32 - 2 * x, 12);
        box(INK, x, 14, 32 - 2 * x, 10);
        if (large) {
            box(PEACH, 8, 9, 4, 2);
            box(CREAM, 6, 16, 1, 5);
            box(0xad4e2a, 9, 27, 13, 1);
        }
        if (tier >= 10) digit(1, LIGHT, 9, 14, 2);
        digit(tier % 10, LIGHT, tier < 10 ? 13 : 17, 14, 2);
    }

    private void card() {
        plate(GOLD, 1, 6, 30, 20);
        box(GLASS, 2, 9, 28, 4);
        box(AQUA, 2, 12, 28, 1);
        plate(PEACH, 4, 15, 9, 7);
        box(CREAM, 6, 17, 5, 3);
        box(lo(GOLD), 8, 16, 1, 5);
        diamond(INK, 23, 18, 6, 5);
        diamond(AQUA, 23, 18, 4, 3);
        box(CREAM, 22, 17, 2, 2);
    }

    private void bank() {
        plate(EDGE, 5, 1, 22, 30);
        box(GLASS, 8, 4, 16, 12);
        disc(GOLD, 16, 10, 5);
        diamond(lo(GOLD), 16, 10, 3, 4);
        box(CREAM, 15, 8, 2, 4);
        for (int i = 0; i < 9; i++)
            tile(i == 8 ? AQUA : i == 6 ? CORAL : ICE, 8 + i % 3 * 6, 18 + i / 3 * 4, 5, 3);
    }

    private void station(String side) {
        plate(EDGE, 0, 0, 32, 32);
        plate(BODY, 3, 3, 26, 26);
        switch (side) {
            case "top" -> {
                diamond(INK, 16, 16, 12, 12);
                diamond(GOLD, 16, 16, 9, 9);
                diamond(INK, 16, 16, 6, 6);
                diamond(AQUA, 16, 16, 4, 4);
            }
            case "side" -> {
                for (int y = 8; y <= 23; y += 4) {
                    box(INK, 8, y, 16, 3);
                    box(STEEL, 8, y, 16, 1);
                }
                box(AQUA, 5, 5, 22, 1);
            }
            case "front" -> {
                box(GLASS, 5, 5, 22, 14);
                disc(GOLD, 12, 12, 5);
                diamond(lo(GOLD), 12, 12, 3, 4);
                box(CREAM, 11, 10, 2, 4);
                for (int i = 0; i < 3; i++) {
                    box(i == 0 ? AQUA : ICE, 19, 8 + i * 3, 6 - i, 2);
                }
                tile(STEEL, 5, 20, 22, 7);
                box(INK, 7, 22, 18, 3);
                box(AQUA, 8, 23, 12, 1);
                box(GOLD, 21, 23, 3, 1);
            }
            default -> throw new IllegalArgumentException(side);
        }
    }

    private void cell(String kind) {
        // MinesweeperCell uses 9 as an open, empty square.
        if (kind.matches("[1-9]")) {
            box(STEEL, 0, 0, 32, 32);
            box(ICE, 1, 1, 30, 30);
            box(0xe0edf4, 2, 2, 29, 29);
            if (!kind.equals("9")) {
                int value = kind.charAt(0) - '0';
                digit(value, NUMBERS[value - 1], 10, 6, 4);
            }
            return;
        }
        plate(EDGE, 0, 0, 32, 32);
        plate(kind.equals("blast") ? CORAL : kind.equals("frame") ? BODY : 0x7583ab, 3, 3, 26, 26);
        switch (kind) {
            case "frame" -> {
                for (int x : new int[]{6, 25}) for (int y : new int[]{6, 25}) rivet(x, y);
                diamond(INK, 16, 16, 9, 9);
                diamond(EDGE, 16, 16, 6, 6);
                diamond(CYAN, 16, 16, 3, 3);
            }
            case "closed" -> {
                box(hi(STEEL), 7, 7, 8, 2);
                box(hi(STEEL), 7, 9, 2, 5);
            }
            case "flag" -> {
                box(INK, 8, 23, 15, 3);
                box(INK, 11, 6, 4, 18);
                box(CREAM, 12, 6, 2, 17);
                poly(INK, 14, 5, 28, 12, 14, 20);
                poly(RED, 14, 6, 26, 12, 14, 18);
                box(hi(RED), 15, 9, 3, 2);
            }
            case "mine", "blast" -> {
                if (kind.equals("blast")) {
                    diamond(GOLD, 16, 16, 16, 16);
                    box(PEACH, 5, 5, 22, 22);
                }
                box(INK, 14, 4, 4, 24);
                box(INK, 4, 14, 24, 4);
                for (int x : new int[]{7, 21}) for (int y : new int[]{7, 21}) box(INK, x, y, 4, 4);
                disc(INK, 16, 16, 9);
                disc(DARK, 15, 15, 6);
                box(ICE, 11, 11, 4, 3);
                diamond(kind.equals("blast") ? LIGHT : RED, 17, 17, 4, 4);
            }
            default -> throw new IllegalArgumentException(kind);
        }
    }

    /** Large shapes distinguish the games when a cabinet is only a few pixels wide. */
    private void screen(String game) {
        box(GLASS, 0, 0, 32, 32);
        switch (game) {
            case "slots", "wide_slots" -> reels(game.equals("wide_slots"));
            case "2048" -> {
                int[] colors = {GOLD, CORAL, PEACH, VIOLET};
                for (int i = 0; i < 16; i++) {
                    tile(colors[(i + i / 4) % 4], 2 + i % 4 * 7, 2 + i / 4 * 7, 7, 7);
                }
                box(INK, 0, 10, 32, 14);
                int x = 1;
                for (int n : new int[]{2, 0, 4, 8}) {
                    digit(n, n == 0 || n == 8 ? GOLD : LIGHT, x, 12, 2);
                    x += 8;
                }
            }
            case "just_get_10" -> {
                int[] colors = {BLUE, AQUA, GREEN, VIOLET};
                for (int i = 0; i < 25; i++) {
                    tile(colors[(i / 2 + i / 5) % 4], 1 + i % 5 * 6, 1 + i / 5 * 6, 6, 6);
                }
                box(INK, 5, 6, 22, 20);
                digit(1, LIGHT, 6, 8, 3);
                digit(0, GOLD, 17, 8, 3);
            }
            case "game_24" -> {
                box(0x175d50, 0, 0, 32, 32);
                for (int x : new int[]{1, 17}) {
                    int y = x == 1 ? 2 : 6;
                    int suit = x == 1 ? 0xcc2844 : INK;
                    tile(0xfff6dc, x, y, 14, 24);
                    digit(x == 1 ? 2 : 4, suit, x + 2, y + 4, 3);
                    diamond(suit, x + 10, y + 21, 2, 2);
                }
            }
            case "number_puzzle" -> {
                for (int i = 0; i < 8; i++) {
                    int x = 1 + i % 3 * 10, y = 1 + i / 3 * 10;
                    tile(i == 7 ? AQUA : i % 2 == 0 ? CREAM : GOLD, x, y, 9, 9);
                    digit(i + 1, INK, x + 3, y + 2, 1);
                }
            }
            case "klotski" -> {
                tile(GOLD, 1, 1, 15, 5);
                tile(PURPLE, 16, 1, 5, 15);
                tile(BLUE, 21, 1, 10, 5);
                tile(AQUA, 1, 16, 5, 15);
                tile(PEACH, 6, 21, 15, 5);
                tile(BLUE, 21, 16, 5, 15);
                tile(CORAL, 1, 11, 10, 5);
                box(CREAM, 7, 12, 2, 2);
                poly(CORAL, 25, 9, 31, 13, 25, 17);
            }
            case "tetris" -> {
                // A piece in free fall over a broken stack of lights.
                for (int x : new int[]{11, 18}) box(EDGE, x, 1, 2, 5);
                for (int x : new int[]{6, 11, 16}) tile(AQUA, x, 6, 5, 5);
                tile(AQUA, 11, 11, 5, 5);
                for (int i = 0; i < 6; i++) {
                    int height = switch (i) {
                        case 0, 5 -> 3;
                        case 1, 4 -> 2;
                        case 3 -> 1;
                        default -> 0;
                    };
                    for (int j = 0; j < height; j++)
                        tile(i < 2 ? VIOLET : j == 0 ? GOLD : CORAL, i * 5 + 1, 26 - j * 5, 5, 5);
                }
            }
            case "slidey" -> {
                for (int i = 0; i < 3; i++) {
                    box(AQUA, 6 - i * 2, 1 + i * 2, 3, 2);
                    box(AQUA, 23 + i * 2, 1 + i * 2, 3, 2);
                }
                box(AQUA, 5, 4, 22, 2);
                int[][] bars = {{1, 26, 10, GOLD}, {13, 26, 18, CORAL}, {4, 20, 13, BLUE}, {20, 20, 11, GREEN},
                        {1, 14, 10, PURPLE}, {16, 14, 6, PEACH}, {8, 8, 13, CYAN}};
                for (var bar : bars) tile(bar[3], bar[0], bar[1], bar[2], 5);
            }
            case "sudoku" -> {
                for (int i = 0; i < 9; i++) {
                    int x = 1 + i % 3 * 10, y = 1 + i / 3 * 10;
                    box(i == 4 ? hi(CYAN) : LIGHT, x, y, 9, 9);
                    for (int j : new int[]{3, 6}) {
                        box(ICE, x + j, y, 1, 9);
                        box(ICE, x, y + j, 9, 1);
                    }
                    if (i != 1 && i != 5) digit(i * 5 % 9 + 1, 0x193c86, x + 3, y + 2, 1);
                }
                for (int i : new int[]{10, 20}) {
                    box(0x294467, i, 1, 2, 29);
                    box(0x294467, 1, i, 29, 2);
                }
            }
            case "sokoban" -> {
                box(0x735646, 1, 1, 30, 30);
                for (int i = 0; i < 6; i++) {
                    tile(STEEL, 1 + 5 * i, 1, 5, 5);
                    tile(STEEL, 1 + 5 * i, 26, 5, 5);
                    tile(STEEL, 1, 1 + 5 * i, 5, 5);
                    tile(STEEL, 26, 1 + 5 * i, 5, 5);
                }
                tile(STEEL, 6, 21, 5, 5);
                tile(STEEL, 21, 6, 5, 5);
                diamond(CORAL, 23, 16, 3, 4);
                box(INK, 22, 15, 2, 2);
                tile(GOLD, 13, 12, 8, 8);
                line(lo(COPPER), 14, 13, 19, 18);
                line(lo(COPPER), 19, 13, 14, 18);
                box(AQUA, 7, 15, 5, 6);
                box(CREAM, 8, 12, 4, 4);
                box(INK, 9, 13, 3, 2);
                box(PEACH, 7, 11, 6, 2);
            }
            default -> throw new IllegalArgumentException(game);
        }
    }

    private void reels(boolean wide) {
        int count = wide ? 5 : 3;
        int pitch = 30 / count;
        box(wide ? lo(CYAN) : lo(CORAL), 0, 1, 32, 30);
        box(INK, 0, 4, 32, 24);
        for (int i = 0; i < count; i++) {
            int x = 1 + i * pitch, center = x + pitch / 2;
            tile(wide ? 0x314975 : CREAM, x, 5, pitch, 22);
            for (int y : new int[]{8, 23}) {
                box((y + i) % 2 == 0 ? BLUE : PEACH, center - 2, y - 1, 3, 3);
            }
            diamond(wide ? AQUA : CORAL, center, 16, pitch / 2 - 1, 5);
            box(wide ? LIGHT : GOLD, center - 1, 15, 2, 2);
        }
        for (int y : new int[]{1, 29}) for (int x = 2; x < 32; x += 5) box(GOLD, x, y, 3, 2);
    }
}
