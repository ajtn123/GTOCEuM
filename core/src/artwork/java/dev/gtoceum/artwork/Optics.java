// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;

/** Optical train, semiconductor stock and installed computing hardware. */
final class Optics extends Icon {
    Optics(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        switch (id) {
            case "red_halide_lamp" -> lamp(RED);
            case "green_halide_lamp" -> lamp(GREEN);
            case "blue_halide_lamp" -> lamp(BLUE);
            case "laser_diode" -> emitter(RED, 0);
            case "low_frequency_laser" -> emitter(RED, 1);
            case "medium_frequency_laser" -> emitter(GREEN, 2);
            case "high_frequency_laser" -> emitter(BLUE, 3);
            case "ultrashort_pulse_laser" -> emitter(PURPLE, 4);
            case "x_ray_laser" -> emitter(ICE, 5);
            case "electron_source" -> emitter(CYAN, 6);
            case "laser_gyroscope_mk1", "laser_gyroscope_mk2", "graviton_transducer" ->
                    gyro(id.endsWith("1") ? 1 : id.endsWith("2") ? 2 : 3);
            case "empty_laser_cooling_container" -> cooling(0);
            case "bose_einstein_cooling_container" -> cooling(1);
            case "laser_cooling_unit" -> cooling(2);
            case "cryogenic_interface" -> cooling(3);
            case "optical_slice" -> wafer(CYAN, 0);
            case "optical_wafer" -> wafer(CYAN, 1);
            case "exotic_wafer" -> wafer(PINK, 1);
            case "cosmic_ram_wafer" -> wafer(PURPLE, 2);
            case "optical_ram_wafer" -> wafer(CYAN, 2);
            case "exotic_ram_wafer" -> wafer(PINK, 2);
            case "simple_cosmic_soc_wafer" -> wafer(PURPLE, 3);
            case "highly_reflective_mirror" -> mirror(0);
            case "diffractor_grating_mirror" -> mirror(1);
            case "rotating_transparent_surface" -> mirror(2);
            case "x_ray_mirror_plate" -> mirror(3);
            case "lithography_mask", "grating_lithography_mask" -> mask(id.startsWith("grating"));
            case "solar_light_splitter" -> prism();
            case "scintillator" -> scintillator();
            case "highly_concurrent_intensive_optical_computing_channel", "x_ray_waveguide" ->
                    guide(id.startsWith("x_ray"));
            case "me_disk", "data_disc" -> disk(id.startsWith("me_"));
            case "inverter", "ballast" -> regulator(id.equals("ballast"));
            case "atomic_archives" -> memory(GOLD, 3);
            case "obsidian_matrix" -> memory(PURPLE, 1);
            case "neural_matrix" -> memory(PINK, 2);
            case "relativistic_spinorial_memory_system" -> memory(CYAN, 4);
            case "hui_circuit_1" -> processor(0xf1ab54, 3, 0);
            case "magneto_resonatic_circuit_zpm" -> processor(0x7ed6c2, 2, 0);
            case "optical_soc_containment_housing" -> processor(ICE, 1, 0);
            case "simple_optical_soc" -> processor(CYAN, 1, 1);
            case "simple_cosmic_soc" -> processor(PURPLE, 1, 1);
            case "wetware_soc" -> processor(GREEN, 1, 2);
            case "cosmic_processing_core" -> processor(PURPLE, 1, 3);
            case "exotic_processing_core" -> processor(PINK, 1, 3);
            case "cosmic_processing_unit_core" -> processor(PURPLE, 2, 3);
            case "suprachronal_mainframe_complex" -> processor(GOLD, 4, 2);
            case "closed_timelike_curve_computational_unit" -> processor(0xfb9458, 2, 1);
            case "closed_timelike_curve_computational_unit_container" -> processor(0xfb9458, 4, 0);
            case "closed_timelike_curve_guidance_unit" -> processor(0xfb9458, 2, 2);
            case "topological_manipulator_unit" -> processor(0xa6da6a, 3, 3);
            default -> { return false; }
        }
        return true;
    }

    private void lamp(int c) {
        plate(STEEL, 11, 20, 10, 10);
        for (int y = 23; y <= 27; y += 3) box(DARK, 10, y, 12, 2);
        plate(INK, 9, 13, 14, 10);
        disc(INK, 16, 12, 11);
        disc(hi(c), 16, 12, 10);
        disc(c, 16, 13, 9);
        disc(lo(c), 16, 14, 7);
        box(c, 13, 18, 6, 4);
        for (int x : new int[]{13, 17}) box(LIGHT, x, 11, 2, 8);
        box(LIGHT, 13, 11, 6, 2);
        stroke(LIGHT, 9, 10, 13, 6, 2);
    }

    private void emitter(int c, int grade) {
        // Distinct beam patterns make pulse, X-ray and particle sources legible in monochrome.
        int right = grade == 0 ? 17 : 22;
        for (int y = 11; y <= 21; y += 5) box(GOLD, 1, y, 7, 2);
        plate(ICE, 5, 7, right - 6, 18);
        plate(DARK, 7, 9, right - 10, 14);
        int n = grade == 0 ? 1 : Math.min(grade, 4);
        for (int i = 0; i < n; i++) {
            box(c, 8 + 3 * i, 11, 2, 10);
            box(hi(c), 8 + 3 * i, 11, 2, 2);
        }
        plate(STEEL, right - 4, 6, 5, 20);
        plate(lo(c), right, 11, 4, 10);
        if (grade == 0) {
            box(c, 20, 13, 5, 6);
            spark(LIGHT, 24, 15, 4);
        } else if (grade == 4 || grade == 6) {
            for (int x = 25; x < 31; x += 3) box(c, x, 15, 2, 2);
            if (grade == 6) {
                spark(c, 26, 11, 2);
                spark(c, 28, 20, 2);
            }
        } else {
            box(c, 25, 14, 6, 4);
            box(LIGHT, 25, 15, 6, 1);
            if (grade == 5) for (int y : new int[]{11, 20}) box(CYAN, 27, y, 4, 1);
        }
    }

    private void gyro(int n) {
        int c = n == 1 ? RED : n == 2 ? CYAN : PURPLE;
        disc(INK, 16, 16, 14);
        disc(STEEL, 16, 16, 13);
        disc(DARK, 16, 16, 11);
        for (int i = 0; i < n; i++) {
            int d = 2 * i;
            line(c, 16, 5 + d, 26 - d, 21 - d);
            line(c, 26 - d, 21 - d, 6 + d, 21 - d);
            line(c, 6 + d, 21 - d, 16, 5 + d);
        }
        for (int x : new int[]{6, 26}) ball(c, x, 21, 4);
        ball(c, 16, 5, 4);
        if (n == 3) ball(PINK, 16, 16, 6);
        else spark(LIGHT, 16, 15, 3);
    }

    private void cooling(int stage) {
        int c = stage == 0 ? SLATE : stage == 1 ? CYAN : stage == 2 ? BLUE : ICE;
        if (stage > 1) for (int y = 6; y < 28; y += 5) plate(STEEL, 2, y, 28, 5);
        vial(c, stage == 0 ? STEEL : c, 7, 2, 18, 27, stage == 0 ? 0 : 17);
        if (stage > 0) {
            stroke(LIGHT, 11, 13, 21, 23, 2);
            stroke(LIGHT, 11, 23, 21, 13, 2);
            stroke(LIGHT, 16, 11, 16, 25, 2);
        }
        if (stage == 3) {
            plate(DARK, 1, 12, 8, 9);
            plate(DARK, 23, 12, 8, 9);
            box(CYAN, 3, 14, 4, 5);
            box(CYAN, 25, 14, 4, 5);
        }
    }

    private void wafer(int c, int pattern) {
        disc(INK, 16, 16, 14);
        disc(hi(c), 16, 16, 13);
        disc(c, 16, 16, 12);
        disc(lo(c), 16, 16, 11);
        if (pattern == 0) {
            stroke(c, 7, 18, 18, 7, 3);
            stroke(hi(c), 10, 22, 22, 10, 2);
        } else {
            int w = pattern == 1 ? 4 : pattern == 2 ? 8 : 6;
            int h = pattern == 2 ? 3 : w;
            for (int y = 16 - h * (10 / h); y < 26; y += h) {
                for (int x = 16 - w * (10 / w); x < 26; x += w) {
                    int dx = x + w / 2 - 16, dy = y + h / 2 - 16;
                    if (dx * dx + dy * dy > 90) continue;
                    box(c, x, y, w - 1, h - 1);
                    box(hi(c), x, y, w - 2, 1);
                    if (pattern == 3) box(DARK, x + 1, y + 1, 3, 3);
                }
            }
        }
        box(INK, 12, 27, 8, 2);
        box(hi(c), 13, 27, 6, 1);
    }

    private void mirror(int variant) {
        int c = new int[]{ICE, CYAN, TEAL, PURPLE}[variant];
        poly(INK, 2, 10, 22, 2, 30, 5, 30, 22, 10, 30, 2, 27);
        poly(STEEL, 3, 11, 23, 3, 29, 6, 29, 21, 10, 29, 3, 26);
        poly(lo(c), 3, 11, 10, 14, 10, 29, 3, 26);
        poly(c, 11, 14, 28, 7, 28, 20, 11, 27);
        poly(hi(c), 11, 14, 25, 8, 15, 25, 11, 27);
        stroke(LIGHT, 12, 23, 20, 11, 2);
        if (variant == 1) for (int x = 12; x < 28; x += 3) {
            int y = 14 - (x - 12) * 2 / 5;
            box(DARK, x, y, 1, 12);
        }
        if (variant == 2) {
            stroke(DARK, 6, 11, 7, 26, 4);
            stroke(GOLD, 7, 11, 7, 26, 2);
            line(ICE, 16, 23, 26, 10);
        }
        if (variant == 3) {
            line(BLUE, 12, 21, 26, 15);
            spark(LIGHT, 25, 13, 4);
        }
    }

    private void mask(boolean grating) {
        plate(ICE, 3, 3, 26, 26);
        box(INK, 6, 6, 20, 20);
        for (int y = 7; y < 26; y += 3) {
            if (grating) box(CYAN, 7, y, 18, 1);
            else {
                box(GOLD, 7, y, y % 4 * 3 + 5, 1);
                box(GOLD, 20, y, 5, 1);
            }
        }
        if (!grating) {
            box(GOLD, 12, 11, 1, 11);
            box(GOLD, 18, 11, 1, 11);
            box(GOLD, 18, 11, 5, 1);
        }
        for (int x : new int[]{4, 27}) for (int y : new int[]{4, 27}) rivet(x, y);
    }

    private void prism() {
        poly(INK, 2, 26, 14, 4, 20, 4, 30, 25, 24, 29);
        poly(CYAN, 4, 24, 14, 7, 22, 26);
        poly(ICE, 14, 7, 19, 6, 28, 24, 23, 26);
        poly(hi(CYAN), 6, 22, 14, 9, 11, 23);
        stroke(LIGHT, 2, 14, 16, 17, 2);
        stroke(RED, 16, 16, 29, 7, 2);
        stroke(GOLD, 16, 17, 30, 13, 2);
        stroke(GREEN, 16, 18, 30, 18, 2);
        stroke(BLUE, 16, 19, 30, 24, 2);
    }

    private void scintillator() {
        plate(SLATE, 4, 19, 24, 9);
        for (int x = 6; x < 26; x += 5) {
            int y = x == 16 ? 4 : 8;
            plate(GREEN, x, y, 5, 22 - y);
            box(LIGHT, x + 1, y + 2, 2, 4);
        }
        spark(LIGHT, 11, 8, 4);
        spark(LIME, 22, 5, 3);
    }

    private void guide(boolean xray) {
        int c = xray ? PURPLE : CYAN;
        plate(DARK, 2, 6, 28, 20);
        for (int y = 9; y <= 23; y += 4) {
            box(c, 4, y, 24, 2);
            box(hi(c), 6 + (y % 5) * 3, y, 4, 1);
        }
        for (int x : new int[]{1, 25}) plate(ICE, x, 4, 6, 24);
        if (xray) {
            ball(c, 16, 16, 8);
            spark(LIGHT, 16, 16, 6);
        } else for (int x = 10; x <= 22; x += 5) plate(BLUE, x, 8, 4, 16);
    }

    private void disk(boolean me) {
        if (me) {
            plate(SLATE, 4, 2, 24, 28);
            plate(ICE, 7, 4, 18, 13);
            plate(DARK, 8, 18, 16, 10);
            box(PURPLE, 10, 7, 12, 2);
            box(TEAL, 10, 11, 8, 2);
            for (int x = 10; x <= 22; x += 4) box(GOLD, x, 22, 2, 5);
        } else {
            disc(INK, 16, 16, 14);
            disc(STEEL, 16, 16, 13);
            disc(SLATE, 16, 16, 12);
            poly(CYAN, 5, 11, 10, 6, 16, 16, 27, 21, 22, 26, 16, 16);
            disc(INK, 16, 16, 7);
            disc(GOLD, 16, 16, 6);
            disc(DARK, 16, 16, 3);
        }
    }

    private void regulator(boolean ballast) {
        for (int x : new int[]{7, 13, 19}) box(GOLD, x, 7, 3, 21);
        plate(STEEL, 2, 6, 28, 18);
        plate(DARK, 4, 8, 24, 14);
        if (ballast) {
            for (int x = 7; x <= 23; x += 4) plate(COPPER, x, 9, 4, 12);
        } else {
            for (int x = 6; x <= 24; x++) {
                int y = (int) Math.round(14 + Math.sin((x - 6) * .36) * 4);
                box(CYAN, x, y, 2, 2);
            }
        }
    }

    private void memory(int c, int banks) {
        for (int i = banks - 1; i >= 0; i--) {
            int y = 10 + i * 5 - (banks - 1) * 2;
            plate(lo(c), 3, y, 26, 11);
            box(DARK, 6, y + 3, 20, 5);
            for (int x = 7; x < 21; x += 4) box(c, x, y + 4, 2, 3);
            box(hi(c), 22, y + 4, 3, 3);
        }
        if (banks == 1) {
            diamond(INK, 16, 14, 9, 12);
            diamond(PURPLE, 16, 14, 7, 9);
            diamond(SLATE, 16, 14, 5, 7);
        }
        for (int x = 7; x < 26; x += 3) box(GOLD, x, 20 + (banks - 1) * 3, 2, 2);
    }

    private void processor(int c, int count, int type) {
        int top = count == 2 ? 7 : 4;
        for (int i = 6; i < 27; i += 4) {
            box(GOLD, i, top - 2, 2, 36 - top * 2);
            if (i > top && i < 30 - top) box(GOLD, 2, i, 28, 2);
        }
        plate(lo(c), 4, top, 24, 32 - top * 2);
        for (int i = 0; i < count; i++) {
            int size = count == 1 ? 16 : 10;
            int x = count == 1 ? 8 : i == 2 && count == 3 ? 11 : 6 + 10 * (i & 1);
            int y = count == 1 ? 8 : count == 2 ? 11 : 6 + 10 * (i / 2);
            int a = x + size / 2, b = y + size / 2;
            plate(DARK, x, y, size, size);
            switch (type) {
                case 0 -> {
                    box(c, x + 2, y + 2, size - 4, size - 4);
                    box(INK, x + 3, y + 3, size - 6, size - 6);
                    if (count == 3) box(LIGHT, x + 3, y + 4, 4, 2);
                }
                case 1 -> {
                    for (int k = 2; k < size - 2; k += 3) box(c, x + k, y + 2, 2, size - 4);
                    box(hi(c), x + 2, b - 1, size - 4, 1);
                }
                case 2 -> {
                    diamond(c, a, b, size / 2 - 1, size / 2 - 1);
                    diamond(hi(c), a, b, 2, 2);
                }
                case 3 -> {
                    ball(c, a, b, size / 2 - 1);
                    spark(LIGHT, a, b, size / 2 - 3);
                }
            }
        }
    }
}
