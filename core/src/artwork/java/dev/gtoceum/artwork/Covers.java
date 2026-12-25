// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;

import static dev.gtoceum.artwork.Artwork.blend;

/** The socket, colour and markings stay with the cover when it moves from inventory to the machine. */
final class Covers extends Icon {
    Covers(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        if (id.endsWith("_wireless_energy_receive_cover") || id.endsWith("_power_amplifiers")
                || id.equals("wireless_charger_cover") || id.equals("steam_pump")) {
            draw(id, false);
            return true;
        }
        return false;
    }

    void mounted(String id) {
        draw(id, true);
    }

    private void draw(String id, boolean mounted) {
        int n = id.endsWith("_wireless_energy_receive_cover") || id.endsWith("_power_amplifiers")
                ? tier(id.substring(0, id.indexOf('_'))) : 0;
        int c = n == 0 ? STEEL : voltage(n);
        if (mounted) {
            plate(SLATE, 0, 0, 32, 32);
            plate(blend(STEEL, c, .38), 2, 2, 28, 28);
            for (int x : new int[]{3, 28}) for (int y : new int[]{3, 28}) rivet(x, y);
        } else {
            for (int x : new int[]{6, 13, 20}) plate(COPPER, x, 20, 6, 11);
            plate(DARK, 2, 4, 28, 23);
            plate(c, 3, 2, 26, 24);
        }
        plate(DARK, 5, 4, 22, 20);
        box(INK, 7, 6, 18, 16);
        if (id.endsWith("_wireless_energy_receive_cover")) receiver(c, id.contains("_4a_"));
        else if (id.endsWith("_power_amplifiers")) amplifier(c);
        else switch (id) {
            case "wireless_charger_cover" -> charger();
            case "steam_pump", "steam_pump_inverted" -> pump(id.endsWith("_inverted"));
            case "heat_detector_cover" -> thermometer();
            case "air_vent" -> {
                for (int y = 7; y <= 19; y += 4) {
                    box(SLATE, 7, y, 18, 3);
                    box(ICE, 8, y, 16, 1);
                    box(DARK, 10, y + 2, 12, 1);
                }
            }
            case "heat_interface" -> {
                for (int x = 8; x <= 20; x += 6) {
                    stroke(RED, x + 2, 19, x, 15, 3);
                    stroke(COPPER, x, 15, x + 3, 11, 3);
                    stroke(GOLD, x + 3, 11, x + 1, 7, 3);
                }
            }
            default -> throw new IllegalArgumentException(id);
        }
        if (n > 0) gauge(7, mounted ? 29 : 26, n, c);
        else {
            box(INK, 9, 22, 14, 3);
            box(id.contains("heat") ? GOLD : CYAN, 10, 23, 8, 2);
            box(ICE, 20, 23, 2, 2);
        }
    }

    private void receiver(int c, boolean quad) {
        int edge = blend(c, LIGHT, .34);
        for (int x : new int[]{8, 22}) {
            box(c, x, 7, 2, 8);
            box(LIGHT, x, 7, 2, 2);
        }
        if (quad) {
            box(CYAN, 14, 6, 4, 5);
            poly(CYAN, 11, 10, 21, 10, 16, 15);
            for (int i = 0; i < 4; i++) {
                box(c, 9 + 4 * i, 16, 3, 3);
                box(LIGHT, 9 + 4 * i, 16, 2, 1);
            }
        } else {
            box(edge, 13, 6, 6, 6);
            poly(edge, 9, 11, 23, 11, 16, 17);
            box(LIGHT, 13, 6, 2, 5);
            box(CYAN, 10, 18, 12, 2);
        }
    }

    private void amplifier(int c) {
        for (int x = 9; x <= 21; x += 4) {
            int h = 6 + (x - 9) / 2;
            box(COPPER, x, 19 - h, 3, h);
            box(GOLD, x, 19 - h, 2, 2);
        }
        stroke(INK, 9, 15, 20, 8, 5);
        stroke(c, 9, 15, 20, 8, 3);
        poly(hi(c), 15, 6, 24, 6, 22, 13);
    }

    private void charger() {
        for (int d = 0; d < 3; d++) {
            disc(d == 0 ? STEEL : TEAL, 16, 14, 10 - d * 3);
            disc(INK, 16, 14, 8 - d * 3);
        }
        poly(GOLD, 17, 5, 10, 15, 15, 15, 14, 23, 23, 11, 18, 11, 21, 5);
        box(LIGHT, 16, 10, 2, 3);
    }

    private void pump(boolean input) {
        plate(COPPER, 6, 9, 20, 11);
        disc(INK, 16, 14, 10);
        disc(GOLD, 16, 14, 9);
        disc(DARK, 16, 14, 7);
        int color = input ? CYAN : 0xffb25e;
        box(color, 11, 12, 10, 4);
        if (input) poly(color, 10, 14, 17, 8, 17, 20);
        else poly(color, 22, 14, 15, 8, 15, 20);
    }

    private void thermometer() {
        plate(ICE, 10, 5, 7, 15);
        disc(INK, 13, 18, 6);
        disc(ICE, 13, 18, 5);
        disc(RED, 13, 18, 3);
        box(RED, 12, 10, 3, 9);
        for (int y = 7; y < 19; y += 4) box(y == 7 ? GOLD : ICE, 19, y, 5, 2);
    }
}
