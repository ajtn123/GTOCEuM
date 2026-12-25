// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;
import java.util.List;

/** The face, voltage, current and luminous direction are separate sprites shared across all power hatches. */
final class PowerFaces extends Icon {
    private static final List<Integer> AMPS = List.of(
            2, 4, 16, 64, 256, 1024, 4096, 16384, 65536, 262144, 1048576, 4194304, 16777216);

    PowerFaces(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        if (id.startsWith("tier/")) {
            voltageStrip(tier(id.substring(5)));
            return true;
        }
        if (id.startsWith("amps/") && id.endsWith("a")) {
            rating(Integer.parseInt(id.substring(5, id.length() - 1)));
            return true;
        }
        boolean lights = id.startsWith("signal/");
        String port = lights ? id.substring(7) : id;
        boolean inlet;
        switch (port) {
            case "me_input", "laser_target", "wireless_energy_interface" -> inlet = true;
            case "me_output", "laser_source", "me_eu_output", "wireless_energy_interface_hatch" -> inlet = false;
            default -> { return false; }
        }
        if (!lights) socket(port);
        signal(port, inlet);
        return true;
    }

    /** ULV to MAX, in banks of five. A white key on the left marks the start of each bank. */
    private void voltageStrip(int tier) {
        int color = voltage(tier);
        box(INK, 4, 1, 24, 8);
        box(SLATE, 5, 1, 22, 1);
        box(STEEL, 6, 1, 20, 1);
        for (int i = 0; i < 5; i++) {
            int x = 6 + 4 * i;
            box(DARK, x, 2, 3, 6);
            int height = (tier + 5 - i) / 5;
            if (height == 0) continue;
            box(color, x, 8 - 2 * height, 3, 2 * height);
            box(hi(color), x, 8 - 2 * height, 3, 1);
        }
        box(LIGHT, 4, 6 - 2 * (tier / 5), 2, 2);
    }

    /** The label is exact. The stepped strip below it remains readable when a digit is less than a pixel wide. */
    private void rating(int amps) {
        int index = AMPS.indexOf(amps);
        if (index < 0) throw new IllegalArgumentException("Unknown current " + amps);
        String text = amps >= 1048576 ? amps / 1048576 + "MiA" : amps >= 1024 ? amps / 1024 + "KiA" : amps + "A";
        box(INK, 2, 20, 28, 11);
        box(0x202e3b, 3, 21, 26, 5);
        int start = 16 - 2 * text.length();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int glyph = switch (c) {
                case '0' -> 075557;
                case '1' -> 026227;
                case '2' -> 071747;
                case '4' -> 055711;
                case '5' -> 074717;
                case '6' -> 074757;
                case 'A' -> 025755;
                case 'K' -> 055655;
                case 'M' -> 057755;
                case 'i' -> 020222;
                default -> throw new IllegalArgumentException("No ammeter glyph for " + c);
            };
            for (int y = 0; y < 5; y++) for (int x = 0; x < 3; x++) {
                if ((glyph & (1 << (14 - 3 * y - x))) != 0)
                    box(Character.isDigit(c) ? LIGHT : GOLD, start + 4 * i + x, 21 + y, 1, 1);
            }
        }
        for (int i = 0; i < AMPS.size(); i++) {
            int x = 3 + 2 * i;
            box(i <= index ? (i / 4 % 2 == 0 ? CYAN : GREEN) : SLATE, x, 28, 2, 2);
            if (i == index) box(LIGHT, x, 27, 2, 3);
        }
    }

    private void socket(String id) {
        boolean laser = id.startsWith("laser_");
        boolean adapter = id.equals("wireless_energy_interface_hatch");
        boolean cable = id.equals("me_eu_output") || id.equals("wireless_energy_interface");
        int metal = laser ? 0x815361 : adapter ? 0x92703c : cable ? 0x527884 : 0x655b89;
        plate(metal, 2, 3, 28, 26);
        box(DARK, 3, 8, 26, 12);
        box(INK, 4, 9, 24, 10);
        for (int x : new int[]{3, 28}) rivet(x, 5);
        if (laser) {
            // Focusing rings and parallel beam guides.
            for (int y : new int[]{10, 16}) box(COPPER, 5, y, 22, 2);
            disc(STEEL, 16, 14, 6);
            disc(INK, 16, 14, 5);
            disc(0x853848, 16, 14, 4);
        } else if (cable) {
            box(INK, 10, 9, 12, 11);
            for (int y : new int[]{9, 18}) for (int x : new int[]{11, 19}) box(COPPER, x, y, 2, 2);
        } else {
            // The ME node is a fluix lozenge with two bus taps.
            for (int y : new int[]{10, 16}) box(adapter ? GOLD : PURPLE, 10, y, 12, 2);
            diamond(adapter ? COPPER : PURPLE, 16, 14, 7, 6);
            diamond(INK, 16, 14, 5, 5);
            if (adapter) {
                for (int y : new int[]{9, 18}) box(GOLD, 13, y, 6, 2);
            }
        }
    }

    private void signal(String id, boolean inlet) {
        int color = inlet ? CYAN : 0xffa050;
        boolean laser = id.startsWith("laser_");
        boolean adapter = id.equals("wireless_energy_interface_hatch");
        boolean cable = id.equals("me_eu_output") || id.equals("wireless_energy_interface");
        // Arrows describe the GT front. On a multiblock the tips point into or out of the machine.
        for (int side : new int[]{-1, 1}) {
            int x = 16 + side * 9;
            int dx = side * (inlet ? -1 : 1);
            stroke(color, x - dx, 11, x + 2 * dx, 14, 2);
            stroke(color, x + 2 * dx, 14, x - dx, 17, 2);
        }
        if (laser) {
            disc(RED, 16, 14, 3);
            box(LIGHT, 15, 12, 2, 4);
            box(0xffc6b2, 14, 13, 4, 2);
        } else if (cable) {
            poly(0xffea78, 16, 10, 20, 10, 17, 13, 20, 13, 13, 19, 15, 15, 12, 15);
        } else if (adapter) {
            box(GOLD, 13, 13, 6, 2);
            box(LIGHT, 15, 11, 2, 6);
        } else {
            diamond(0xc09aff, 16, 14, 4, 4);
            box(LIGHT, 15, 13, 2, 2);
        }
    }
}
