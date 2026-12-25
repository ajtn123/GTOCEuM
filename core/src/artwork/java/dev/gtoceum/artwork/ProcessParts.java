// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;

import static dev.gtoceum.artwork.Artwork.hue;

/** Energy storage, process vessels and laboratory parts. Keep the gauges above the item charge bar. */
final class ProcessParts extends Icon {
    ProcessParts(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        switch (id) {
            case "really_max_battery" -> battery(1);
            case "transcendent_max_battery" -> battery(2);
            case "extremely_max_battery" -> battery(3);
            case "insanely_max_battery" -> battery(4);
            case "mega_max_battery" -> battery(5);
            case "create_ultimate_battery" -> ultimate();
            case "manifold_oscillatory_power_cell" -> oscillator();
            case "coolant_cell_10k" -> coolant(1, false);
            case "coolant_cell_30k" -> coolant(3, false);
            case "coolant_cell_60k" -> coolant(6, false);
            case "space_coolant_cell_10k" -> coolant(1, true);
            case "space_coolant_cell_30k" -> coolant(3, true);
            case "space_coolant_cell_60k" -> coolant(6, true);
            case "plasma_containment_cell" -> containment(STEEL, 0);
            case "rhenium_plasma_containment_cell" -> containment(PINK, 1);
            case "actinium_superhydride_plasma_containment_cell" -> containment(GREEN, 2);
            case "neutron_plasma_containment_cell" -> containment(ICE, 3);
            case "crystal_matrix_plasma_containment_cell" -> containment(CYAN, 4);
            case "awakened_draconium_plasma_containment_cell" -> containment(0xff8236, 5);
            case "extremely_durable_plasma_cell" -> armored(false);
            case "dense_neutron_plasma_cell" -> armored(true);
            case "tungsten_carbide_reactor_fuel_rod" -> fuel(0);
            case "neutronium_antimatter_fuel_rod" -> fuel(1);
            case "infinity_antimatter_fuel_rod" -> fuel(2);
            case "biological_cells" -> cells(0);
            case "dragon_cells" -> cells(1);
            case "dragon_stem_cells" -> cells(2);
            case "bio_cardiomyocyte_cluster" -> tissue(0);
            case "mutant_cardiomyocyte_cluster" -> tissue(1);
            case "dragon_cardiomyocyte_cluster" -> tissue(2);
            case "dimension_data" -> dimension();
            case "conversion_simulate_card" -> conversion();
            case "high_purity_single_crystal_silicon" -> crystal(false);
            case "germanium_doped_single_crystal_silicon" -> crystal(true);
            case "high_purity_silica_tube" -> silica();
            case "microfocus_x_ray_tube" -> xray();
            case "raw_vacuum_tube" -> vacuum();
            case "nanotube_spool" -> spool();
            case "non_linear_optical_lens" -> lens();
            default -> { return false; }
        }
        return true;
    }

    private void contacts() {
        plate(ICE, 8, 2, 6, 6);
        plate(GOLD, 18, 2, 6, 6);
        box(LIGHT, 10, 2, 3, 2);
        box(LIGHT, 19, 2, 2, 2);
    }

    private void bolt(int color) {
        poly(INK, 14, 8, 22, 8, 18, 14, 23, 14, 11, 23, 13, 17, 9, 17);
        poly(color, 15, 9, 20, 9, 16, 15, 21, 15, 13, 21, 15, 16, 11, 16);
        line(LIGHT, 15, 10, 12, 15);
    }

    private void battery(int grade) {
        int c = voltage(tier("uev") + grade - 1);
        int rim = grade == 5 ? GOLD : grade >= 3 ? ICE : STEEL;
        contacts();
        plate(rim, 5, 6, 22, 23);
        plate(c, 6, 6, 20, 18);
        box(lo(c), 9, 9, 14, 13);
        for (int i = 0; i < grade - 1; i++) {
            int y = 8 + (4 - grade) + i * 4;
            for (int x : new int[]{2, 24}) {
                plate(rim, x, y, 6, 5);
                box(c, x + 1, y + 1, 4, 2);
            }
        }
        bolt(grade == 5 ? GOLD : LIGHT);
        box(INK, 6, 22, 20, 6);
        for (int i = 0; i < 5; i++) {
            int x = 6 + 4 * i;
            box(i < grade ? c : SLATE, x, 23, 3, 4);
            if (i < grade) box(hi(c), x, 23, 3, 2);
        }
    }

    private void ultimate() {
        contacts();
        diamond(INK, 16, 17, 15, 14);
        diamond(PURPLE, 16, 17, 14, 13);
        plate(GOLD, 5, 6, 22, 22);
        plate(INK, 7, 8, 18, 18);
        for (int i = 0; i < 8; i++) {
            int c = hue(i / 8.0, .64, 1);
            box(c, 4, 8 + 2 * i, 4, 2);
            box(c, 24, 22 - 2 * i, 4, 2);
        }
        diamond(0x6851d0, 16, 16, 8, 9);
        bolt(GOLD);
        spark(CYAN, 6, 8, 4);
        spark(PINK, 25, 23, 4);
    }

    private void oscillator() {
        for (int x : new int[]{3, 23}) plate(COPPER, x, 9, 6, 14);
        disc(INK, 16, 16, 14);
        disc(COPPER, 16, 16, 13);
        disc(GOLD, 15, 15, 11);
        disc(DARK, 16, 16, 10);
        for (int i = 0; i < 4; i++) {
            box(INK, 9 + 4 * i, 4, 2, 4);
            box(INK, 9 + 4 * i, 24, 2, 4);
        }
        line(TEAL, 5, 16, 27, 16);
        stroke(CYAN, 6, 16, 11, 11, 3);
        stroke(CYAN, 11, 11, 21, 21, 3);
        stroke(CYAN, 21, 21, 26, 16, 3);
        box(LIGHT, 10, 10, 3, 2);
        box(LIGHT, 20, 20, 3, 2);
    }

    // A 30k cell contains three 10k cells. The 60k unit joins two of these banks.
    private void coolant(int chambers, boolean space) {
        int columns = Math.min(chambers, 3), rows = chambers / columns;
        int width = columns == 1 ? 12 : 7;
        int left = (32 - columns * width) / 2;
        int rim = space ? 0x6a7291 : ICE, collar = space ? GOLD : STEEL;
        plate(collar, left + 2, 2, width * columns - 4, 6);
        plate(rim, left - 2, 5, width * columns + 4, 24);
        for (int i = 0; i < columns; i++) for (int j = 0; j < rows; j++) {
            int x = left + i * width, y = 8 + j * 9, h = rows == 2 ? 8 : 17;
            box(INK, x, y, width, h);
            box(0x3842b5, x + 1, y + 1, width - 2, h - 2);
            box(0x4b59ff, x + 1, y + 2, width - 3, h - 4);
            box(CYAN, x + 1, y + 1, width - 2, 2);
            box(ICE, x + 1, y + 2, 2, h - 4);
            box(LIGHT, x + 1, y + 2, 2, 2);
        }
        for (int y : new int[]{5, 25}) {
            box(INK, left - 3, y, columns * width + 6, 4);
            box(collar, left - 2, y + 1, columns * width + 4, 2);
            box(hi(collar), left, y + 1, columns * width, 1);
        }
        if (space) {
            for (int x : new int[]{left - 4, left + columns * width}) {
                plate(rim, x, 10, 5, 13);
                for (int y = 11; y <= 20; y += 4) box(CYAN, x + 1, y, 3, 2);
            }
            spark(LIGHT, left + columns * width - 1, 6, 4);
        }
    }

    private void containment(int c, int fill) {
        plate(STEEL, 11, 1, 10, 6);
        plate(DARK, 5, 6, 22, 20);
        for (int y : new int[]{4, 23}) {
            plate(ICE, 4, y, 24, 6);
            box(lo(c), 8, y + 2, 16, 2);
            box(c, 10, y + 2, 12, 2);
        }
        for (int x : new int[]{6, 23}) {
            box(c, x, 11, 3, 11);
            box(hi(c), x, 11, 1, 10);
        }
        disc(INK, 16, 16, 9);
        disc(fill == 0 ? DARK : lo(c), 16, 16, 7);
        switch (fill) {
            case 0 -> {
                line(STEEL, 11, 16, 20, 16);
                box(ICE, 11, 12, 2, 2);
            }
            case 1 -> {
                stroke(c, 11, 19, 16, 13, 4);
                stroke(c, 16, 19, 21, 13, 4);
                line(LIGHT, 11, 18, 15, 13);
                line(LIGHT, 16, 18, 20, 13);
            }
            case 2 -> {
                ball(c, 16, 13, 4);
                ball(c, 13, 19, 4);
                ball(c, 19, 19, 4);
            }
            case 3 -> {
                disc(0x487ada, 16, 16, 6);
                spark(c, 16, 16, 8);
                disc(LIGHT, 16, 16, 3);
            }
            case 4 -> {
                diamond(c, 16, 16, 7, 8);
                diamond(hi(c), 15, 15, 4, 5);
                poly(TEAL, 16, 11, 20, 16, 16, 21);
            }
            case 5 -> {
                poly(c, 10, 19, 11, 13, 14, 16, 17, 8, 19, 15, 22, 13, 21, 20, 16, 23);
                diamond(GOLD, 16, 18, 4, 5);
                diamond(LIGHT, 16, 19, 2, 3);
            }
        }
    }

    private void armored(boolean full) {
        plate(0x6e568d, 5, 3, 22, 26);
        plate(STEEL, 8, 1, 16, 6);
        plate(STEEL, 8, 25, 16, 6);
        for (int x : new int[]{2, 24}) {
            plate(ICE, x, 7, 6, 18);
            for (int y : new int[]{9, 14, 19}) box(GOLD, x + 1, y, 4, 3);
        }
        disc(INK, 16, 16, 10);
        disc(full ? BLUE : SLATE, 16, 16, 8);
        disc(DARK, 16, 16, 6);
        if (full) {
            spark(CYAN, 16, 16, 8);
            spark(LIGHT, 12, 13, 2);
            disc(LIGHT, 16, 16, 4);
        } else {
            for (int x : new int[]{11, 15, 19}) box(STEEL, x, 14, 2, 5);
        }
    }

    private void fuel(int grade) {
        int c = grade == 0 ? 0x4d596d : grade == 1 ? ICE : PURPLE;
        stroke(INK, 7, 25, 25, 7, 11);
        stroke(lo(c), 7, 25, 25, 7, 9);
        stroke(c, 7, 24, 24, 7, 6);
        for (int i = 7; i <= 24; i++) {
            int rgb = grade == 2 ? hue((i - 7) / 18.0, .76, .95) : c;
            stroke(rgb, i - 2, 30 - i, i + 2, 34 - i, 3);
        }
        stroke(hi(c), 6, 22, 22, 6, 2);
        if (grade == 0) {
            stroke(INK, 11, 22, 22, 11, 3);
            line(STEEL, 11, 23, 22, 12);
        }
        for (int x : new int[]{8, 24}) {
            stroke(INK, x - 4, 28 - x, x + 4, 36 - x, 5);
            stroke(grade == 2 ? GOLD : STEEL, x - 4, 28 - x, x + 4, 36 - x, 3);
            line(LIGHT, x - 4, 27 - x, x + 4, 35 - x);
        }
        if (grade == 0) stroke(INK, 5, 25, 7, 27, 3);
        else if (grade == 1) {
            stroke(DARK, 13, 13, 19, 19, 4);
            stroke(BLUE, 13, 13, 19, 19, 2);
        } else spark(LIGHT, 16, 15, 4);
    }

    private void cells(int type) {
        int c = switch (type) {
            case 0 -> GREEN;
            case 1 -> PURPLE;
            default -> GOLD;
        };
        if (type == 1) {
            poly(INK, 4, 17, 1, 5, 12, 12, 20, 11, 29, 2, 26, 19);
            poly(PINK, 5, 15, 4, 9, 12, 14, 21, 12, 26, 7, 24, 18);
        }
        ball(c, 10, 13, 8);
        ball(c, 20, 21, 9);
        if (type == 2) {
            ball(c, 23, 7, 5);
            ball(PURPLE, 24, 8, 3);
            ball(c, 7, 24, 5);
        } else {
            ball(c, 21, 10, 7);
            ball(c, 9, 24, 6);
        }
        int nucleus = type == 0 ? TEAL : type == 1 ? 0xb42da5 : PURPLE;
        ball(nucleus, 11, 14, 4);
        ball(nucleus, 21, 22, 5);
        if (type == 1) {
            diamond(GOLD, 20, 9, 3, 5);
            diamond(INK, 20, 9, 1, 3);
        } else if (type == 2) spark(LIGHT, 11, 8, 4);
        else {
            disc(TEAL, 8, 25, 2);
            disc(TEAL, 22, 11, 3);
        }
    }

    private void tissue(int type) {
        int c = type == 0 ? 0xef4a67 : type == 1 ? 0x59c979 : 0xbf56e9;
        if (type == 1) {
            for (int x : new int[]{5, 15, 25}) {
                stroke(INK, x, 4, 16, 14, 4);
                stroke(LIME, x, 4, 16, 14, 2);
                ball(LIME, x, 4, 3);
            }
        } else if (type == 2) {
            poly(INK, 2, 1, 12, 7, 20, 7, 30, 1, 26, 21, 6, 21);
            poly(GOLD, 4, 4, 12, 10, 20, 10, 28, 4, 24, 15, 8, 15);
        }
        // Bundles of striated muscle with a common pulse trace across the face.
        for (int i = 0; i < 5; i++) {
            int x = 6 + i * 5, y = i == 2 ? 11 : (i & 1) == 0 ? 10 : 7;
            int end = 27 - Math.abs(2 - i) * 4;
            stroke(INK, x, y, x - 1, end, 7);
            stroke(lo(c), x, y, x - 1, end, 5);
            stroke(c, x, y, x - 1, end - 1, 3);
            for (int j = y; j < end; j += 4) box(hi(c), x - 2, j, 3, 1);
        }
        int[] wave = {3, 17, 10, 17, 14, 11, 17, 21, 20, 16, 28, 16};
        for (int w : new int[]{4, 2}) for (int k = 0; k < wave.length - 2; k += 2)
            stroke(w == 4 ? INK : LIGHT, wave[k], wave[k + 1], wave[k + 2], wave[k + 3], w);
    }

    private void conversion() {
        poly(INK, 3, 3, 22, 3, 29, 10, 29, 29, 3, 29);
        poly(0x7748a5, 5, 5, 21, 5, 27, 11, 27, 27, 5, 27);
        for (int i = 0; i < 5; i++) box(GOLD, 6 + i * 4, 24, 3, 4);
        box(DARK, 6, 7, 16, 15);
        box(DARK, 22, 11, 4, 11);
        box(LIME, 8, 10, 10, 3);
        poly(LIME, 16, 7, 23, 11, 16, 16);
        box(hi(PURPLE), 14, 16, 10, 3);
        poly(hi(PURPLE), 16, 13, 9, 18, 16, 22);
    }

    private void dimension() {
        plate(STEEL, 5, 2, 22, 28);
        plate(DARK, 6, 3, 20, 20);
        for (int x = 9; x < 24; x += 4) box(GOLD, x, 24, 2, 5);
        oval(TEAL, 9, 5, 14, 16);
        oval(CYAN, 10, 5, 12, 15);
        oval(INK, 12, 7, 8, 12);
        diamond(PURPLE, 16, 13, 4, 6);
        spark(LIGHT, 16, 13, 2);
        spark(CYAN, 23, 8, 3);
    }

    // A crystal pulled from the melt, with its seed stem and a polished cutting face.
    private void crystal(boolean doped) {
        int c = doped ? 0x8267bb : 0x90bcd9;
        stroke(INK, 20, 12, 27, 5, 7);
        stroke(ICE, 20, 12, 27, 5, 4);
        poly(INK, 2, 17, 16, 3, 22, 3, 29, 10, 29, 16, 15, 30, 7, 30, 2, 25);
        poly(lo(c), 3, 18, 17, 4, 22, 4, 28, 10, 28, 16, 15, 29, 7, 29, 3, 25);
        poly(c, 3, 18, 17, 4, 22, 4, 25, 9, 11, 23);
        stroke(hi(c), 5, 18, 18, 5, 3);
        if (doped) {
            for (int x : new int[]{12, 16}) {
                stroke(INK, x, 22 - x, x + 10, 32 - x, 3);
                line(GOLD, x, 22 - x, x + 10, 32 - x);
            }
        } else spark(LIGHT, 20, 8, 4);
        disc(INK, 10, 22, 8);
        disc(hi(c), 10, 22, 7);
        disc(lo(c), 10, 22, 5);
        stroke(c, 7, 24, 12, 19, 3);
        line(LIGHT, 7, 23, 11, 19);
    }

    private void silica() {
        stroke(INK, 8, 24, 24, 8, 13);
        stroke(ICE, 8, 24, 24, 8, 11);
        stroke(0x547794, 10, 25, 25, 10, 6);
        stroke(CYAN, 11, 25, 25, 11, 2);
        stroke(LIGHT, 6, 21, 21, 6, 3);
        for (int i : new int[]{24, 8}) {
            disc(INK, i, 32 - i, 7);
            disc(ICE, i, 32 - i, 6);
            disc(i == 8 ? INK : STEEL, i, 32 - i, 4);
            box(LIGHT, i - 4, 28 - i, 3, 2);
        }
    }

    private void vacuum() {
        for (int x : new int[]{10, 16, 22}) {
            box(INK, x - 2, 21, 4, 10);
            box(COPPER, x - 1, 22, 2, 8);
        }
        box(INK, 14, 1, 4, 7);
        box(ICE, 15, 2, 2, 5);
        disc(INK, 16, 12, 10);
        plate(ICE, 6, 10, 20, 14);
        disc(ICE, 16, 12, 9);
        disc(0x396580, 16, 12, 7);
        box(0x396580, 9, 12, 14, 9);
        for (int x : new int[]{11, 19}) box(STEEL, x, 12, 2, 10);
        for (int i = 0; i < 3; i++) line(COPPER, 11, 12 + i * 3, 20, 10 + i * 3);
        box(LIGHT, 10, 8, 2, 5);
        box(LIGHT, 12, 6, 4, 2);
        plate(STEEL, 5, 20, 22, 6);
    }

    private void xray() {
        plate(COPPER, 2, 10, 28, 11);
        disc(INK, 17, 15, 12);
        disc(ICE, 17, 15, 10);
        disc(0x4b456e, 17, 15, 8);
        plate(STEEL, 1, 11, 11, 8);
        plate(COPPER, 22, 8, 6, 14);
        stroke(GOLD, 18, 11, 22, 18, 3);
        stroke(PINK, 10, 15, 19, 15, 3);
        line(LIGHT, 10, 15, 19, 15);
        for (int x : new int[]{11, 16, 21}) stroke(CYAN, 18, 17, x, 29, 2);
        spark(LIGHT, 19, 15, 4);
    }

    private void spool() {
        plate(STEEL, 5, 3, 22, 6);
        plate(STEEL, 5, 22, 22, 6);
        plate(DARK, 8, 7, 16, 17);
        for (int y = 8; y < 23; y += 3) {
            line(INK, 9, y + 2, 22, y);
            line(0x648ba4, 10, y + 1, 20, y);
            box(ICE, 11, y + 1, 3, 1);
        }
        box(INK, 11, 4, 10, 2);
        stroke(INK, 18, 19, 29, 17, 3);
        stroke(INK, 29, 17, 29, 27, 3);
        line(STEEL, 20, 18, 29, 16);
        line(STEEL, 29, 17, 29, 26);
    }

    private void lens() {
        oval(INK, 7, 2, 18, 28);
        oval(0x3d439a, 8, 3, 16, 26);
        oval(CYAN, 8, 4, 12, 23);
        oval(TEAL, 10, 6, 9, 20);
        oval(BLUE, 11, 9, 8, 16);
        stroke(LIGHT, 10, 12, 14, 6, 2);
        stroke(GOLD, 3, 16, 16, 16, 4);
        stroke(PINK, 16, 16, 29, 8, 3);
        stroke(CYAN, 16, 16, 29, 24, 3);
        spark(LIGHT, 16, 16, 4);
    }
}
