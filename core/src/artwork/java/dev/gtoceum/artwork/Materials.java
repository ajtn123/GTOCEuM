// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;

import static dev.gtoceum.artwork.Artwork.blend;

/** Raw and processed materials. Processing changes the weave, cut or finish as well as the colour. */
final class Materials extends Icon {
    Materials(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        switch (id) {
            case "spools_micro" -> spool(0);
            case "spools_small" -> spool(1);
            case "spools_medium" -> spool(2);
            case "spools_large" -> spool(3);
            case "spools_jumbo" -> spool(4);
            case "micron_pan_fiber", "nano_pan_fiber", "atomic_pan_fiber",
                 "preoxidized_micron_pan_fiber", "preoxidized_nano_pan_fiber", "preoxidized_atomic_pan_fiber",
                 "graphitized_atomic_pan_fiber", "kevlar_fiber", "plant_fiber", "consciousness_thread",
                 "simple_fiber_optic", "simple_fiber_optic_rough" -> fiber(id);
            case "fullerene_polymer_matrix_soft_tubing", "fullerene_polymer_matrix_fine_tubing" -> tubing(id.contains("_fine_"));
            case "white_dye_masterbatch" -> pellets(LIGHT);
            case "black_dye_masterbatch" -> pellets(0x45445a);
            case "cyan_dye_masterbatch" -> pellets(CYAN);
            case "magenta_dye_masterbatch" -> pellets(0xf84fcc);
            case "yellow_dye_masterbatch" -> pellets(GOLD);
            case "bioware_boule" -> boule(GREEN, 0);
            case "etched_silicon_boule" -> boule(0x7485c0, 1);
            case "regional_smelting_silicon_boule" -> boule(0xd99072, 2);
            case "high_purity_silicon_boule" -> boule(0x629def, 3);
            case "floating_zone_purification_silicon_boule" -> boule(0x647ada, 4);
            case "periodically_poled_lithium_niobate_boule" -> boule(PINK, 5);
            case "photocoated_hassium_boule" -> boule(PURPLE, 6);
            case "rutherfordium_amprosium_boule" -> boule(0xaddd74, 7);
            case "taranium_boule" -> boule(0xf97739, 8);
            case "heavy_duty_plate_1" -> armor(0xb78768, 1);
            case "heavy_duty_plate_2" -> armor(ICE, 2);
            case "heavy_duty_plate_3" -> armor(0x68a9bf, 3);
            case "quantumchromodynamic_protective_plating" -> armor(PURPLE, 4);
            case "graphene_iron_plate" -> sheet(SLATE, 2, 0);
            case "highly_dense_polymer_plate" -> sheet(0xb2c8c6, 3, 1);
            case "strange_structure_steel_45_plate" -> sheet(0x7987ab, 2, 2);
            case "special_ceramics" -> sheet(0xffdcb4, 3, 3);
            case "mica_based_sheet" -> sheet(0xcf9f79, 1, 0);
            case "mica_insulator_sheet" -> sheet(0xffd594, 2, 1);
            case "mica_insulator_foil" -> foil(0xeac583, 0);
            case "highly_insulating_foil" -> foil(0x9dd5e4, 1);
            case "two_way_foil" -> foil(PURPLE, 2);
            case "nafion" -> foil(GREEN, 3);
            case "activated_carbon_filter_mesh" -> weave(SLATE, 3, false);
            case "protonated_fullerene_sieving_matrix" -> weave(CYAN, 4, true);
            case "saturated_fullerene_sieving_matrix" -> weave(BLUE, 5, true);
            case "aerographene" -> weave(STEEL, 5, false);
            case "woven_kevlar" -> weave(GOLD, 3, true);
            case "cosmic_fabric" -> weave(PURPLE, 2, true);
            case "memory_foam_block" -> foam(0xf4d58e, false);
            case "subatomic_sponge" -> foam(0x8559bb, true);
            case "bone_ash_granule" -> heap(0xe5d9c5, 4);
            case "mica_based_pulp" -> heap(0xeeae79, 6);
            case "neutron_pile" -> heap(0x7781af, 3);
            case "star_debris_sand" -> heap(0xffda5c, 2);
            case "draconium_dirt" -> heap(0x925479, 5);
            case "raw_aluminum" -> nuggets(ICE, false);
            case "helio_coal" -> nuggets(0x4a486a, true);
            case "hot_iron_ingot" -> ingot();
            case "hyper_stable_self_healing_adhesive" -> adhesive();
            case "ribbon" -> ribbon();
            case "high_purity_silica_column" -> column(ICE, false);
            case "simple_optical_fiber_preform" -> column(CYAN, true);
            default -> { return false; }
        }
        return true;
    }

    private void spool(int rank) {
        int c = new int[]{COPPER, GOLD, ICE, CYAN, PURPLE}[rank];
        int w = 10 + rank * 3, x = 16 - w / 2;
        int y = 7 - rank;
        plate(STEEL, x + 2, y - 2, w - 4, 36 - 2 * y);
        for (int i = y + 3; i < 27 - y; i += 2) {
            box(INK, x, i, w, 3);
            line(c, x + 1, i + 2, x + w - 2, i + 1);
            box(hi(c), x + w / 4, i + 1, 3, 1);
        }
        for (int v : new int[]{y, 27 - y}) {
            plate(SLATE, x - 2, v, w + 4, 5);
            box(ICE, x + 1, v + 1, w - 3, 1);
        }
        line(c, x + w - 1, 21 - y / 2, 29, 26);
        box(hi(c), 28, 25, 2, 2);
    }

    private void fiber(String id) {
        int n = id.contains("nano") ? 4 : id.contains("atomic") ? 5 : 3;
        int c = switch (id) {
            case "plant_fiber" -> 0xb3be67;
            case "kevlar_fiber" -> GOLD;
            case "consciousness_thread" -> PINK;
            case "simple_fiber_optic" -> CYAN;
            case "simple_fiber_optic_rough" -> 0x7097b8;
            default -> id.startsWith("preoxidized") ? 0x976748 : id.startsWith("graphitized") ? SLATE : ICE;
        };
        int tie = id.contains("nano") ? GREEN : id.contains("atomic") ? PURPLE : COPPER;
        for (int i = 0; i < n; i++) {
            int d = i * 3 - (n - 1) * 3 / 2;
            int x = 9 + d, y = 10 + d;
            stroke(INK, x, 25, 24, y, 4);
            stroke(c, x, 25, 24, y, 2);
            line(hi(c), 24, y - 1, 27, y - 3);
            line(lo(c), x, 25, x - 2, 29 - (i & 1));
        }
        stroke(INK, 11, 11, 21, 21, 4);
        stroke(tie, 11, 11, 21, 21, 2);
        if (id.equals("simple_fiber_optic") || id.equals("consciousness_thread")) spark(LIGHT, 26, 6, 3);
    }

    private void tubing(boolean fine) {
        int w = fine ? 3 : 5;
        for (int i = 0; i < (fine ? 3 : 2); i++) {
            int offset = i * (w + 2);
            int x = 5 + offset, y = 5 + offset;
            for (int pass = 0; pass < 2; pass++) {
                int c = pass == 0 ? INK : fine ? TEAL : SLATE, t = w + 2 - pass * 2;
                stroke(c, x, 26, x, y + 5, t);
                stroke(c, x, y + 5, x + 5, y, t);
                stroke(c, x + 5, y, 27, y, t);
            }
            line(ICE, x - 1, y + 5, x - 1, 25);
            line(ICE, x + 5, y - 1, 26, y - 1);
            box(INK, 27, y - 1, 2, 2);
        }
    }

    private void pellets(int c) {
        for (int y = 0; y < 3; y++) for (int i = 0; i <= y; i++) {
            int x = 16 - y * 5 + i * 10, v = 8 + y * 8;
            plate(c, x - 5, v - 4, 10, 9);
            oval(hi(c), x - 4, v - 5, 8, 5);
            oval(lo(c), x - 2, v - 4, 4, 3);
            box(LIGHT, x - 3, v - 4, 2, 1);
        }
    }

    private void boule(int c, int grade) {
        // Seed, cylindrical ingot and polished end face.
        stroke(INK, 20, 12, 27, 5, 6);
        stroke(ICE, 20, 12, 27, 5, 4);
        poly(INK, 3, 17, 17, 3, 24, 3, 29, 8, 29, 15, 15, 29);
        poly(lo(c), 4, 18, 18, 4, 24, 4, 28, 9, 28, 14, 14, 28);
        poly(c, 4, 18, 18, 4, 23, 4, 27, 8, 12, 23);
        stroke(hi(c), 7, 18, 20, 5, 3);
        for (int i = 0; i < grade % 3 + 1; i++)
            line(grade < 3 ? INK : grade < 6 ? GOLD : LIGHT, 17 - 3 * i, 6 + 3 * i, 26 - 3 * i, 15 + 3 * i);
        disc(INK, 10, 22, 8);
        disc(hi(c), 10, 22, 7);
        disc(c, 10, 22, 6);
        if (grade < 3) line(hi(c), 6, 24, 11, 18);
        else if (grade < 6) diamond(hi(c), 10, 22, 4, 4);
        else spark(LIGHT, 10, 22, 4);
    }

    private void armor(int c, int n) {
        poly(INK, 2, 9, 16, 2, 30, 9, 27, 23, 16, 30, 5, 23);
        poly(lo(c), 4, 10, 16, 4, 28, 10, 25, 22, 16, 28, 7, 22);
        poly(c, 4, 10, 16, 4, 28, 10, 16, 16);
        poly(hi(c), 4, 10, 16, 4, 20, 6, 8, 12);
        for (int i = 0; i < n; i++) {
            int y = 12 + i * 3;
            stroke(INK, 9, y, 16, y + 4, 3);
            stroke(INK, 16, y + 4, 23, y, 3);
            line(GOLD, 9, y - 1, 16, y + 3);
            line(GOLD, 16, y + 3, 23, y - 1);
        }
        rivet(7, 10);
        rivet(25, 10);
    }

    private void sheet(int c, int n, int mark) {
        for (int i = n - 1; i >= 0; i--) {
            int y = 13 + 4 * i - 2 * (n - 2);
            poly(INK, 1, y - 2, 15, y - 9, 31, y - 2, 31, y + 2, 17, y + 9, 1, y + 2);
            poly(lo(c), 2, y - 1, 15, y - 7, 30, y - 1, 30, y + 1, 17, y + 7, 2, y + 1);
            poly(c, 2, y - 2, 15, y - 8, 30, y - 2, 17, y + 5);
            line(hi(c), 3, y - 2, 16, y + 4);
            if (i > 0) continue;
            for (int j = 0; j <= mark; j++) line(hi(c), 7 + 3 * j, y - 1 - j, 16 + 3 * j, y - 6 + j);
            if (mark == 3) line(lo(c), 10, y - 5, 23, y + 1);
        }
    }

    private void foil(int c, int grade) {
        poly(INK, 3, 6, 21, 2, 30, 10, 27, 25, 8, 30, 2, 22);
        poly(c, 4, 7, 21, 4, 27, 10, 25, 24, 8, 28, 4, 22);
        poly(hi(c), 4, 7, 21, 4, 11, 27, 8, 28, 4, 22);
        poly(lo(c), 19, 5, 27, 9, 23, 25, 12, 27);
        poly(LIGHT, 6, 9, 11, 7, 5, 19);
        poly(c, 19, 4, 28, 10, 18, 13);
        for (int i = 0; i <= grade; i++) line(hi(c), 15 + i * 2, 23, 18 + i * 2, 16);
    }

    private void weave(int c, int step, boolean solid) {
        if (solid) plate(lo(c), 3, 4, 26, 24);
        for (int n = 5; n < 28; n += step) {
            box(INK, n - 1, 4, 3, 24);
            box(c, n, 5, 1, 22);
        }
        for (int y = 5; y < 28; y += step) {
            box(INK, 3, y - 1, 26, 3);
            box(c, 4, y, 24, 1);
            for (int x = 5; x < 28; x += step)
                if (((x + y - 10) / step & 1) == 0) box(hi(c), x, y - 1, 2, 3);
        }
        if (c == PURPLE) {
            spark(LIGHT, 11, 12, 4);
            spark(GOLD, 23, 18, 3);
        }
    }

    private void foam(int c, boolean exotic) {
        poly(INK, 3, 8, 14, 2, 29, 7, 29, 23, 17, 30, 3, 24);
        poly(c, 4, 9, 17, 14, 17, 28, 4, 23);
        poly(lo(c), 17, 14, 28, 8, 28, 22, 17, 28);
        poly(hi(c), 4, 9, 14, 4, 28, 8, 17, 14);
        for (int i = 0; i < 6; i++) {
            int x = 7 + i % 3 * 4, y = 14 + (i / 3) * 6 + i % 3;
            box(lo(c), x, y, 2, 3);
            box(hi(c), x, y + 2, 2, 1);
        }
        if (exotic) for (int i = 0; i < 3; i++) spark(CYAN, 19 + 3 * i, 22 - 3 * i, 2);
    }

    private void heap(int c, int grain) {
        for (int y = 0; y < 4; y++) {
            int half = 3 + y * 3;
            for (int dx = -half; dx <= half; dx += grain) {
                int seed = Artwork.mix(dx + 57 * y);
                int x = Math.min(16 + dx, 30 - grain / 2), v = 10 + 4 * y + (seed & 3);
                box(INK, x - grain / 2, v - 1, grain + 1, 5);
                box(blend(c, hi(c), (seed & 7) / 9.), x - grain / 2, v, grain, 3);
                box(hi(c), x - grain / 2, v, 2, 1);
            }
        }
        if (c == 0xffda5c) spark(LIGHT, 22, 8, 4);
    }

    private void nuggets(int c, boolean hot) {
        for (int i = 0; i < 3; i++) {
            int x = new int[]{14, 9, 21}[i], y = new int[]{9, 21, 19}[i];
            poly(INK, x - 8, y, x - 4, y - 8, x + 5, y - 7, x + 8, y + 2, x + 3, y + 8, x - 6, y + 6);
            poly(lo(c), x - 7, y, x - 3, y - 6, x + 4, y - 6, x + 6, y + 2, x + 2, y + 6, x - 5, y + 5);
            poly(c, x - 7, y, x - 3, y - 6, x + 4, y - 6, x + 1, y + 3);
            line(hi(c), x - 5, y - 1, x - 2, y - 5);
            if (hot) stroke(GOLD, x + 1, y + 4, x + 4, y - 2, 2);
        }
    }

    private void ingot() {
        poly(INK, 1, 18, 5, 12, 21, 6, 28, 9, 31, 16, 13, 26, 2, 23);
        poly(RED, 3, 18, 6, 13, 20, 8, 26, 10, 29, 15, 13, 24, 3, 22);
        poly(GOLD, 5, 15, 21, 8, 26, 10, 12, 18);
        poly(LIGHT, 7, 14, 21, 8, 16, 12);
        line(0xff9231, 13, 22, 27, 15);
        for (int i = 0; i < 3; i++) box(COPPER, 7 + i * 4, 5 - (i & 1) * 3, 2, 3);
    }

    private void adhesive() {
        poly(INK, 3, 21, 20, 4, 28, 12, 12, 29);
        poly(ICE, 5, 21, 20, 6, 26, 12, 12, 27);
        stroke(TEAL, 11, 16, 17, 22, 5);
        stroke(INK, 24, 8, 28, 4, 6);
        stroke(GREEN, 24, 8, 28, 4, 4);
        stroke(DARK, 4, 20, 12, 28, 3);
    }

    private void ribbon() {
        poly(INK, 3, 28, 10, 11, 22, 11, 29, 28, 22, 25, 17, 30, 16, 19, 13, 31, 9, 25);
        poly(RED, 5, 25, 11, 12, 21, 12, 26, 25, 20, 23, 16, 15, 11, 24, 9, 23);
        for (int x : new int[]{9, 23}) {
            ball(PINK, x, 10, 8);
            oval(lo(RED), x - 4, 9, 8, 5);
        }
        ball(RED, 16, 12, 5);
    }

    private void column(int c, boolean taper) {
        stroke(INK, 7, 25, 23, 9, 11);
        stroke(lo(c), 7, 25, 23, 9, 9);
        stroke(c, 7, 24, 23, 8, 6);
        stroke(LIGHT, 6, 22, 21, 7, 2);
        disc(INK, 23, 9, 6);
        disc(hi(c), 23, 9, 5);
        if (taper) {
            disc(DARK, 23, 9, 3);
            stroke(CYAN, 22, 10, 28, 4, 3);
        }
    }
}
