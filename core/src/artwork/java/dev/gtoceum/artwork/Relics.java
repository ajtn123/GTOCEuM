// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;

import static dev.gtoceum.artwork.Artwork.blend;

/** Magical ingredients and exotic matter. These are static foregrounds, independent of optional halo layers. */
final class Relics extends Icon {
    Relics(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        switch (id) {
            case "affix_canvas", "wilden_slate", "stopgap_measures" -> tablet(id);
            case "affix_essence" -> essence(true, false);
            case "enchantment_essence" -> essence(false, false);
            case "enchantment_essence_glow" -> essence(false, true);
            case "empty_quark_release_catalyst_housing" -> catalyst(0);
            case "unaligned_quark_releasing_catalyst" -> catalyst(1);
            case "up_quark_releasing_catalyst" -> catalyst(2);
            case "down_quark_releasing_catalyst" -> catalyst(3);
            case "charm_quark_releasing_catalyst" -> catalyst(4);
            case "strange_quark_releasing_catalyst" -> catalyst(5);
            case "top_quark_releasing_catalyst" -> catalyst(6);
            case "bottom_quark_releasing_catalyst" -> catalyst(7);
            case "catalyst_base" -> seed(STEEL, 0);
            case "remnant_erosion_catalyst_embryo" -> seed(PURPLE, 1);
            case "soul_thought_catalyst_embryo" -> seed(CYAN, 2);
            case "source_energy_catalyst_embryo" -> seed(GOLD, 3);
            case "annihilation_constrainer" -> containment(RED, 0);
            case "chaos_containment_unit" -> containment(PURPLE, 1);
            case "cosmic_mesh_containment_unit" -> containment(BLUE, 2);
            case "time_dilation_containment_unit" -> containment(GOLD, 3);
            case "contained_exotic_matter" -> containment(PINK, 4);
            case "sealed_exotic_singularity_platform" -> containment(TEAL, 5);
            case "chaos_shard" -> shard(0x7247b7, 0);
            case "reinforced_echo_shard" -> shard(0x366976, 1);
            case "hassium_seed_crystal" -> shard(0x85de71, 2);
            case "lepton_trap_crystal" -> shard(PINK, 3);
            case "pulsating_crystal" -> shard(CYAN, 4);
            case "resonating_gem" -> gem(0x778dee, 0);
            case "philosophers_stone" -> gem(RED, 1);
            case "source_spirit_debris" -> cluster(PURPLE, 1, true);
            case "glacio_spirit" -> cluster(ICE, 2, true);
            case "soul_jade_crystal_giant_polycrystal" -> cluster(GREEN, 3, false);
            case "crudely_harmonized_soul_jade_crystal_ore" -> cluster(GREEN, 1, false);
            case "decontaminated_soul_jade_crystal_ore" -> cluster(GREEN, 2, false);
            case "crudely_shaped_remnant_spirit_stone_ore" -> cluster(PURPLE, 1, false);
            case "decontaminated_remnant_spirit_stone_ore" -> cluster(PURPLE, 2, false);
            case "purify_refined_remnant_spirit_stone_ore" -> cluster(PURPLE, 3, false);
            case "infiltrated_remnant_spirit_stone" -> cluster(PURPLE, 4, false);
            case "frozen_pearl", "warped_ender_pearl" -> pearl(id.startsWith("frozen"));
            case "gaia_core" -> soul(GREEN, 0);
            case "unstable_gaia_soul" -> soul(PINK, 1);
            case "heros_soul" -> soul(GOLD, 2);
            case "soul_thought_condensate" -> soul(CYAN, 3);
            case "origin_core_energy_body" -> soul(PURPLE, 4);
            case "regenerated_source_energy_body" -> soul(0xf3914e, 5);
            case "remnant_energy_adsorber", "regenerated_remnant_energy_adsorber" -> adsorber(id.startsWith("regenerated"));
            case "microwormhole_generator" -> portal(1);
            case "macrowormhole_generator" -> portal(2);
            case "stabilized_wormhole_generator" -> portal(3);
            case "dark_matter" -> vortex(0x6870af, 0);
            case "microcosm" -> vortex(PINK, 1);
            case "quantum_anomaly" -> vortex(CYAN, 2);
            case "eigenfolded_kerr_manifold" -> vortex(GOLD, 3);
            case "black_body_naquadria_supersolid" -> cube(0x548579, 0);
            case "hypercube" -> cube(CYAN, 1);
            case "recursively_folded_negative_space" -> cube(PURPLE, 2);
            case "tesseract_target_marker" -> cube(RED, 3);
            case "nuclear_star" -> star(GREEN, 6);
            case "unstable_star" -> star(GOLD, 8);
            case "pattern_wildcard" -> wildcard();
            case "giga_chad" -> token();
            default -> { return false; }
        }
        return true;
    }

    private void tablet(String id) {
        switch (id) {
            case "wilden_slate" -> {
                plate(SLATE, 5, 2, 22, 28);
                plate(DARK, 8, 5, 16, 22);
                diamond(GOLD, 16, 16, 6, 9);
                diamond(DARK, 16, 16, 4, 6);
                box(hi(GOLD), 15, 12, 2, 13);
            }
            case "affix_canvas" -> {
                plate(0xe7cca0, 6, 4, 20, 24);
                for (int y : new int[]{2, 25}) plate(COPPER, 3, y, 26, 5);
                for (int x = 9; x < 25; x += 4) box(0xb68060, x, 8, 1, 16);
                diamond(0x965085, 16, 16, 7, 8);
                spark(GOLD, 16, 16, 5);
            }
            case "stopgap_measures" -> {
                plate(STEEL, 3, 5, 26, 22);
                for (int x = 6; x < 27; x += 4) box(DARK, x, 7, 2, 18);
                stroke(INK, 7, 22, 24, 10, 8);
                stroke(GOLD, 7, 22, 24, 10, 6);
                for (int i = 0; i < 4; i++) box(COPPER, 7 + 5 * i, 21 - 3 * i, 2, 2);
            }
        }
    }

    // The affix tints its whole drop. Enchantments tint only the suspended crystal and motes.
    private void essence(boolean affix, boolean payload) {
        if (affix) {
            poly(0x303030, 16, 2, 26, 17, 26, 23, 20, 29, 12, 29, 6, 23, 6, 17);
            poly(0xa8a8a8, 16, 5, 24, 18, 24, 23, 19, 27, 13, 27, 8, 23, 8, 18);
            poly(0xe5e5e5, 16, 6, 17, 24, 12, 25, 8, 20);
            spark(0xffffff, 13, 18, 4);
        } else if (!payload) {
            diamond(INK, 16, 16, 14, 15);
            diamond(GOLD, 16, 16, 12, 13);
            diamond(DARK, 16, 16, 10, 11);
            for (int x : new int[]{4, 28}) ball(COPPER, x, 16, 3);
        } else {
            diamond(0x999999, 16, 16, 7, 10);
            diamond(0xf6f6f6, 16, 15, 5, 8);
            spark(0xffffff, 8, 7, 3);
            spark(0xffffff, 23, 24, 3);
        }
    }

    private void catalyst(int grade) {
        int c = new int[]{SLATE, ICE, RED, BLUE, GREEN, PINK, GOLD, PURPLE}[grade];
        disc(INK, 16, 16, 13);
        disc(STEEL, 16, 16, 12);
        disc(DARK, 16, 16, 10);
        for (int i : new int[]{4, 24}) {
            plate(c, 13, i - 1, 6, 6);
            plate(c, i - 1, 13, 6, 6);
        }
        if (grade == 0) return;
        if (grade == 1) {
            ball(c, 16, 16, 7);
            return;
        }
        int s = grade % 2 == 0 ? 1 : -1;
        int top = 16 - 7 * s, base = 16 + 5 * s;
        poly(c, 16, top, 24, base, 8, base);
        poly(hi(c), 16, top, 16, base, 8, base);
        if (grade >= 4) diamond(INK, 16, 16 + s, 3, 3);
        if (grade >= 6) box(c, 11, top, 10, 2);
    }

    private void seed(int c, int n) {
        plate(STEEL, 3, 19, 26, 8);
        plate(GOLD, 7, 24, 18, 5);
        oval(INK, 3, 15, 26, 9);
        oval(c, 5, 16, 22, 6);
        oval(DARK, 8, 17, 16, 4);
        if (n > 0) {
            ball(c, 16, 12, 9);
            for (int i = 0; i < n; i++) spark(LIGHT, 12 + 4 * i, 12 - (i & 1) * 3, 2);
        }
    }

    private void containment(int c, int style) {
        if (style == 5) {
            plate(STEEL, 2, 20, 28, 8);
            plate(c, 8, 24, 16, 6);
        }
        ball(c, 16, 15, 11);
        if (style == 0 || style == 5) disc(INK, 16, 15, 7);
        else if (style == 3) {
            disc(DARK, 16, 15, 8);
            stroke(GOLD, 16, 9, 16, 15, 2);
            stroke(ICE, 16, 15, 21, 17, 2);
        } else if (style == 1) {
            diamond(INK, 16, 15, 7, 9);
            spark(PINK, 16, 15, 5);
        } else if (style == 2) {
            for (int x = 10; x <= 22; x += 4) {
                box(INK, x, 9, 1, 13);
                box(ICE, 9, x, 14, 1);
            }
        } else spark(LIGHT, 16, 15, 6);
        for (int x : new int[]{3, 23}) {
            plate(STEEL, x, 5, 6, 21);
            box(c, x + 1, 9, 4, 12);
            for (int y : new int[]{3, 23}) plate(SLATE, x == 3 ? 2 : 20, y, 10, 5);
        }
        if (style == 0) stroke(RED, 6, 19, 26, 11, 2);
    }

    private void shard(int c, int kind) {
        poly(INK, 4, 27, 8, 11, 24, 2, 28, 9, 21, 23, 9, 30);
        poly(lo(c), 6, 26, 10, 12, 23, 4, 26, 9, 20, 22, 9, 28);
        poly(c, 6, 26, 10, 12, 23, 4, 17, 17);
        poly(hi(c), 10, 12, 23, 4, 13, 13, 6, 26);
        poly(c, 10, 26, 24, 11, 18, 22);
        switch (kind) {
            case 0 -> {
                diamond(DARK, 21, 22, 5, 8);
                diamond(c, 21, 21, 3, 6);
                spark(PINK, 14, 16, 3);
            }
            case 1 -> {
                for (int x : new int[]{9, 14}) {
                    stroke(INK, x, 23 - x, x + 10, 33 - x, 4);
                    stroke(CYAN, x, 23 - x, x + 10, 33 - x, 2);
                }
            }
            case 2 -> spark(LIGHT, 20, 8, 5);
            case 3 -> {
                line(GOLD, 4, 18, 26, 14);
                line(GOLD, 8, 20, 24, 17);
                for (int x : new int[]{5, 26}) ball(GOLD, x, 16, 4);
            }
            case 4 -> {
                stroke(LIGHT, 4, 16, 11, 16, 2);
                stroke(LIGHT, 11, 16, 14, 10, 2);
                stroke(LIGHT, 14, 10, 17, 22, 2);
                stroke(LIGHT, 17, 22, 20, 16, 2);
                stroke(LIGHT, 20, 16, 28, 16, 2);
            }
        }
    }

    private void gem(int c, int cut) {
        if (cut == 0) {
            diamond(INK, 16, 16, 13, 15);
            diamond(c, 16, 16, 11, 13);
            diamond(lo(c), 16, 16, 9, 10);
            diamond(hi(c), 16, 16, 6, 8);
            spark(LIGHT, 16, 16, 5);
        } else {
            ball(RED, 16, 16, 13);
            stroke(GOLD, 8, 20, 16, 8, 2);
            stroke(GOLD, 16, 8, 24, 20, 2);
            stroke(GOLD, 8, 20, 24, 20, 2);
            disc(hi(GOLD), 16, 16, 3);
        }
    }

    private void cluster(int c, int stage, boolean debris) {
        if (!debris) {
            poly(INK, 2, 21, 10, 12, 25, 13, 30, 23, 23, 29, 9, 29);
            poly(stage == 1 ? 0x866765 : SLATE, 4, 21, 11, 14, 24, 15, 28, 23, 22, 27, 9, 27);
            line(ICE, 4, 21, 13, 24);
        }
        for (int i = 0; i < Math.min(3, stage); i++) {
            int x = i == 0 ? 15 : i == 1 ? 23 : 8, h = i == 0 ? 10 : 7;
            int y = debris ? 16 + i * 5 : (i == 0 ? 13 : 17);
            diamond(INK, x, y, 6, h + 1);
            diamond(c, x, y, 5, h - 1);
            poly(hi(c), x, y - h + 1, x, y + h - 1, x - 4, y);
            if (debris) diamond(hi(c), x - 8, y + 3, 3, 5);
        }
        if (stage == 4) spark(GOLD, 19, 15, 6);
    }

    private void pearl(boolean frozen) {
        int c = frozen ? 0x91e8fe : 0x269699;
        ball(c, 16, 16, 12);
        if (frozen) {
            for (int i = 0; i < 6; i++) {
                double a = Math.PI * i / 3;
                int x = (int) Math.round(13 * Math.cos(a)), y = (int) Math.round(13 * Math.sin(a));
                stroke(INK, 16 + x / 2, 16 + y / 2, 16 + x, 16 + y, 3);
                stroke(LIGHT, 16, 16, 16 + x, 16 + y, 2);
            }
            diamond(ICE, 16, 16, 5, 5);
        } else {
            diamond(INK, 16, 16, 7, 10);
            diamond(PURPLE, 16, 16, 5, 8);
            diamond(DARK, 16, 16, 2, 6);
            spark(PINK, 25, 8, 4);
        }
    }

    private void soul(int c, int kind) {
        for (int i = 0; i < 3; i++) {
            int u = 7 + i * 9;
            int y = 3 + (i + kind) % 3 * 3;
            poly(lo(c), 6 + i * 6, 20, u, y, u + 4, y + 7, 24 - i * 3, 21);
            poly(c, 9 + i * 5, 18, u + 1, y + 3, u + 3, y + 8, 19, 21);
        }
        ball(c, 16, 19, 11);
        if (kind == 0 || kind == 1) {
            diamond(lo(c), 16, 19, 8, 9);
            diamond(hi(c), 16, 19, 5, 7);
            if (kind == 1) line(DARK, 13, 11, 19, 26);
        } else if (kind < 4) spark(LIGHT, 16, 19, 6);
        else {
            disc(INK, 16, 19, 6);
            spark(c, 16, 19, 4);
        }
    }

    private void adsorber(boolean full) {
        int c = full ? GOLD : PURPLE;
        plate(SLATE, 3, 21, 26, 8);
        for (int s : new int[]{-1, 1}) {
            int x = 16 + 9 * s;
            stroke(DARK, 16, 26, x + 3 * s, 14, 5);
            stroke(c, 16, 26, x + 3 * s, 14, 3);
            diamond(INK, x, 12, 5, 10);
            diamond(c, x, 12, 3, 8);
        }
        if (full) ball(PURPLE, 16, 12, 6);
        else diamond(DARK, 16, 17, 4, 6);
    }

    private void portal(int size) {
        int c = size == 1 ? CYAN : size == 2 ? PURPLE : GOLD;
        int r = 8 + size * 2;
        disc(INK, 16, 16, r);
        disc(STEEL, 16, 16, r - 1);
        disc(c, 16, 16, r - 3);
        disc(INK, 16, 16, r - 5);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i;
            int x = 16 + (int) Math.round((r - 2) * Math.cos(a)), y = 16 + (int) Math.round((r - 2) * Math.sin(a));
            plate(i % 2 == 0 ? c : SLATE, x - 2, y - 2, 5, 5);
        }
        if (size == 3) {
            disc(lo(CYAN), 16, 16, 6);
            disc(INK, 16, 16, 4);
        }
        spark(hi(c), 16, 16, 3);
    }

    private void vortex(int c, int kind) {
        if (kind == 0) {
            ball(c, 16, 16, 12);
            disc(INK, 17, 16, 9);
            disc(DARK, 20, 17, 5);
        } else {
            disc(INK, 16, 16, 10);
            for (int i = 0; i < 60; i++) {
                double a = Math.PI * i / 15;
                double r = 4 + i / 7.5;
                int x = (int) Math.round(r * Math.cos(a)), y = (int) Math.round(r * Math.sin(a));
                int color = blend(c, LIGHT, i / 86.);
                box(color, 15 + x, 15 + y, 2, 2);
                box(lo(color), 15 - x, 15 - y, 2, 2);
            }
            if (kind == 1) {
                ball(CYAN, 21, 10, 4);
                ball(GOLD, 10, 19, 3);
            } else if (kind == 2) {
                spark(LIGHT, 16, 16, 7);
            } else {
                stroke(GOLD, 3, 20, 29, 12, 2);
                disc(INK, 16, 16, 6);
            }
        }
        spark(hi(c), 8, 7, 2);
        spark(c, 24, 24, 2);
    }

    private void cube(int c, int depth) {
        for (int i = 0; i <= Math.min(depth, 2); i++) {
            int a = 3 + i * 4, b = 32 - a;
            poly(INK, a, 8 + 2 * i, 16, a - 1, b, 8 + 2 * i, b, 24 - 2 * i, 16, b + 1, a, 24 - 2 * i);
            poly(lo(c), a + 1, 9 + 2 * i, 16, a + 1, b - 1, 9 + 2 * i, b - 1, 23 - 2 * i, 16, b - 1, a + 1, 23 - 2 * i);
            line(hi(c), a + 1, 9 + 2 * i, 16, 15);
            line(c, b - 1, 9 + 2 * i, 16, 15);
            line(hi(c), 16, 15, 16, b - 1);
        }
        if (depth == 3) {
            for (int x : new int[]{3, 23}) for (int y : new int[]{3, 23}) {
                box(LIGHT, x, y == 3 ? 3 : 27, 6, 2);
                box(LIGHT, x == 3 ? 3 : 27, y, 2, 6);
            }
            spark(LIGHT, 16, 16, 3);
        }
    }

    private void star(int c, int n) {
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            int x = 16 + (int) Math.round(14 * Math.cos(a)), y = 16 + (int) Math.round(14 * Math.sin(a));
            poly(lo(c), 11, 11, 21, 11, x, y, 21, 21, 11, 21);
            stroke(c, 16, 16, x, y, 2);
        }
        ball(c, 16, 16, 9);
        spark(LIGHT, 16, 16, 6);
    }

    private void wildcard() {
        plate(STEEL, 5, 2, 22, 28);
        plate(DARK, 7, 5, 18, 18);
        for (int i = 0; i < 3; i++) {
            double a = i * Math.PI / 3;
            int x = (int) Math.round(6 * Math.sin(a)), y = (int) Math.round(6 * Math.cos(a));
            stroke(PURPLE, 16 - x, 14 - y, 16 + x, 14 + y, 3);
        }
        disc(LIGHT, 16, 14, 2);
        for (int x = 9; x < 23; x += 4) box(GOLD, x, 25, 2, 4);
    }

    private void token() {
        ball(COPPER, 16, 16, 14);
        disc(GOLD, 16, 16, 12);
        disc(lo(COPPER), 16, 16, 10);
        disc(COPPER, 16, 16, 9);
        // Embossed G on a bronze token.
        disc(hi(GOLD), 16, 16, 7);
        disc(COPPER, 16, 16, 4);
        box(COPPER, 17, 12, 6, 4);
        box(hi(GOLD), 16, 16, 7, 2);
        spark(LIGHT, 8, 8, 3);
    }
}
