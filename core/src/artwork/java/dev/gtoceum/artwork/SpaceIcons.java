// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;

import static dev.gtoceum.artwork.Artwork.blend;

/** Survey media, upper stages and the protective equipment fitted to them. */
final class SpaceIcons extends Icon {
    SpaceIcons(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        if (id.endsWith("_data_chip")) chip(id.substring(0, id.length() - 10));
        else if (id.startsWith("rocket_drive_")) engine(Integer.parseInt(id.substring(13)));
        else switch (id) {
            case "debris_deflector" -> deflector();
            case "thermal_radiation_shield" -> thermal();
            case "optical_data_stick" -> stick();
            default -> { return false; }
        }
        return true;
    }

    private enum Target {
        PLANET(0x566b89), MOON(0xcad0d5), MARS(0xdb643d), MERCURY(0xae8173), VENUS(0xf2c376),
        CERES(0x817f94), GANYMEDE(0xa68b73), IO(0xf6bc39), ENCELADUS(0xb5efff),
        TITAN(0xf3ae57), SATURN_RING(0xffdb99), PLUTO(0xd0917e), BARNARDA_C(0x36b39d),
        GLACIO(0x579dd8), SOLAR_SURFACE(0xff8129);

        final int color;

        Target(int color) {
            this.color = color;
        }
    }

    private void chip(String name) {
        var body = Target.valueOf(name.toUpperCase(java.util.Locale.ROOT));
        int c = body.color;
        for (int x = 5; x <= 24; x += 4) plate(GOLD, x, 23, 4, 8);
        poly(INK, 3, 2, 22, 2, 29, 9, 29, 27, 3, 27);
        poly(STEEL, 4, 3, 21, 3, 28, 10, 28, 25, 4, 25);
        box(DARK, 6, 4, 16, 2);
        box(INK, 5, 6, 22, 17);
        box(LIGHT, 5, 3, 10, 1);
        for (int i = 0; i < 4; i++) {
            box((body.ordinal() & 1 << i) != 0 ? c : SLATE, 6, 7 + 4 * i, 2, 2);
        }
        if (body == Target.PLANET) {
            disc(STEEL, 17, 14, 8);
            disc(DARK, 17, 14, 6);
            box(ICE, 13, 13, 8, 2);
            box(ICE, 16, 10, 2, 8);
            return;
        }
        if (body == Target.SOLAR_SURFACE) {
            spark(GOLD, 17, 14, 10);
            diamond(RED, 17, 14, 9, 9);
        }
        disc(lo(c), 17, 14, 8);
        disc(c, 16, 13, 7);
        box(hi(c), 13, 8, 6, 2);
        switch (body) {
            case MOON -> {
                disc(SLATE, 14, 13, 3);
                disc(STEEL, 19, 17, 2);
                box(LIGHT, 19, 10, 2, 2);
            }
            case MARS -> {
                box(FOG, 14, 6, 5, 2);
                stroke(0x8a3a32, 11, 12, 21, 15, 3);
                box(0xff9c61, 14, 16, 5, 2);
            }
            case MERCURY -> {
                for (int i = 0; i < 3; i++) {
                    int x = 13 + 3 * i, y = 10 + 3 * i;
                    disc(lo(c), x, y, 2);
                    box(hi(c), x - 1, y - 2, 2, 1);
                }
            }
            case VENUS -> {
                stroke(FOG, 10, 14, 19, 9, 3);
                stroke(COPPER, 14, 18, 23, 13, 2);
            }
            case CERES -> {
                disc(SLATE, 17, 13, 5);
                spark(LIGHT, 18, 13, 3);
                box(ICE, 12, 17, 3, 2);
            }
            case GANYMEDE -> {
                poly(hi(c), 10, 12, 16, 10, 21, 12, 16, 17);
                line(DARK, 14, 9, 19, 19);
                box(lo(c), 10, 15, 4, 3);
            }
            case IO -> {
                disc(COPPER, 15, 14, 5);
                disc(0x733631, 15, 14, 3);
                box(RED, 20, 9, 2, 3);
            }
            case ENCELADUS -> {
                for (int i = 0; i < 3; i++) line(0x3a9eb6, 11 + 4 * i, 16, 15 + 4 * i, 11);
                box(LIGHT, 14, 8, 6, 3);
            }
            case TITAN -> {
                box(0xc87a3d, 10, 11, 13, 3);
                box(FOG, 11, 14, 13, 2);
                box(0x74c1c6, 13, 18, 8, 2);
            }
            case SATURN_RING -> {
                stroke(INK, 8, 18, 26, 11, 5);
                stroke(GOLD, 8, 18, 26, 11, 3);
                line(FOG, 8, 18, 26, 11);
            }
            case PLUTO -> {
                disc(FOG, 14, 13, 3);
                disc(FOG, 20, 13, 3);
                poly(FOG, 11, 13, 23, 13, 17, 19);
            }
            case BARNARDA_C -> {
                poly(GREEN, 11, 11, 19, 7, 17, 13, 12, 17);
                disc(PINK, 14, 11, 3);
                disc(PURPLE, 20, 16, 3);
                box(GOLD, 16, 13, 3, 3);
            }
            case GLACIO -> {
                poly(ICE, 9, 14, 13, 9, 17, 13, 21, 9, 23, 14, 14, 18);
                box(LIGHT, 14, 7, 6, 3);
            }
            case SOLAR_SURFACE -> {
                disc(GOLD, 16, 13, 6);
                spark(LIGHT, 15, 12, 4);
                box(RED, 18, 14, 3, 2);
            }
            case PLANET -> throw new AssertionError();
        }
    }

    private static final int FOG = 0xffebc3;

    private void engine(int n) {
        int c = voltage(n + 2);
        int metal = blend(STEEL, c, .33);
        // Encased exhaust bells, then clustered verniers at the higher stages.
        if (n > 4) for (int x : new int[]{2, 22}) {
            plate(SLATE, x + 1, 7, 6, 16);
            plate(c, x, 19, 8, 7);
            box(DARK, x + 1, 24, 6, 2);
        }
        int w = 8 + (n - 1) % 4;
        poly(INK, 11, 14, 21, 14, 16 + w, 29, 16 - w, 29);
        poly(metal, 12, 15, 20, 15, 15 + w, 27, 17 - w, 27);
        stroke(ICE, 13, 16, 20 - w, 26, 2);
        stroke(lo(metal), 18, 15, 13 + w, 27, 3);
        plate(DARK, 15 - w, 25, 2 * w + 2, 6);
        box(c, 17 - w, 27, 2 * w - 2, 2);
        for (int x : new int[]{5, 22}) plate(COPPER, x, 5, 5, 12);
        plate(metal, 8, 3, 16, 17);
        plate(DARK, 6, 2, 20, 6);
        box(c, 8, 4, 16, 2);
        box(INK, 10, 8, 12, 9);
        for (int i = 0; i < n; i++) box(hi(c), 11 + i % 4 * 3, 10 + i / 4 * 3, 2, 2);
        plate(c, 7, 16, 18, 5);
    }

    private void deflector() {
        poly(INK, 2, 17, 8, 22, 15, 21, 22, 16, 28, 6, 29, 17, 23, 25, 14, 29, 6, 26);
        poly(STEEL, 4, 20, 10, 23, 19, 21, 28, 10, 26, 18, 21, 24, 13, 27, 7, 25);
        stroke(CYAN, 5, 17, 14, 19, 3);
        stroke(CYAN, 14, 19, 22, 13, 3);
        stroke(CYAN, 22, 13, 25, 5, 3);
        ball(COPPER, 8, 7, 5);
        ball(ICE, 17, 8, 3);
        spark(LIGHT, 11, 16, 4);
    }

    private void thermal() {
        for (int i = 0; i < 3; i++) {
            int x = i * 2, y = 8 - i * 3;
            poly(INK, x + 1, y + 4, x + 12, y, x + 24, y + 4, x + 19, y + 17, x + 12, y + 22, x + 5, y + 17);
            poly(i == 2 ? GOLD : STEEL, x + 3, y + 5, x + 12, y + 2, x + 22, y + 5,
                    x + 18, y + 16, x + 12, y + 20, x + 6, y + 16);
        }
        disc(RED, 16, 12, 6);
        disc(COPPER, 16, 12, 4);
        spark(FOG, 16, 12, 4);
    }

    private void stick() {
        plate(STEEL, 7, 4, 18, 26);
        plate(DARK, 6, 4, 20, 20);
        plate(ICE, 10, 1, 12, 8);
        for (int x : new int[]{12, 17}) box(SLATE, x, 3, 3, 3);
        for (int x : new int[]{10, 20}) box(CYAN, x, 11, 2, 10);
        diamond(BLUE, 16, 16, 6, 8);
        diamond(CYAN, 16, 16, 4, 6);
        spark(LIGHT, 16, 16, 3);
        box(INK, 11, 25, 10, 3);
    }
}
