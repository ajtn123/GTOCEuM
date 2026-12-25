// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;

import static dev.gtoceum.artwork.Artwork.blend;

/** Recessed instruments share a 24-pixel opening. The model folds the image along the edges of each recess. */
final class Instruments extends PartFaces {
    Instruments(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        switch (id) {
            case "lining" -> {
                // Brushed edge of a socket. Grille bars use the same profile as the inside walls.
                box(0x354452, 0, 0, 32, 32);
                box(INK, 0, 24, 32, 8);
                box(SLATE, 0, 3, 32, 6);
                box(STEEL, 0, 1, 32, 2);
                box(ICE, 0, 0, 32, 1);
                for (int x : new int[]{2, 26}) box(DARK, x, 5, 4, 19);
            }
            case "adjustable_semi_reflector", "beam_access_hatch", "beam_redirector", "excitation_crystal",
                    "lens_housing", "ray_beam_polarizer" -> optic(id);
            case "heat_sensor", "ph_sensor", "ion_activity_sensor", "neutron_sensor", "tissue_sensor",
                    "lens_indicator_hatch" -> instrument(id);
            case "exhaust_fan", "nich_cooling_components", "gwca_cooling_components",
                    "stellar_cooling_components" -> fan(id);
            case "analyze_holder", "data_generate_holder", "research_holder", "biology_data_holder",
                    "catalysis_data_holder", "computational_data_holder", "energy_data_holder",
                    "interstellar_engineering_data_holder", "optical_data_holder", "storage_data_holder",
                    "thermodynamic_data_holder" -> drive(id);
            default -> { return false; }
        }
        return true;
    }

    private void optic(String id) {
        int c = switch (id) {
            case "beam_access_hatch" -> RED;
            case "beam_redirector" -> GOLD;
            case "adjustable_semi_reflector" -> PINK;
            case "excitation_crystal" -> PURPLE;
            case "lens_housing" -> CYAN;
            case "ray_beam_polarizer" -> GREEN;
            default -> throw new IllegalArgumentException(id);
        };
        bezel(blend(STEEL, c, .35));
        disc(INK, 16, 16, 10);
        disc(lo(c), 16, 16, 9);
        disc(DARK, 16, 16, 7);
        for (int i : new int[]{7, 22}) {
            box(ICE, i, 14, 3, 4);
            box(ICE, 14, i, 4, 3);
        }
        switch (id) {
            case "beam_access_hatch" -> {
                disc(INK, 16, 16, 6);
                disc(c, 16, 16, 4);
                box(LIGHT, 15, 10, 2, 12);
                box(hi(c), 10, 15, 12, 2);
                box(LIGHT, 14, 14, 4, 4);
            }
            case "beam_redirector", "adjustable_semi_reflector" -> {
                boolean split = id.startsWith("adjustable");
                box(c, 7, 15, split ? 18 : 10, 2);
                box(c, 15, 7, 2, 9);
                stroke(INK, 12, 12, 20, 20, 5);
                stroke(STEEL, 12, 12, 20, 20, 3);
                stroke(LIGHT, 11, 12, 19, 20, 2);
                if (split) {
                    box(c, 15, 15, 3, 2);
                    box(GOLD, 8, 20, 3, 3);
                }
            }
            case "excitation_crystal" -> {
                diamond(hi(c), 16, 16, 7, 9);
                diamond(c, 16, 16, 5, 7);
                poly(lo(c), 16, 9, 21, 16, 16, 23);
                diamond(LIGHT, 16, 16, 2, 4);
            }
            case "lens_housing" -> {
                ball(c, 16, 16, 7);
                box(ICE, 9, 14, 2, 4);
                box(ICE, 21, 14, 2, 4);
                box(LIGHT, 13, 11, 4, 2);
            }
            case "ray_beam_polarizer" -> {
                for (int x : new int[]{10, 14, 18}) {
                    stroke(c, x + 4, 10, x, 21, 2);
                    box(LIGHT, x + 3, 10, 2, 2);
                }
                box(hi(c), 7, 15, 18, 2);
            }
        }
    }

    private void instrument(String id) {
        bezel(0x687b83);
        box(INK, 7, 5, 18, 18);
        box(0x142331, 8, 6, 16, 16);
        for (int x = 10; x <= 22; x += 4) box(SLATE, x, 7, 1, 14);
        for (int y = 9; y <= 19; y += 4) box(SLATE, 9, y, 14, 1);
        int c = switch (id) {
            case "ph_sensor" -> LIME;
            case "heat_sensor" -> RED;
            case "tissue_sensor" -> PINK;
            case "ion_activity_sensor" -> CYAN;
            case "neutron_sensor" -> GOLD;
            case "lens_indicator_hatch" -> PURPLE;
            default -> throw new IllegalArgumentException(id);
        };
        switch (id) {
            case "heat_sensor" -> {
                box(ICE, 11, 7, 5, 11);
                disc(ICE, 14, 17, 4);
                disc(c, 14, 17, 3);
                box(c, 13, 10, 2, 7);
                for (int y = 8; y <= 17; y += 3) box(GOLD, 18, y, y == 8 ? 4 : 3, 2);
            }
            case "ph_sensor" -> {
                droplet(c, 13, 15, 4);
                int[] scale = {RED, GOLD, GREEN, CYAN, PURPLE};
                for (int i = 0; i < scale.length; i++) box(scale[i], 18, 8 + i * 2, 4, 2);
                box(LIGHT, 16, 12, 3, 2);
            }
            case "tissue_sensor" -> {
                disc(lo(c), 16, 14, 7);
                for (int x : new int[]{12, 18}) for (int y : new int[]{11, 17}) {
                    disc(hi(c), x + 1, y, 3);
                    box(c, x, y - 1, 2, 2);
                }
                box(LIGHT, 15, 12, 2, 4);
            }
            case "ion_activity_sensor" -> {
                box(GOLD, 10, 10, 6, 2);
                box(GOLD, 12, 8, 2, 6);
                box(c, 17, 16, 6, 2);
                stroke(LIGHT, 11, 19, 21, 9, 2);
            }
            case "neutron_sensor" -> {
                int[] xs = {9, 12, 14, 16, 19, 22};
                int[] ys = {15, 15, 9, 19, 13, 13};
                for (int i = 1; i < xs.length; i++) stroke(c, xs[i-1], ys[i-1], xs[i], ys[i], 2);
                box(LIGHT, 13, 8, 3, 3);
            }
            case "lens_indicator_hatch" -> {
                for (int i = 0; i < 3; i++) {
                    disc(new int[]{RED, GOLD, c}[i], 11 + i * 5, 14, 3);
                    box(LIGHT, 10 + i * 5, 12, 2, 2);
                }
                box(c, 10, 18, 12, 2);
            }
        }
        box(SLATE, 8, 23, 16, 3);
        for (int x = 9; x <= 21; x += 3) box(x < 18 ? c : INK, x, 23, 2, 2);
    }

    private void drive(String id) {
        int c = switch (id) {
            case "biology_data_holder" -> GREEN;
            case "catalysis_data_holder" -> LIME;
            case "energy_data_holder" -> GOLD;
            case "interstellar_engineering_data_holder" -> PURPLE;
            case "computational_data_holder" -> BLUE;
            case "optical_data_holder" -> CYAN;
            case "storage_data_holder" -> ICE;
            case "thermodynamic_data_holder" -> RED;
            case "analyze_holder" -> 0xff9065;
            case "data_generate_holder" -> PINK;
            case "research_holder" -> 0x45dab6;
            default -> throw new IllegalArgumentException(id);
        };
        bezel(blend(STEEL, c, .33));
        box(INK, 6, 7, 20, 16);
        box(lo(c), 7, 8, 18, 13);
        box(INK, 8, 9, 16, 12);
        box(c, 9, 5, 14, 2);
        for (int x : new int[]{8, 23}) box(ICE, x, 10, 1, 10);
        for (int x = 9; x < 23; x += 3) box(GOLD, x, 23, 2, 3);
        switch (id) {
            case "biology_data_holder" -> {
                for (int i = 0; i < 3; i++) {
                    int a = i % 2 == 0 ? 12 : 20, b = 32 - a;
                    stroke(c, a, 9 + 4 * i, b, 13 + 4 * i, 2);
                    stroke(ICE, b, 9 + 4 * i, a, 13 + 4 * i, 2);
                }
            }
            case "catalysis_data_holder" -> {
                box(c, 14, 9, 4, 6);
                poly(c, 14, 13, 18, 13, 22, 20, 10, 20);
                box(LIGHT, 13, 9, 6, 2);
                box(TEAL, 13, 17, 6, 2);
            }
            case "energy_data_holder" -> bolt(c, 16, 15);
            case "interstellar_engineering_data_holder" -> {
                disc(c, 16, 15, 5);
                stroke(ICE, 10, 18, 22, 12, 2);
                box(LIGHT, 14, 11, 3, 2);
            }
            case "computational_data_holder" -> {
                for (int d = 10; d <= 19; d += 3) {
                    box(ICE, d + 1, 10, 2, 10);
                    box(ICE, 10, d, 12, 2);
                }
                plate(c, 11, 10, 10, 10);
                box(LIGHT, 14, 13, 4, 4);
            }
            case "optical_data_holder" -> {
                diamond(c, 16, 15, 7, 6);
                diamond(INK, 16, 15, 4, 4);
                box(LIGHT, 15, 12, 2, 6);
            }
            case "storage_data_holder" -> {
                for (int y : new int[]{10, 14, 18}) {
                    box(c, 10, y, 12, 2);
                    box(TEAL, 18, y, 2, 2);
                }
            }
            case "thermodynamic_data_holder" -> {
                for (int x : new int[]{11, 15, 19}) {
                    stroke(c, x, 19, x + 2, 15, 2);
                    stroke(GOLD, x + 2, 15, x, 10, 2);
                }
            }
            case "analyze_holder" -> {
                disc(c, 15, 14, 5);
                disc(DARK, 15, 14, 3);
                stroke(ICE, 18, 17, 21, 20, 3);
                diamond(LIGHT, 15, 14, 2, 3);
            }
            case "data_generate_holder" -> {
                for (int x = 10; x < 22; x += 3) for (int y : new int[]{10, 14}) box(c, x, y, 2, 3);
                for (int x : new int[]{11, 17}) box(LIGHT, x, 18, 4, 2);
            }
            case "research_holder" -> {
                poly(c, 10, 10, 16, 12, 22, 10, 22, 19, 16, 21, 10, 19);
                box(DARK, 15, 12, 2, 9);
                box(LIGHT, 11, 13, 3, 2);
                box(LIGHT, 18, 13, 3, 2);
            }
        }
    }

    private void fan(String id) {
        int stage = switch (id) {
            case "exhaust_fan" -> 0;
            case "nich_cooling_components" -> 1;
            case "gwca_cooling_components" -> 2;
            case "stellar_cooling_components" -> 3;
            default -> throw new IllegalArgumentException(id);
        };
        int c = new int[]{STEEL, CYAN, PURPLE, GOLD}[stage];
        bezel(stage == 0 ? SLATE : lo(c));
        if (stage == 0) pinwheel(ICE, 16, 16, 10);
        else {
            for (int i = 0; i < stage; i++) {
                int x = 16 + (2 * i + 1 - stage) * 3;
                box(lo(c), x - 3, 7, 6, 18);
                box(c, x - 2, 8, 4, 16);
                box(hi(c), x - 2, 9, 2, 14);
            }
            droplet(BLUE, 16, 18, 5);
            ports(c, stage);
        }
    }
}
