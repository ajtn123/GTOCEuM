// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;

/** Endgame materials. The centre of each silhouette carries its state at inventory scale. */
final class ExoticMatter extends Icon {
    private static final int VIOLET = 0x8e55d3, MINT = 0x79ffd9, AMBER = 0xf6993f;
    private static final int ABYSS = 0x090916, SCARLET = 0xd92c5c;

    ExoticMatter(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        switch (id) {
            case "amorphous_matter" -> colloid();
            case "corporeal_matter" -> lattice();
            case "essentia_matter" -> bloom();
            case "kinetic_matter" -> comet();
            case "omni_matter" -> spectrum();
            case "proto_matter" -> division();
            case "temporal_matter" -> hourglass();
            case "void_matter" -> eclipse();
            case "contained_high_density_protonic_matter" -> protons();
            case "pellet_antimatter" -> pellet();
            case "neutronium_sphere" -> neutron(16, 16, 13, false);
            case "triplet_neutronium_sphere" -> triplet(false);
            case "charged_triplet_neutronium_sphere" -> triplet(true);
            case "contained_kerr_singularity" -> singularity(true, false);
            case "contained_reissner_nordstrom_singularity" -> singularity(false, true);
            case "contained_kerr_newmann_singularity" -> singularity(true, true);
            case "infinity_singularity" -> infinity();
            case "draconic_core" -> eye(AMBER, 1);
            case "wyvern_core" -> eye(PURPLE, 2);
            case "awakened_core" -> eye(0xff622a, 3);
            case "chaotic_core" -> eye(SCARLET, 4);
            case "wyvern_energy_core" -> battery(PURPLE, 1);
            case "draconic_energy_core" -> battery(AMBER, 2);
            case "chaotic_energy_core" -> battery(SCARLET, 3);
            case "dragon_stabilizer_core" -> gyroscope(true);
            case "stabilizer_core" -> gyroscope(false);
            case "happy_water_god_core" -> crown();
            case "anchored_soul_core" -> anchor();
            case "regenerated_soul_core" -> spirit();
            case "soul_thought_catalyst_core" -> geode();
            case "soul_thought_catalyst_core_shard" -> fragment();
            case "soul_shadow_dust" -> powder(0x804fd1, 0);
            case "dust_blizz" -> powder(0xb9e1ff, 1);
            case "dust_cryotheum" -> powder(0x33e7f5, 2);
            case "command_block_core" -> console(0xeb8e59, 1);
            case "chain_command_block_core" -> console(0x51c6a5, 2);
            case "repeating_command_block_core" -> console(0xa87ed9, 3);
            case "command_wand" -> wand();
            default -> { return false; }
        }
        return true;
    }

    private void facet(int c, int x, int y, int w, int h) {
        diamond(INK, x, y, w, h);
        diamond(lo(c), x, y, w - 1, h - 1);
        poly(c, x, y - h + 2, x + w - 2, y, x, y + h - 3, x - w + 1, y);
        poly(hi(c), x - w + 1, y, x, y - h + 1, x, y + 2);
        line(LIGHT, x - w + 2, y, x - 1, y - h + 3);
    }

    private void colloid() {
        // Liquid lobes share a single contour. Three droplets have broken free.
        int[][] drops = {{9, 16, 7}, {16, 10, 8}, {22, 17, 8}, {14, 22, 7}};
        for (int[] d : drops) disc(INK, d[0], d[1], d[2]);
        for (int[] d : drops) disc(lo(PURPLE), d[0], d[1], d[2] - 1);
        for (int[] d : drops) disc(VIOLET, d[0] - 1, d[1] - 1, d[2] - 2);
        poly(PURPLE, 4, 15, 10, 12, 12, 6, 19, 4, 17, 11, 12, 17, 10, 22, 7, 18);
        oval(hi(PURPLE), 11, 6, 6, 3);
        oval(hi(PINK), 19, 12, 6, 3);
        oval(PINK, 10, 21, 5, 3);
        for (int[] p : new int[][]{{5, 6}, {26, 5}, {24, 26}}) ball(PINK, p[0], p[1], 3);
        spark(LIGHT, 9, 14, 3);
    }

    private void lattice() {
        for (int[] p : new int[][]{{16, 9}, {9, 15}, {23, 15}, {16, 21}}) {
            int x = p[0], y = p[1];
            poly(INK, x, y - 8, x + 8, y - 4, x + 8, y + 5, x, y + 9, x - 8, y + 5, x - 8, y - 4);
            diamond(hi(GOLD), x, y - 3, 7, 4);
            poly(AMBER, x - 6, y - 2, x, y + 1, x, y + 7, x - 6, y + 4);
            poly(lo(COPPER), x + 6, y - 2, x, y + 1, x, y + 7, x + 6, y + 4);
            diamond(GOLD, x, y - 3, 4, 2);
            box(LIGHT, x - 4, y - 4, 3, 2);
        }
    }

    private void bloom() {
        // The green flame is cradled by two pairs of folded petals.
        for (int s : new int[]{-1, 1}) {
            poly(INK, 16, 25, 16 + s * 11, 7, 16 + s * 10, 19, 16 + s * 15, 17,
                    16 + s * 11, 26, 16, 30);
            poly(TEAL, 16, 24, 16 + s * 9, 12, 16 + s * 8, 21, 16, 27);
            poly(GREEN, 16, 26, 16 + s * 13, 19, 16 + s * 10, 24, 16, 28);
            line(hi(LIME), 16, 26, 16 + s * 12, 20);
        }
        facet(MINT, 16, 13, 7, 12);
        diamond(TEAL, 16, 15, 3, 5);
        spark(LIGHT, 16, 15, 2);
        spark(LIME, 5, 6, 2);
        spark(LIME, 26, 4, 2);
    }

    private void comet() {
        for (int y : new int[]{8, 15, 22}) {
            int x = y == 15 ? 1 : 5;
            box(INK, x, y, 17, 4);
            box(CYAN, x + 1, y + 1, 16, 2);
        }
        poly(INK, 10, 2, 22, 5, 31, 16, 22, 27, 10, 30, 16, 16);
        poly(BLUE, 13, 4, 21, 7, 29, 16, 21, 25, 13, 28, 18, 16);
        poly(CYAN, 13, 4, 21, 7, 29, 16, 18, 16);
        poly(LIGHT, 16, 8, 20, 9, 25, 16, 19, 16);
        diamond(INK, 16, 16, 6, 6);
        diamond(hi(CYAN), 16, 16, 4, 4);
    }

    private void spectrum() {
        int[] cs = {RED, AMBER, GOLD, GREEN, CYAN, BLUE, PURPLE, PINK};
        int[] x = {16, 24, 27, 24, 16, 8, 5, 8};
        int[] y = {5, 8, 16, 24, 27, 24, 16, 8};
        disc(INK, 16, 16, 13);
        for (int i = 0; i < cs.length; i++) {
            int next = (i + 1) % cs.length;
            poly(lo(cs[i]), 16, 16, x[i], y[i], x[next], y[next]);
            diamond(INK, x[i], y[i], 4, 4);
            diamond(cs[i], x[i], y[i], 3, 3);
            box(hi(cs[i]), x[i] - 2, y[i] - 2, 2, 2);
        }
        facet(ICE, 16, 16, 8, 9);
        spark(LIGHT, 16, 16, 5);
    }

    private void division() {
        // Two nuclei, with a narrowing bridge between them.
        for (int[] p : new int[][]{{10, 20}, {22, 11}}) {
            ball(PINK, p[0], p[1], 9);
            disc(0x932569, p[0], p[1], 4);
            disc(GOLD, p[0] - 1, p[1] - 1, 2);
        }
        stroke(PINK, 14, 17, 18, 14, 5);
        stroke(hi(PINK), 13, 16, 17, 13, 2);
        spark(PINK, 7, 6, 3);
        spark(GOLD, 24, 25, 3);
    }

    private void hourglass() {
        plate(COPPER, 5, 2, 22, 5);
        plate(COPPER, 5, 25, 22, 5);
        for (int x : new int[]{6, 23}) plate(GOLD, x, 6, 3, 20);
        poly(INK, 8, 6, 24, 6, 18, 16, 24, 26, 8, 26, 14, 16);
        poly(ICE, 10, 7, 22, 7, 17, 16, 22, 25, 10, 25, 15, 16);
        poly(VIOLET, 11, 9, 21, 9, 16, 16);
        box(PURPLE, 15, 14, 2, 8);
        poly(VIOLET, 11, 24, 16, 19, 21, 24);
        box(hi(PURPLE), 13, 9, 6, 2);
        for (int y : new int[]{3, 26}) box(GOLD, 9, y, 14, 2);
        spark(LIGHT, 21, 6, 3);
    }

    private void eclipse() {
        for (int s : new int[]{-1, 1}) {
            poly(INK, 16 + 14 * s, 16 - 10 * s, 16 + 13 * s, 16 + 8 * s, 16, 16 + 14 * s,
                    16 - 9 * s, 16 + 9 * s, 16 + 7 * s, 16);
            poly(VIOLET, 16 + 13 * s, 16 - 5 * s, 16 + 11 * s, 16 + 7 * s, 16, 16 + 12 * s,
                    16 + 7 * s, 16 + 4 * s);
        }
        disc(INK, 16, 16, 11);
        disc(PURPLE, 16, 16, 10);
        disc(ABYSS, 16, 16, 8);
        diamond(VIOLET, 16, 16, 3, 5);
        spark(LIGHT, 16, 16, 2);
        spark(PURPLE, 6, 5, 3);
        spark(PURPLE, 26, 26, 3);
    }

    private void protons() {
        // A red lattice held between two opposed piston heads.
        for (int y : new int[]{2, 23}) {
            plate(STEEL, 6, y, 20, 7);
            plate(DARK, 12, y - 1, 8, 9);
            box(RED, 14, y + 1, 4, 5);
        }
        for (int x : new int[]{3, 23}) {
            plate(GOLD, x, 6, 6, 20);
            box(lo(COPPER), x + 2, 10, 2, 12);
            plate(SLATE, x - 1, 13, 8, 6);
        }
        for (int[] p : new int[][]{{12, 12}, {20, 12}, {12, 20}, {20, 20}, {16, 16}})
            ball(p[0] == 16 ? AMBER : RED, p[0], p[1], 5);
        spark(LIGHT, 16, 16, 3);
    }

    private void pellet() {
        stroke(INK, 8, 23, 23, 8, 12);
        stroke(STEEL, 8, 23, 23, 8, 9);
        stroke(ABYSS, 11, 20, 20, 11, 9);
        stroke(VIOLET, 11, 20, 20, 11, 6);
        stroke(hi(PINK), 10, 19, 19, 10, 2);
        for (int n : new int[]{0, 14}) {
            stroke(INK, 3 + n, 18 - n, 13 + n, 28 - n, 5);
            stroke(GOLD, 3 + n, 18 - n, 13 + n, 28 - n, 3);
            line(LIGHT, 3 + n, 17 - n, 13 + n, 27 - n);
        }
        spark(PURPLE, 15, 16, 4);
    }

    private void neutron(int x, int y, int r, boolean charged) {
        int c = charged ? CYAN : 0x8597cb;
        disc(INK, x, y, r);
        disc(c, x, y, r - 1);
        disc(0x384673, x, y, r - 2);
        disc(ABYSS, x, y, r - 3);
        oval(lo(c), x - r + 2, y - r + 3, r, r - 2);
        spark(hi(c), x - r / 3, y - r / 3, r / 2);
        box(c, x + 1, y + r / 3, 2, 2);
        if (r > 9) {
            spark(ICE, x + 6, y, 3);
            box(LIGHT, x - r / 3 - 1, y - r / 3 - 1, 3, 3);
            box(STEEL, 9, 20, 2, 2);
        }
    }

    private void triplet(boolean charged) {
        if (charged) {
            poly(GOLD, 2, 12, 5, 3, 13, 11, 25, 3, 29, 6, 24, 18, 30, 28, 17, 25, 6, 30);
            spark(GOLD, 4, 7, 3);
            spark(CYAN, 27, 5, 3);
        }
        neutron(16, 10, 9, charged);
        neutron(10, 21, 9, charged);
        neutron(22, 21, 9, charged);
        if (charged) {
            poly(INK, 16, 7, 23, 7, 18, 15, 22, 15, 11, 29, 14, 19, 9, 19);
            poly(GOLD, 17, 9, 21, 9, 16, 16, 20, 16, 13, 25, 16, 17, 12, 17);
            line(LIGHT, 13, 17, 18, 9);
        }
    }

    private void singularity(boolean spin, boolean charge) {
        // The Kerr ring indicates rotation. Electric charge adds opposed electrodes and arcing jets.
        int c = spin ? charge ? PINK : CYAN : GOLD;
        if (charge) {
            for (int s : new int[]{-1, 1}) {
                poly(INK, 16, 16, 16 - 8 * s, 16 - 12 * s, 16 - s, 16 - 15 * s,
                        16 + 7 * s, 16 - 8 * s);
                poly(c, 16, 16, 16 - 5 * s, 16 - 11 * s, 16 + s, 16 - 14 * s, 16 + 5 * s, 16 - 8 * s);
                stroke(LIGHT, 16 + s, 16 - 13 * s, 16 - 2 * s, 16 - 8 * s, 2);
            }
        }
        if (spin) {
            stroke(INK, 4, 22, 27, 10, 7);
            stroke(c, 4, 22, 27, 10, 5);
        }
        disc(INK, 16, 16, 11);
        disc(lo(c), 16, 16, 10);
        disc(c, 16, 16, 8);
        disc(hi(c), 16, 16, 7);
        disc(ABYSS, 16, 16, 6);
        for (int x : new int[]{2, 24}) {
            int y = spin ? x == 2 ? 15 : 5 : 10;
            plate(STEEL, x, y, 6, 12);
            plate(DARK, x - 1, y + 3, 8, 6);
            box(c, x, y + 5, 6, 2);
        }
        if (spin) {
            poly(c, 5, 21, 15, 18, 26, 10, 23, 16, 18, 20, 11, 22);
            stroke(LIGHT, 10, 21, 21, 15, 2);
        }
        if (charge) {
            spark(LIGHT, 10, 10, 3);
            spark(GOLD, 22, 22, 3);
        }
    }

    private void infinity() {
        // The diagonal crossover passes above the return strand.
        int[] x = {9, 5, 3, 5, 10, 23, 27, 28, 27, 22, 9};
        int[] y = {9, 11, 16, 21, 23, 9, 11, 16, 21, 23, 9};
        int[] cs = {PURPLE, BLUE, CYAN, GREEN, MINT, LIME, GOLD, AMBER, RED, PINK};
        for (int w : new int[]{5, 3}) for (int i = 0; i < cs.length; i++) {
            if (w == 3 && i == 9) stroke(INK, x[i], y[i], x[i + 1], y[i + 1], 5);
            stroke(w == 5 ? INK : cs[i], x[i], y[i], x[i + 1], y[i + 1], w);
        }
        line(hi(PINK), 10, 9, 22, 22);
        spark(LIGHT, 16, 16, 3);
        spark(PURPLE, 16, 5, 3);
        spark(GOLD, 16, 27, 2);
    }

    // Each successive dragon eye gains a pair of swept horns, a crown or a split, black crest.
    private void eye(int c, int stage) {
        int frame = stage == 4 ? 0x564365 : stage == 3 ? GOLD : STEEL;
        if (stage >= 3) {
            diamond(INK, 16, 16, 9, 15);
            diamond(frame, 16, 16, 7, 13);
            diamond(c, 16, 16, 4, 10);
        }
        for (int s : new int[]{-1, 1}) {
            int tip = 16 + s * (stage == 1 ? 12 : 15);
            int top = stage == 1 ? 8 : stage == 2 ? 3 : 1;
            poly(INK, 16, 16, tip, top, 16 + 12 * s, 17, 16 + 14 * s, 23, 16 + 5 * s, 21, 16, 28);
            poly(lo(frame), 16, 16, tip - s * 2, top + 4, 16 + 10 * s, 16, 16 + 11 * s, 21, 16, 25);
            poly(frame, 16, 16, tip - s * 2, top + 4, 16 + 8 * s, 17);
            if (stage > 1) stroke(c, tip - s * 3, top + 6, 16 + s * 7, 15, 2);
            if (stage == 4) {
                poly(INK, 16, 20, 16 + 15 * s, 14, 16 + 12 * s, 30);
                poly(c, 16, 20, 16 + 13 * s, 17, 16 + 11 * s, 27);
                facet(RED, 16 + 8 * s, 6, 4, 5);
            }
        }
        facet(c, 16, 16, 12, stage == 1 ? 8 : 10);
        diamond(hi(c), 16, 16, 7, 5);
        diamond(ABYSS, 16, 16, 3, 7);
        box(LIGHT, 13, 12, 3, 3);
    }

    private void battery(int c, int stage) {
        for (int s : new int[]{-1, 1}) {
            int x = s == -1 ? 2 : 24;
            plate(STEEL, x, 9, 6, 14);
            box(c, x + 1, 12, 4, 8);
            if (stage >= 2) {
                int y = s == -1 ? 2 : 24;
                plate(GOLD, 9, y, 14, 6);
                box(lo(c), 12, y + 1, 8, 4);
            }
            if (stage == 3) {
                for (int y : new int[]{6, 26}) facet(c, 16 + 10 * s, y, 5, 5);
            }
        }
        disc(INK, 16, 16, 12);
        disc(c, 16, 16, 11);
        disc(lo(c), 16, 16, 9);
        disc(ABYSS, 16, 16, 7);
        poly(c, 16, 7, 22, 7, 17, 15, 22, 15, 11, 26, 15, 18, 10, 18);
        poly(LIGHT, 17, 9, 20, 9, 16, 16, 19, 16, 14, 22, 16, 17, 12, 17);
    }

    private void gyroscope(boolean dragon) {
        int c = dragon ? AMBER : MINT;
        if (dragon) {
            for (int x : new int[]{5, 27}) {
                facet(GOLD, x, 10, 4, 9);
                facet(GOLD, x, 23, 4, 6);
            }
        }
        plate(STEEL, 5, 24, 22, 6);
        plate(DARK, 10, 26, 12, 5);
        box(c, 13, 27, 6, 2);
        disc(INK, 16, 14, 12);
        disc(ICE, 16, 14, 11);
        disc(SLATE, 16, 14, 10);
        disc(ABYSS, 16, 14, 8);
        oval(lo(c), 10, 4, 12, 20);
        oval(ABYSS, 12, 5, 8, 18);
        facet(c, 16, 14, 7, 9);
        for (int x : new int[]{1, 24}) plate(dragon ? GOLD : STEEL, x, 10, 7, 8);
        stroke(INK, 5, 17, 27, 11, 4);
        stroke(hi(c), 5, 17, 27, 11, 2);
    }

    private void crown() {
        // A small wave suspended between the prongs of a gold coronet.
        poly(INK, 1, 9, 10, 14, 16, 1, 22, 14, 31, 9, 26, 27, 16, 31, 6, 27);
        poly(COPPER, 3, 12, 11, 16, 16, 4, 21, 16, 29, 12, 25, 25, 16, 29, 7, 25);
        poly(GOLD, 3, 12, 11, 16, 16, 4, 21, 16, 29, 12, 22, 22, 10, 22);
        for (int x : new int[]{5, 27}) ball(CYAN, x, 9, 4);
        disc(INK, 16, 18, 9);
        disc(BLUE, 16, 18, 8);
        poly(CYAN, 8, 21, 12, 20, 13, 14, 18, 12, 23, 16, 17, 16, 16, 19, 19, 21, 22, 21, 18, 25);
        box(LIGHT, 14, 14, 4, 2);
        facet(ICE, 16, 26, 4, 4);
        spark(LIGHT, 15, 6, 3);
    }

    private void anchor() {
        disc(INK, 16, 6, 5);
        disc(GOLD, 16, 6, 4);
        disc(INK, 16, 6, 2);
        plate(COPPER, 12, 9, 8, 20);
        plate(GOLD, 5, 9, 22, 5);
        for (int s : new int[]{-1, 1}) {
            poly(INK, 16, 31, 16 + 12 * s, 24, 16 + 15 * s, 15, 16 + 5 * s, 21,
                    16 + 8 * s, 22, 16, 24);
            poly(GOLD, 16, 29, 16 + 11 * s, 23, 16 + 13 * s, 18, 16 + 8 * s, 20,
                    16 + 10 * s, 22, 16, 26);
        }
        facet(MINT, 16, 17, 7, 10);
        spark(LIGHT, 16, 17, 3);
    }

    private void spirit() {
        poly(INK, 15, 30, 6, 25, 3, 14, 9, 18, 8, 10, 17, 1, 17, 9, 22, 15, 27, 8, 29, 21, 23, 28);
        poly(TEAL, 16, 28, 7, 24, 5, 17, 11, 22, 10, 11, 15, 5, 16, 10, 22, 18, 26, 13, 27, 21, 21, 27);
        poly(MINT, 15, 28, 9, 22, 12, 23, 13, 12, 20, 19, 24, 17, 23, 23, 20, 27);
        diamond(LIGHT, 16, 21, 4, 6);
        spark(MINT, 5, 7, 3);
        spark(GOLD, 23, 5, 3);
        for (int s : new int[]{-1, 1}) {
            stroke(INK, 16, 29, 16 + s * 10, 23, 4);
            stroke(GOLD, 16, 29, 16 + s * 10, 23, 2);
        }
    }

    private void geode() {
        // The same oblique cleave appears in the loose piece of the catalyst.
        poly(INK, 16, 1, 29, 8, 29, 23, 16, 31, 3, 23, 3, 8);
        poly(GOLD, 16, 3, 27, 9, 27, 22, 16, 29, 5, 22, 5, 9);
        poly(lo(PURPLE), 16, 5, 25, 10, 25, 21, 16, 27, 7, 21, 7, 10);
        poly(PURPLE, 16, 6, 24, 10, 9, 20, 8, 10);
        poly(hi(PINK), 16, 6, 20, 9, 12, 15, 8, 10);
        poly(PINK, 10, 21, 24, 12, 18, 23, 15, 25);
        for (int x : new int[]{2, 24}) plate(COPPER, x, 13, 6, 6);
        spark(LIGHT, 15, 15, 5);
    }

    private void fragment() {
        poly(INK, 3, 29, 9, 11, 25, 2, 29, 10, 22, 15, 24, 19, 14, 21);
        poly(lo(PURPLE), 6, 25, 10, 12, 24, 4, 27, 10, 19, 15, 21, 18, 12, 20);
        poly(PURPLE, 6, 25, 10, 12, 24, 4, 17, 14, 12, 17);
        poly(hi(PINK), 7, 22, 10, 12, 24, 4, 13, 13);
        poly(PINK, 13, 19, 24, 10, 19, 15, 21, 18);
        spark(GOLD, 8, 8, 3);
        facet(PINK, 25, 24, 4, 6);
        box(hi(PURPLE), 16, 24, 3, 3);
    }

    private void powder(int c, int kind) {
        switch (kind) {
            case 0 -> {
                for (int[] p : new int[][]{{8, 12}, {17, 7}, {23, 13}}) {
                    int x = p[0], y = p[1];
                    diamond(INK, x, y, 5, 6);
                    diamond(VIOLET, x, y, 4, 5);
                    box(hi(PINK), x - 1, y - 1, 2, 3);
                }
            }
            case 1 -> {
                for (int w : new int[]{5, 3}) {
                    int ice = w == 5 ? DARK : c;
                    stroke(ice, 8, 6, 22, 15, w);
                    stroke(ice, 22, 6, 8, 15, w);
                    stroke(ice, 15, 3, 15, 18, w);
                }
                spark(LIGHT, 15, 10, 4);
            }
            case 2 -> {
                facet(TEAL, 10, 15, 5, 9);
                facet(c, 17, 12, 6, 11);
                facet(BLUE, 24, 16, 5, 8);
            }
        }
        poly(INK, 1, 26, 5, 21, 11, 20, 13, 15, 20, 16, 25, 21, 29, 21, 31, 27, 24, 30, 7, 29);
        poly(lo(c), 3, 26, 6, 22, 12, 21, 14, 17, 19, 17, 25, 23, 28, 23, 29, 26, 23, 28, 8, 28);
        poly(c, 3, 26, 6, 22, 12, 21, 14, 17, 19, 17, 23, 22, 15, 24, 10, 27);
        for (int[] p : new int[][]{{7, 23}, {12, 21}, {15, 18}, {20, 22}, {24, 25}}) {
            box(hi(c), p[0], p[1], 3, 2);
            box(LIGHT, p[0], p[1], 1, 1);
        }
        spark(hi(c), 4, 16, 2);
        spark(c, 26, 5, 2);
    }

    private void console(int c, int kind) {
        if (kind == 2) {
            for (int x : new int[]{1, 23}) {
                plate(STEEL, x, 9, 8, 14);
                box(INK, x + 2, 12, 4, 8);
            }
        } else if (kind == 3) {
            diamond(INK, 16, 16, 15, 15);
            diamond(c, 16, 16, 13, 13);
        }
        plate(c, 5, 5, 22, 22);
        plate(lo(c), 8, 8, 16, 16);
        box(ABYSS, 10, 10, 12, 12);
        for (int x : new int[]{7, 24}) for (int y : new int[]{7, 24}) rivet(x, y);
        if (kind == 3) {
            for (int s : new int[]{-1, 1}) {
                int y = 16 + 3 * s;
                box(hi(c), 11, y - 1, 10, 2);
                poly(LIGHT, 16 + 6 * s, y, 16 + s, y - 3, 16 + s, y + 3);
            }
        } else {
            for (int i = 0; i < kind; i++) {
                stroke(LIGHT, 12 + i * 5, 12, 16 + i * 5, 16, 2);
                stroke(LIGHT, 12 + i * 5, 20, 16 + i * 5, 16, 2);
            }
            if (kind == 1) box(hi(c), 17, 18, 4, 2);
        }
    }

    private void wand() {
        stroke(INK, 4, 27, 19, 12, 6);
        stroke(COPPER, 4, 27, 19, 12, 4);
        line(GOLD, 3, 26, 18, 11);
        for (int i : new int[]{6, 12, 15}) {
            stroke(INK, i - 2, 29 - i, i + 2, 33 - i, 4);
            stroke(GOLD, i - 2, 29 - i, i + 2, 33 - i, 2);
        }
        diamond(INK, 21, 10, 10, 10);
        diamond(AMBER, 21, 10, 9, 9);
        plate(GOLD, 14, 3, 14, 14);
        box(ABYSS, 16, 5, 10, 10);
        stroke(LIGHT, 18, 7, 21, 10, 2);
        stroke(LIGHT, 18, 13, 21, 10, 2);
        box(GOLD, 21, 12, 4, 2);
        spark(MINT, 9, 6, 3);
        spark(GOLD, 26, 22, 3);
    }
}
