// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

import static dev.gtoceum.artwork.Artwork.blend;
import static dev.gtoceum.artwork.Artwork.mix;
import static java.lang.Math.*;

/** Industrial blocks at two pixels per model unit. Zero is a cutout in the pixel buffer. */
final class IndustrialBlocks {
    private static final int INK = 0x111927, GRAPHITE = 0x304153, STEEL = 0x7793a6, SILVER = 0xc5d8e0;
    private static final int ICE = 0x68e6fc, BRASS = 0xe4a857, GOLD = 0xffd354, WHITE = 0xf3fbff;
    private static final int HASTELLOY = 0x898478, INCONEL = 0x82979a, IRIDIUM = 0xc6d5eb, NEUTRONIUM = 0x494563;

    // A lit pixel has both a dark, unpowered colour and a bright colour on the model's top_all layer.
    // Drawing the design once means opaque clamps and screws mask both colours identically.
    private static final int LIT = 1 << 24;
    private final int[] surface = new int[32 * 32];
    private int rotation;

    static void draw(String key, Graphics2D g) {
        boolean bloom = key.endsWith("_bloom");
        String path = key.substring("block/".length(), bloom ? key.length() - 6 : key.length());
        var tile = new IndustrialBlocks();
        tile.design(path);
        int seed = mix(path.hashCode());
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
            int c = tile.surface[32 * y + x];
            if (c == 0 || bloom && (c & LIT) == 0) continue;
            if ((c & LIT) != 0) c = bloom ? c & 0xffffff : unlit(c);
            else {
                // A very fine brushed finish, with short strokes rather than isolated noisy texels.
                int grain = mix(seed + x / 3 + 17 * y) & 7;
                c = shade(c, (grain - 3.5) * .009);
            }
            g.setColor(new Color(c));
            g.fillRect(x, y, 1, 1);
        }
    }

    static int unlit(int c) {
        return blend(INK, c, .46);
    }

    private static int shade(int c, double amount) {
        return blend(c, amount > 0 ? WHITE : INK, abs(amount));
    }

    private void dot(int c, int x, int y) {
        int index = switch (rotation) {
            case 1 -> x * 32 + 31 - y;
            case 2 -> (31 - y) * 32 + 31 - x;
            case 3 -> (31 - x) * 32 + y;
            default -> y * 32 + x;
        };
        surface[index] = c;
    }

    private void around(Runnable arm) {
        for (rotation = 0; rotation < 4; rotation++) arm.run();
        rotation = 0;
    }

    private void box(int c, int x, int y, int w, int h) {
        for (int j = y; j < y + h; j++) for (int i = x; i < x + w; i++) dot(c, i, j);
    }

    /** Clipped corners, a narrow top bevel and a wider underside. */
    private void slab(int c, int x, int y, int w, int h, int cut) {
        for (int j = 0; j < h; j++) {
            int inset = max(0, cut - min(j, h - 1 - j));
            int row = shade(c, j == 0 ? .39 : j == h - 1 ? -.48 : j < h / 3 ? .08 : j >= h * 2 / 3 ? -.12 : 0);
            box(row, x + inset, y + j, w - 2 * inset, 1);
            dot(shade(c, .24), x + inset, y + j);
            dot(shade(c, -.34), x + w - 1 - inset, y + j);
        }
    }

    private void disc(int c, int radius) {
        for (int i = 0; i < radius; i++) {
            int span = (int) round(sqrt(radius * radius - (i + .5) * (i + .5)));
            box(c, 16 - span, 15 - i, span * 2, 1);
            box(c, 16 - span, 16 + i, span * 2, 1);
        }
    }

    private void diamond(int c, int radius) {
        for (int i = 0; i < radius; i++) {
            box(c, 16 - radius + i, 15 - i, (radius - i) * 2, 1);
            box(c, 16 - radius + i, 16 + i, (radius - i) * 2, 1);
        }
    }

    private void stud(int c, int x, int y) {
        box(INK, x, y, 3, 3);
        box(c, x, y, 2, 2);
        dot(shade(c, .6), x, y);
        dot(shade(c, -.45), x + 1, y + 1);
    }

    private void shell(int c) {
        box(shade(c, -.78), 0, 0, 32, 32);
        slab(c, 1, 1, 30, 30, 2);
        for (int x : new int[]{3, 26}) for (int y : new int[]{3, 26}) stud(shade(c, .23), x, y);
    }

    private static final List<String> VOLTAGE = List.of("ulv", "lv", "mv", "hv", "ev", "iv", "luv", "zpm",
            "uv", "uhv", "uev", "uiv", "uxv", "opv", "max");
    private static final int[] PAINT = {0xb5433a, 0xc3ced8, 0xf48939, 0xf7d54a, 0x737a89,
            0xe6ecff, 0xf398a9, 0x6ad4da, 0x8fdb8c, 0xd782ee, 0x367ffc, 0xa754b5, 0x44a75a, 0xc32d42, 0x5555ff};

    private void design(String path) {
        boolean top = path.endsWith("/top") || path.endsWith("_top");
        String base = path.replaceFirst("(/side|/top|_top)$", "");
        String name = base.substring(base.lastIndexOf('/') + 1);
        int tier = VOLTAGE.indexOf(name.substring(name.lastIndexOf('_') + 1));
        if (tier >= 0) {
            int c = PAINT[tier];
            if (base.contains("/integral_framework/")) truss(c, STEEL);
            else if (base.contains("/wireless_energy_")) wireless(c, base.contains("_transfer_"));
            else if (name.startsWith("component_assembly_line_")) conveyor(c, SILVER);
            else if (name.startsWith("accelerator_rf_")) toroid(GRAPHITE, c, 2);
            else if (name.startsWith("accelerator_electromagnetic_")) winding(c, shade(c, .45), tier - 5);
            else throw new IllegalArgumentException(path);
            grade(tier + 1, c);
        } else if (name.startsWith("abs_")) {
            plastic(dye(name.substring(4, name.length() - 7)), false);
        } else if (path.startsWith("panels/")) {
            panel(name);
        } else if (path.startsWith("coil/")) {
            heatingCoil(name.substring(0, name.indexOf('_')));
        } else if (isWindow(name)) {
            window(name);
        } else {
            casing(name, top);
        }
    }

    // Five TransparentBlock models use optical or containment names instead of the glass suffix.
    private static boolean isWindow(String name) {
        return name.endsWith("_glass") || switch (name) {
            case "antimatter_containment_casing", "hawking_radiation_realignment_focus", "the_solaris_lens",
                 "laser_casing", "spatially_transcendent_gravitational_lens_block" -> true;
            default -> false;
        };
    }

    private static int dye(String dye) {
        return switch (dye) {
            case "black" -> 0x303340;
            case "blue" -> 0x4356b5;
            case "brown" -> 0x88553a;
            case "cyan" -> 0x229ba3;
            case "green" -> 0x5c8234;
            case "grey" -> 0x555d68;
            case "light_bull" -> 0x5fc0ed;
            case "light_grey" -> 0xa4acb0;
            case "lime" -> 0x8fcf46;
            case "magenta" -> 0xcf55c4;
            case "orange" -> 0xf18b35;
            case "pink" -> 0xf598b6;
            case "purple" -> 0x8750c4;
            case "red" -> 0xd33937;
            case "white" -> 0xe2ebee;
            case "yellow" -> 0xf1ca2e;
            default -> throw new IllegalArgumentException(dye);
        };
    }

    /** The three banks of five lights distinguish adjacent tiers even in monochrome. */
    private void grade(int count, int c) {
        int banks = (count + 4) / 5;
        box(INK, 8, 30 - banks * 2, 16, banks * 2 + 1);
        for (int i = 0; i < count; i++) box(shade(c, .48), 9 + i % 5 * 3, 29 - i / 5 * 2, 2, 1);
    }

    // In block registration order. The Amprosium block still points to the neutronium model texture.
    private static final List<String> BOROSILICATE = List.of("", "titanium_", "tungsten_", "hsss_", "naquadah_",
            "tritanium_", "neutronium_", "enderium_", "taranium_", "quarks_", "draconium_", "cosmic_neutronium_");
    private static final int[] GLASS_COLORS = {0xbadfed, 0xd09fe5, 0x6c7282, 0x90b6b2, 0x4e9277, 0xf25975,
            0x64558a, 0x24cab5, 0xd49153, 0x6863d1, 0xb859de, 0x404062};

    private void window(String name) {
        int level = BOROSILICATE.indexOf(name.replace("borosilicate_glass", ""));
        int c = level >= 0 ? GLASS_COLORS[level] : switch (name) {
            case "chemical_grade_glass" -> 0x92e9a2;
            case "accelerator_observation_glass" -> 0x76d6d5;
            case "vacuum_chamber_observation_glass" -> 0x92a5e6;
            case "infinity_glass" -> 0xf4eadd;
            case "omni_purpose_infinity_fused_glass" -> 0xcdb1ff;
            case "fermi_energy_gap_transition_glass" -> 0x7ba0ee;
            case "non_photonic_matter_exclusion_glass" -> 0x505b6b;
            case "electron_permeable_neutronium_coated_glass" -> 0x8f77ce;
            case "rhenium_reinforced_energy_glass" -> 0xe0ad6e;
            case "optical_dynamic_coating_instrument_protective_shield_glass" -> 0x89ead3;
            case "quantum_glass" -> 0x5cbafa;
            case "plasma_field_glass" -> 0xff9671;
            case "electromagnetic_shielding_glass" -> 0x5886a8;
            case "chaos_shielding_glass" -> 0xb54975;
            case "force_field_glass" -> 0x6c71ec;
            case "antimatter_containment_casing" -> 0xe051e6;
            case "laser_casing" -> 0xf9616b;
            case "hawking_radiation_realignment_focus" -> 0xe783b7;
            case "spatially_transcendent_gravitational_lens_block" -> 0x8e8cec;
            case "the_solaris_lens" -> GOLD;
            case "industrial_frameless_glass" -> ICE;
            default -> throw new IllegalArgumentException(name);
        };
        boolean clear = name.equals("industrial_frameless_glass");
        boolean lens = name.contains("lens") || name.contains("focus") || name.equals("laser_casing");
        boolean shield = name.contains("shield") || name.contains("field") || name.contains("containment");
        if (lens) {
            shell(GRAPHITE);
            disc(c, 15);
            disc(shade(c, .6), 14);
            disc(0, 13);
            around(() -> {
                box(WHITE, 14, 2, 4, 1);
                if (name.equals("laser_casing")) box(c, 15, 3, 2, 4);
                else if (name.equals("the_solaris_lens")) box(GOLD, 6, 6, 3, 3);
                else if (name.contains("focus")) box(c, 10, 3, 8, 1);
            });
        } else if (!clear) {
            around(() -> {
                box(shade(c, -.56), 0, 0, 32, 1);
                box(c, 2, 1, 28, 1);
                if (shield) {
                    for (int i = 0; i < 8; i++) box(shade(c, -.36), 2 + i, 9 - i, 2, 2);
                    box(shade(c, .47), 12, 1, 8, 1);
                } else if (name.contains("observation")) {
                    box(GRAPHITE, 0, 0, 6, 3);
                    box(GRAPHITE, 0, 3, 3, 3);
                    stud(c, 1, 1);
                    box(c, 12, 2, 8, 1);
                } else if (level >= 0) {
                    box(shade(c, -.38), 1, 1, 5, 3);
                    box(shade(c, -.38), 1, 4, 3, 2);
                    dot(WHITE, 2, 2);
                    for (int i = 0; i <= level % 4; i++) box(shade(c, .55), 7 + i * 3, 1, 2, 1);
                    for (int i = 0; i < level / 4; i++) box(c, 2 + i * 2, 5 - i * 2, 2, 2);
                } else {
                    box(shade(c, .6), 1, 1, 6, 1);
                }
            });
        }
        int offset = lens || shield ? 4 : 0;
        for (int i = 0; i < 6; i++) {
            int x = offset + i + 5, y = offset + 10 - i;
            box(shade(c, .64), x, y, 2, 1);
            if (i < 3) dot(c, x + 4, y);
            box(shade(c, .26), 30 - x, 31 - y, 2, 1);
        }
    }

    private void heatingCoil(String material) {
        switch (material) {
            case "abyssalalloy" -> winding(0xac7770, 0xff812f, 1);
            case "titansteel" -> winding(0xc93634, 0xff624b, 2);
            case "adamantine" -> winding(0xdfc535, 0xfff34f, 3);
            case "naquadriatictaranium" -> winding(0x275061, 0x39eabb, 4);
            case "starmetal" -> winding(0x4151da, 0x569fff, 5);
            case "infinity" -> winding(0xd6dbee, 0xfff6ef, 6);
            case "hypogen" -> winding(0xe39065, 0xffbc70, 7);
            case "eternity" -> winding(0x8a62d6, 0xd991ff, 8);
            default -> throw new IllegalArgumentException(material);
        }
    }

    private void panel(String name) {
        int n = name.charAt(name.length() - 1) - '0';
        switch (name) {
            case "advanced_assembly_line_unit" -> conveyor(0x7288ab, ICE);
            case "advanced_fusion_coil" -> toroid(STEEL, 0xff9760, 1);
            case "fusion_coil_mk2" -> toroid(0x736981, 0xff68c0, 2);
            case "compressed_fusion_coil" -> toroid(GRAPHITE, 0x69fc94, 3);
            case "advanced_compressed_fusion_coil" -> toroid(0x414277, 0x9a9dff, 4);
            case "compressed_fusion_coil_mk2_prototype" -> toroid(0x855d48, GOLD, 3);
            case "compressed_fusion_coil_mk2" -> toroid(0x604571, 0xf487fe, 5);
            case "improved_superconductor_coil" -> winding(0x83b4bb, ICE, 3);
            case "quantum_force_transformer_coil" -> winding(0xa753a0, 0xff85da, 7);
            case "uruium_coil_block" -> winding(0x7767bf, 0x9982ff, 6);
            case "biocomputer_casing" -> circuit(0x32685e, 0x80ff83);
            case "phase_change_biocomputer_cooling_vents" -> vents(0x507f77, 0x5af0a9);
            case "fission_cooler_component" -> vents(0x4776a5, ICE);
            case "fission_fuel_component" -> rods(0x6c8146, 0xc5ff50, 4);
            case "energy_control_casing_mk1", "energy_control_casing_mk2", "energy_control_casing_mk3",
                 "machining_control_casing_mk1", "machining_control_casing_mk2", "machining_control_casing_mk3" -> {
                int c = PAINT[n + 4];
                if (name.startsWith("energy")) rods(c, GOLD, n + 1);
                else circuit(c, ICE);
                grade(n, c);
            }
            case "space_elevator_power_module_1", "space_elevator_power_module_2", "space_elevator_power_module_3",
                 "space_elevator_power_module_4", "space_elevator_power_module_5" -> {
                int c = PAINT[n + 5];
                rods(blend(c, GRAPHITE, .46), shade(c, .28), n + 1);
                grade(n, c);
            }
            case "space_elevator_support" -> truss(STEEL, ICE);
            case "space_elevator_power_core" -> reactor(STEEL, ICE, 1);
            case "space_engine_nozzle" -> toroid(GRAPHITE, 0x63a5ff, 0);
            case "hyper_core" -> reactor(0x7153a3, 0xf7a0ff, 0);
            case "magic_core" -> jewel(0x7554a4, GOLD);
            case "spacetime_bending_core" -> reactor(0x556e90, 0x59ffe6, 2);
            case "spacetime_continuum_ripper" -> reactor(0x4f386a, 0xff5eae, 3);
            default -> throw new IllegalArgumentException(name);
        }
    }

    /** The conductors cross the block boundary. Porcelain clamps and their ribs stay cold. */
    private void winding(int c, int heat, int grade) {
        box(INK, 0, 0, 32, 32);
        int pitch = grade >= 5 ? 5 : 6;
        int rows = grade >= 5 ? 6 : 5;
        for (int j = 0; j < rows; j++) {
            int y = 1 + j * pitch;
            box(shade(c, -.5), 0, y, 32, pitch - 1);
            box(c, 0, y, 32, pitch - 2);
            box(shade(c, .4), 0, y, 32, 1);
            box(LIT | heat, 0, y + 1, 32, 1);
            if (pitch == 6) box(LIT | blend(c, heat, .5), 0, y + 2, 32, 1);
            box(LIT | shade(heat, .56), 10, y + 1, 5, 1);
            box(shade(c, .65), 12, y, 3, 1);
        }
        int width = 3 + (grade - 1) % 4;
        for (int x : new int[]{3, 29 - width}) {
            box(INK, x - 1, 0, width + 2, 32);
            slab(blend(c, STEEL, .68), x, 0, width, 32, 0);
            for (int y : new int[]{2, 26}) {
                slab(SILVER, x - 1, y, width + 2, 4, 1);
                box(GRAPHITE, x, y + 1, width, 1);
            }
        }
    }

    /** Concentric rings with radial copper windings or, for a nozzle, dark vanes around the hot throat. */
    private void toroid(int c, int light, int type) {
        shell(c);
        disc(INK, 14);
        int inner = type == 0 ? 6 : (type >= 3 ? 5 : 7);
        for (int y = 3; y < 29; y++) for (int x = 3; x < 29; x++) {
            double dx = x - 15.5, dy = y - 15.5, r = hypot(dx, dy);
            if (r >= 13 || r < inner) continue;
            int step = (int) floor(atan2(dy, dx) * (8 + 2 * type) / PI);
            int wire = blend(c, type == 0 ? STEEL : light, .33);
            int color = shade(wire, (step & 1) == 0 ? .19 : -.34);
            if (r > 12) color = shade(c, dx + dy > 0 ? -.25 : .45);
            else if (r < inner + 1 || type > 0 && r > 10 && r < 11.5) color = LIT | light;
            dot(color, x, y);
        }
        disc(INK, inner);
        disc(LIT | shade(light, .56), type == 0 ? 4 : 3);
        if (type != 0) disc(GRAPHITE, 2);
        around(() -> slab(c, 14, 2, 4, 5 + type % 3, 1));
    }

    private void reactor(int c, int light, int type) {
        shell(c);
        if (type == 0 || type == 2) disc(INK, 13);
        else diamond(INK, 14);
        around(() -> {
            for (int j = 0; j < 7; j++) {
                int x = (type >= 2 ? 8 + j : 13);
                box(shade(c, -.36), x, 4 + j, 6, 1);
                box(LIT | light, x + 2, 4 + j, 2, 1);
            }
            slab(shade(c, .23), 13, 1, 6, 4, 1);
        });
        if (type % 2 == 0) {
            disc(INK, 8);
            disc(LIT | light, 7);
            disc(blend(c, INK, .6), 5);
        } else {
            diamond(INK, 9);
            diamond(LIT | light, 8);
            diamond(shade(c, -.59), 6);
        }
        diamond(LIT | shade(light, .63), 3);
    }

    private void rods(int c, int light, int count) {
        shell(c);
        box(INK, 5, 6, 22, 20);
        int stride = 22 / count, start = 16 - stride * count / 2;
        for (int i = 0; i < count; i++) {
            int x = start + i * stride, width = stride - 1;
            slab(blend(c, light, .42), x, 8, width, 16, 0);
            if (width == 3) box(LIT | blend(c, light, .65), x, 13, width, 6);
            box(LIT | light, x + width / 3, 9, max(1, width / 3), 14);
            for (int y : new int[]{7, 22}) slab(SILVER, x, y, width, 3, 0);
        }
        for (int y : new int[]{3, 26}) slab(shade(c, -.23), 7, y, 18, 3, 1);
    }

    private void circuit(int c, int light) {
        shell(c);
        slab(shade(c, -.6), 4, 4, 24, 24, 4);
        around(() -> {
            for (int i = 0; i < 3; i++) {
                int x = 9 + i * 4;
                box(BRASS, x, 6 + i, 1, 6);
                box(LIT | light, x - 1, 5 + i, 3, 2);
                box(SILVER, x, 9, 2, 3);
            }
        });
        box(INK, 10, 10, 12, 12);
        slab(c, 11, 11, 10, 10, 1);
        box(GRAPHITE, 13, 13, 6, 6);
        box(LIT | light, 14, 14, 4, 4);
    }

    private void truss(int c, int light) {
        shell(shade(c, -.36));
        box(INK, 4, 4, 24, 24);
        around(() -> {
            for (int i = 3; i < 16; i++) {
                box(shade(c, -.48), i - 3, i, 7, 1);
                box(c, i - 2, i, 4, 1);
                dot(shade(c, .46), i + 2, i);
            }
            stud(SILVER, 3, 3);
        });
        slab(shade(c, .15), 10, 10, 12, 12, 3);
        box(INK, 13, 13, 6, 6);
        box(LIT | light, 14, 14, 4, 4);
    }

    private void wireless(int c, boolean transfer) {
        shell(blend(c, STEEL, .42));
        disc(INK, 13);
        for (int r = 12; r >= 7; r -= 4) {
            disc(transfer ? shade(c, .25) : c, r);
            disc(INK, r - 2);
        }
        if (transfer) {
            box(INK, 4, 11, 24, 10);
            for (int i = 0; i < 10; i++) {
                int offset = min(i, 9 - i);
                box(c, 9 - offset, 11 + i, 3, 1);
                box(c, 20 + offset, 11 + i, 3, 1);
            }
            box(shade(c, .48), 11, 15, 10, 2);
        } else {
            box(INK, 11, 4, 10, 24);
            diamond(shade(c, .46), 6);
            diamond(c, 4);
            box(WHITE, 15, 15, 2, 2);
        }
    }

    private void conveyor(int c, int light) {
        shell(c);
        box(INK, 0, 7, 32, 18);
        for (int x = 0; x < 32; x += 4) slab(GRAPHITE, x, 10, 3, 12, 0);
        for (int y : new int[]{7, 22}) {
            slab(c, 0, y, 32, 3, 0);
            for (int x = 2; x < 32; x += 8) box(LIT | light, x, y + 1, 4, 1);
        }
        slab(c, 9, 10, 14, 12, 2);
        for (int i = 0; i < 8; i++) box(INK, 13 + min(i, 7 - i), 12 + i, 3, 1);
    }

    private void vents(int c, int light) {
        shell(c);
        box(INK, 4, 6, 24, 20);
        for (int y = 6; y <= 22; y += 4) {
            box(LIT | light, 6, y + 2, 20, 1);
            box(LIT | shade(light, -.32), 9, y + 3, 14, 1);
            slab(shade(c, -.1), 5, y, 22, 2, 0);
        }
    }

    private void casing(String name, boolean top) {
        switch (name) {
            // The connector, magnet, drum and structural blocks have distinct cap and wall UVs.
            case "dyson_deployment_magnet" -> {
                if (top) toroid(0x905d44, GOLD, 1);
                else winding(0xb9794a, GOLD, 3);
            }
            case "dyson_receiver_casing" -> {
                if (top) receiver(GOLD);
                else solar(0xd1924a);
            }
            case "molecular_coil" -> {
                if (top) toroid(STEEL, ICE, 4);
                else winding(0x73bdc5, ICE, 7);
            }
            case "reinforced_wood_casing" -> timber(0xa77045, STEEL, top);
            case "space_elevator_internal_support" -> {
                if (top) socket(STEEL, SILVER);
                else truss(STEEL, GOLD);
            }
            case "space_elevator_module_base" -> {
                // The side also covers all six faces of high-strength concrete.
                if (top) truss(0x979b9d, GRAPHITE);
                else masonry(0x989995, 1);
            }
            case "speeding_pipe" -> {
                if (top) socket(0x518c9d, ICE);
                else pipe(0x518c9d, ICE, 1);
            }
            case "stabilized_naquadah_water_plant_casing" -> {
                if (top) socket(0x486865, ICE);
                else tank(0x486865, ICE);
            }

            case "boron_carbide_ceramic_radiation_resistant_mechanical_cube" -> masonry(0x4d4c58, 2);
            case "calcium_oxide_ceramic_anti_metal_corrosion_mechanical_block" -> masonry(0xebe3c9, 2);
            case "cobalt_oxide_ceramic_strong_thermally_conductive_mechanical_block" -> masonry(0x4565a7, 2);
            case "lithium_oxide_ceramic_heat_resistant_shock_resistant_mechanical_cube" -> masonry(0xe5aeaa, 2);
            case "magnesium_oxide_ceramic_high_temperature_insulation_mechanical_block" -> masonry(0xc8cfdb, 2);
            case "strontium_carbonate_ceramic_ray_absorbing_mechanical_cube" -> masonry(0xe4bfaf, 2);
            case "titanium_nitride_ceramic_impact_resistant_mechanical_block" -> masonry(0xcf9b49, 2);
            case "zirconia_ceramic_high_strength_bending_resistance_mechanical_block" -> masonry(0xc6e0e2, 2);
            case "heat_insulation_tile_casing" -> masonry(0xada293, 4);
            case "insulation_tile_mechanical_block" -> masonry(0xc2b490, 4);
            case "spacecraft_thermal_shielding_casing" -> masonry(0x464c57, 4);
            case "inner_lining_of_smelting_furnace_casing" -> bricks(0x8d5141);
            case "creep_resistant_smelting_casing" -> bricks(0xb87952);
            case "mc_nylon_tensile_mechanical_shell" -> plastic(0x9cb0bb, true);
            case "pbi_radiation_resistant_mechanical_enclosure" -> plastic(0x886548, true);
            case "peek_wear_resistant_mechanical_housing" -> plastic(0xb8ab88, true);
            case "pi_high_temperature_insulation_mechanical_housing" -> plastic(0xd68740, true);
            case "pps_corrosion_resistant_mechanical_housing" -> plastic(0x49636e, true);
            case "pvc_plastic_mechanical_housing" -> plastic(0xd9dee1, true);
            case "reinforced_epoxy_resin_mechanical_housing" -> plastic(0x699b79, true);
            case "brass_reinforced_wooden_casing" -> timber(0x9b6138, BRASS, false);
            case "infused_gold_reinforced_wooden_casing" -> timber(0x573e39, GOLD, false);
            case "aluminum_alloy_2090_leather_covered_mechanical_block" -> leather(0x925942, SILVER);
            case "aluminum_alloy_8090_leather_covered_mechanical_block" -> leather(0x583e38, STEEL);

            case "aluminium_bronze_casing" -> metal(0xd29554, SILVER);
            case "original_bronze_casing" -> metal(0xad6741, BRASS);
            case "hastelloy_n_75_casing" -> metal(HASTELLOY, SILVER);
            case "inconel_625_casing" -> metal(INCONEL, BRASS);
            case "naquadah_alloy_casing" -> metal(0x465954, 0x6db88c);
            case "neutronium_casing" -> metal(NEUTRONIUM, 0xbab2ef);
            case "iridium_casing" -> metal(IRIDIUM, 0x8592bd);
            case "red_steel_casing" -> metal(0x9a4549, 0xd6895b);
            case "titanium_alloy_tb6_mechanical_block" -> metal(0x978aab, SILVER);
            case "lafium_mechanical_casing" -> metal(0x476661, BRASS);
            case "pikyonium_machine_casing" -> metal(0x879659, GOLD);
            case "engineering_mechanical_casing" -> metal(0x607d91, BRASS);
            case "precision_processing_mechanical_casing" -> {
                metal(0x96afb8, 0x428a96);
                for (int i = 0; i < 7; i++) box(GRAPHITE, 9 + i * 2, 23, 1, i % 3 == 0 ? 3 : 2);
            }
            case "stainless_steel_corrosion_resistant_casing" -> metal(0xafc1c5, 0x5c7c8f);
            case "oxidation_resistant_hastelloy_n_mechanical_casing" -> metal(0x72695f, 0xcf8862);
            case "antifreeze_heatproof_machine_casing" -> metal(0x6893b6, 0xeb8454);
            case "multi_functional_casing" -> metal(0x62767c, 0x90becd);
            case "process_machine_casing" -> metal(0x808389, GRAPHITE);
            case "biological_mechanical_casing" -> metal(0x77a68e, 0xdaf794);
            case "space_elevator_mechanical_casing" -> metal(0x718399, 0xefa735);
            case "spacecraft_sealing_casing" -> metal(0xc6c7ba, 0xdb6535);
            case "naquadah_reinforced_plant_casing" -> metal(0x4e6e64, ICE);
            case "sterile_water_plant_casing" -> metal(0xc0dcdf, 0x459ac7);
            case "inert_neutralization_water_plant_casing" -> metal(0x85b3aa, SILVER);
            case "spacetime_assembly_line_casing" -> metal(0x595580, 0xef92cb);
            case "infused_gold_casing" -> metal(0xe3ac47, 0xffef9b);
            case "gold_block" -> plastic(0xf3bd39, false);

            case "accelerator_protection_casing" -> armor(0x586880, GOLD);
            case "vacuum_chamber_protection_casing" -> armor(0x8f9da5, ICE);
            case "blackbody_radiation_protection_mechanical_housing" -> shielding(0x30323b, 0xae7248);
            case "composite_armor_protective_layer" -> armor(0x666f70, GRAPHITE);
            case "degenerate_rhenium_constrained_casing" -> armor(0x78625c, 0xfaa066);
            case "extreme_density_casing" -> armor(0x36324c, 0x9183c8);
            case "extreme_strength_tritanium_casing" -> armor(0x9e4657, SILVER);
            case "fission_reactor_casing" -> shielding(0x657165, 0xd5d64d);
            case "fusion_casing_mk4" -> armor(0x476173, 0x73e7f0);
            case "fusion_casing_mk5" -> armor(0x5e4e89, 0xf185ec);
            case "high_pressure_resistant_casing" -> armor(0x677680, 0x638cac);
            case "neutronium_stable_casing" -> armor(NEUTRONIUM, SILVER);
            case "pressure_containment_casing" -> armor(0x657780, BRASS);
            case "pressure_resistant_housing_mechanical_block" -> armor(0x5e758c, SILVER);
            case "radiation_absorbent_casing" -> shielding(0x526054, GOLD);
            case "reinforced_sterile_water_plant_casing" -> armor(0x92c2cd, 0xb9f7fb);
            case "shielded_accelerator" -> armor(0x343957, 0xff8665);
            case "singularity_reinforced_stellar_shielding_casing" -> armor(0x313246, 0xc275ba);
            case "spacecraft_dynamic_protective_mechanical_casing" -> armor(0xabb1ae, 0xdc803a);
            case "stable_base_casing" -> armor(0x667581, 0x334051);
            case "strengthen_the_base_block" -> armor(0x887e74, 0x564740);
            case "titanium_alloy_protective_mechanical_block" -> armor(0x9186a3, 0x647291);
            case "tungsten_alloy_impact_resistant_casing" -> armor(0x565967, 0x97a8ae);
            case "tungsten_alloy_radiation_shielding_mechanical_block" -> shielding(0x484958, 0xdec467);
            case "stellar_containment_casing" -> armor(0x3f3546, 0xffa14c);
            case "aluminum_alloy_7050_support_casing" -> truss(0xb1c4c9, BRASS);
            case "boundless_gravitationally_severed_structure_casing" -> truss(0x50325b, 0xdb9efa);
            case "high_strength_support_mechanical_casing" -> truss(0x5d7892, 0xff9442);
            case "load_bearing_structural_steel_casing" -> truss(0x5a6064, SILVER);
            case "titanium_alloy_internal_frame" -> truss(0x9d91b2, GOLD);
            case "wireless_energy_tower_frame" -> truss(0x426a86, ICE);
            case "spacetime_structure_maintenance_casing" -> truss(0x575c84, 0xbfacff);

            case "hastelloy_n_75_gearbox" -> gear(HASTELLOY, BRASS);
            case "inconel_625_gearbox" -> gear(INCONEL, SILVER);
            case "machine_casing_gearbox_iridium" -> gear(IRIDIUM, 0x7f82b2);
            case "neutronium_gearbox" -> gear(NEUTRONIUM, 0xb9a4c7);
            case "machine_casing_grinding_head" -> gear(GRAPHITE, STEEL);
            case "create_casing" -> gear(0x9c6c47, BRASS);
            case "manipulator" -> jaws(0x9c95ae, GOLD, 4);
            case "hastelloy_n_75_pipe" -> pipe(HASTELLOY, SILVER, 2);
            case "inconel_625_pipe" -> pipe(INCONEL, BRASS, 2);
            case "machine_casing_pipe_iridium" -> pipe(IRIDIUM, 0x8275bf, 2);
            case "neutronium_pipe_casing" -> pipe(NEUTRONIUM, SILVER, 2);
            case "chemical_corrosion_resistant_pipe_casing" -> pipe(0x67a599, GOLD, 2);
            case "compressor_pipe_casing" -> pipe(0x9f8064, STEEL, 3);
            case "coolant_pip_casing" -> pipe(0x4c7fa6, ICE, 3);
            case "high_pressure_pipe_casing" -> pipe(0x646e75, 0xff9046, 1);
            case "low_temperature_fuel_pip" -> pipe(0xa1b8ca, 0x4ea7f0, 2);
            case "oil_gas_transportation_pipe_casing" -> pipe(0x655951, BRASS, 1);
            case "quark_pipe" -> pipe(0x675692, 0xea77ff, 3);
            case "solar_heat_collector_pipe_casing" -> pipe(0xb26937, GOLD, 3);
            case "high_strength_support_spindle" -> pipe(0x81939e, SILVER, 1);
            case "high_strength_space_elevator_cable" -> pipe(0x465665, GOLD, 4);
            case "electric_power_transmission_casing" -> pipe(0xb4653d, GRAPHITE, 4);
            case "accelerated_pipeline" -> rail(0x6b8da5, ICE);
            case "accelerator_magnetic_constrained_rail_casing" -> rail(0x485368, 0x70d8ff);
            case "vacuum_chamber_beam_block" -> rail(STEEL, 0xff6e77);
            case "high_pressure_gas_storage_tanks_casing" -> tank(0x687887, GOLD);
            case "low_temperature_fuel_tank_casing" -> tank(0x9bbace, 0x498ac3);
            case "flocculation_casing" -> tank(0x618b8c, 0xa8edce);
            case "flotation_cell" -> tank(0x537287, 0x78daf6);
            case "ozone_casing" -> tank(0x747cb0, 0xb1f2fa);
            case "module_connector" -> socket(0x857769, GOLD);
            case "spacecraft_docking_casing" -> socket(0xb3b4b0, 0xff923d);
            case "hollow_casing" -> socket(STEEL, GRAPHITE);
            case "restraint_device" -> jaws(0x554b5b, 0xe36462, 1);
            case "law_filter_casing" -> vents(SILVER, 0xc8f8ff);
            case "heat_sink_casing" -> vents(0x816458, 0xea8d4d);
            case "laser_cooling_casing" -> vents(0x698da3, ICE);
            case "stainless_evaporation_casing" -> vents(0x9eb6ba, SILVER);
            case "supercritical_turbine_casing" -> vents(0x455a6b, 0x83ceca);
            case "steam_assembly_block" -> conveyor(0xb37548, GOLD);
            case "machine_casing_circuit_assembly_line" -> conveyor(0x50836b, 0x79ffb0);
            case "spacetime_assembly_line_unit" -> conveyor(0x675989, 0xee83ff);
            case "energetic_photovoltaic_block" -> solar(0xe6853b);
            case "pulsating_photovoltaic_block" -> solar(0x55b3ad);
            case "vibrant_photovoltaic_block" -> solar(0xafe745);
            case "chain_command_block_broken" -> broken(0x52ac95);
            case "command_block_broken" -> broken(0xd9935b);
            default -> advanced(name);
        }
    }

    private void advanced(String name) {
        switch (name) {
            case "alfsteel_casing" -> floral(0xd5873e, 0xffe9a4);
            case "elementium_casing" -> floral(0xd6639e, 0xffc2e0);
            case "gaiasteel_casing" -> floral(0x565073, 0x80ffc2);
            case "manasteel_casing" -> floral(0x417fcb, 0xb3f5ff);
            case "terrasteel_casing" -> floral(0x549941, 0xd5ff84);
            case "orichalcos_casing" -> jewel(0x3c9585, 0x86ffe9);
            case "awakened_draconium_casing" -> jewel(0x9a3c26, 0xff9c35);
            case "draconium_block_charged" -> jewel(0x6a3692, 0xdb75ff);
            case "echo_casing" -> jewel(0x29545a, 0x69f4c2);
            case "essence_block" -> jewel(0x58ac5c, 0xb8ff6f);
            case "heretical_mechanical_casing" -> jewel(0x6c3948, 0xfa7561);
            case "source_fiber_mechanical_casing" -> jewel(0x6164a3, 0xeba0ff);
            case "source_stone_casing" -> jewel(0x786694, 0xcd89ff);
            case "spell_prism_casing" -> jewel(0x9d6ac3, 0x66f5ff);
            case "transmutation_catalyst" -> jewel(0x434e72, GOLD);
            case "blaze_casing" -> {
                jewel(0xa24928, 0xffb536);
                around(() -> {
                    for (int i = 0; i < 6; i++) box(LIT | 0xff7745, 5 + i, 11 - i, 2, 1);
                });
            }
            case "cold_ice_casing" -> jewel(0x549dc9, 0x94faff);

            case "anti_entropy_computer_condensation_matrix" -> circuit(0x547891, ICE);
            case "graviton_computer_casing" -> circuit(0x614f82, 0xc88aff);
            case "bioactive_mechanical_casing" -> circuit(0x508766, 0xadf54f);
            case "compressor_controller_casing" -> control(0x827768, GOLD);
            case "dyson_control_casing" -> control(0x5a4c42, 0xff974f);
            case "enhance_hyper_mechanical_casing" -> circuit(0x434064, 0x859efa);
            case "hyper_mechanical_casing" -> circuit(0x565c70, 0x8ee8cc);
            case "magtech_casing" -> circuit(0x6f618f, GOLD);
            case "precision_machining_control_casing" -> control(0xafc7cc, 0x50d4ae);
            case "smelting_control_casing" -> control(0x936655, 0xff7252);
            case "space_station_control_casing" -> control(0xb1b7bd, 0x57bdf4);
            case "three_proof_computer_casing" -> circuit(0x738487, 0x9ae375);
            case "create_hpca_component" -> circuit(0xad7952, 0xffdb9a);
            case "cosmic_detection_receiver_material_ray_absorbing_array" -> receiver(0xbb98ff);
            case "sensor_protective_cover_casing" -> receiver(0x8ec6cf);
            case "bubble_chamber_detector_block" -> detector(ICE, 0);
            case "cloud_chamber_detector_block" -> detector(0xbecfff, 1);
            case "multi_wire_proportional_chamber_detector_block" -> detector(BRASS, 2);
            case "scintillation_counter_detector_block" -> detector(0x9cffa6, 3);
            case "leptonic_charge" -> rods(0x735988, 0xde90ff, 3);
            case "naquadria_charge" -> rods(0x395a4f, 0x84ff8c, 3);
            case "quantum_chromodynamic_charge" -> rods(0x3c538e, 0x83dcff, 3);
            case "plasma_heater_casing" -> rods(0x793e4d, 0xff6857, 4);
            case "dyson_deployment_casing" -> solar(0xb39c83);

            case "accelerator_particle_constrained_casing" -> toroid(0x5b6877, 0x9feaff, 3);
            case "accelerator_particle_instant_condensation_casing" -> toroid(0x586583, 0x9798ff, 4);
            case "dyson_control_toroid" -> toroid(0x875636, 0xffcb58, 2);
            case "optical_resonance_chamber" -> toroid(0x405a72, 0x88fff7, 1);
            case "high_energy_laser_emitter" -> toroid(0x725359, 0xff494c, 0);
            case "high_energy_ultraviolet_emitter_casing" -> toroid(0x513e73, 0xbd6aff, 0);
            case "laser_trap_casing" -> toroid(0x483b49, 0xff4a7c, 5);
            case "central_graviton_flow_modulator" -> toroid(0x5a5373, 0x9ce9ff, 5);
            case "medial_graviton_flow_modulator" -> toroid(0x5a5373, 0xa491ff, 3);
            case "remote_graviton_flow_modulator" -> toroid(0x5a5373, 0xe494ff, 1);
            case "transcendentally_amplified_magnetic_confinement_casing" -> toroid(0x4c375a, 0xff84d2, 4);

            case "aggregatione_core" -> reactor(0x467575, 0x70ffd3, 0);
            case "annihilate_core" -> reactor(0x743a45, 0xff6762, 2);
            case "celestial_matter_guidance_casing" -> reactor(0x5d567a, GOLD, 1);
            case "chaos_tuning_casing" -> reactor(0x392f45, 0xf55783, 2);
            case "dimension_connection_casing" -> reactor(0x465482, ICE, 0);
            case "dimension_injection_casing" -> reactor(0x67629c, 0x86ffd2, 2);
            case "dimensionally_transcendent_casing" -> reactor(0x494877, 0xf3a0ff, 3);
            case "dyson_deployment_core" -> reactor(0x8d543b, 0xffcf6e, 0);
            case "graviton_field_constraint_casing" -> reactor(0x5a4776, 0xe27dfb, 0);
            case "molecular_casing" -> {
                reactor(0x527286, 0x7df4ff, 1);
                around(() -> box(LIT | 0x7df4ff, 8, 8, 3, 3));
            }
            case "phase_space_stabilization_casing" -> reactor(0x37515f, 0x6ef5d6, 1);
            case "quark_exclusion_casing" -> reactor(0x784866, 0xfc84e7, 3);
            case "sps_casing" -> reactor(0x455465, 0xb554ff, 2);
            case "the_chaos_casing" -> reactor(0x391f33, 0xff4967, 3);
            case "the_end_casing" -> reactor(0x242739, 0xbe72fd, 1);
            case "the_origin_casing" -> reactor(0xc2cada, 0xffebae, 1);
            case "containment_field_generator" -> reactor(0x49646d, 0xb3ffff, 0);
            case "dimension_creation_casing" -> reactor(0x695989, 0x9c87ff, 2);
            case "dimensional_bridge_casing" -> reactor(0x41446d, 0xbc95ff, 1);
            case "dimensional_stability_casing" -> reactor(0x675584, 0x9889ff, 0);
            case "gravity_stabilization_casing" -> reactor(0x455676, 0x7594fd, 1);
            case "neutronium_active_casing" -> reactor(NEUTRONIUM, 0xdccfff, 0);
            case "spacetime_compression_field_generator" -> reactor(0x5a478a, 0xe6a5ff, 2);
            case "stellar_energy_siphon_casing" -> reactor(0x62475b, 0xff9153, 3);
            default -> throw new IllegalArgumentException(name);
        }
    }

    private void metal(int c, int trim) {
        shell(c);
        slab(shade(c, -.35), 4, 4, 24, 24, 5);
        slab(c, 5, 5, 22, 22, 5);
        around(() -> {
            box(shade(c, -.38), 11, 1, 10, 3);
            box(trim, 12, 1, 8, 2);
            box(shade(trim, .46), 12, 1, 8, 1);
        });
    }

    private void armor(int c, int trim) {
        box(shade(c, -.72), 0, 0, 32, 32);
        slab(trim, 0, 12, 32, 8, 0);
        for (int y : new int[]{1, 17}) {
            slab(c, 1, y, 30, 14, 3);
            for (int x : new int[]{4, 25}) stud(STEEL, x, y + 5);
        }
        slab(shade(c, -.55), 7, 6, 18, 20, 4);
        slab(shade(c, .13), 8, 7, 16, 18, 4);
        for (int x = 11; x < 23; x += 4) for (int i = 0; i < 3; i++) box(trim, x - i, 15 + i, 2, 1);
    }

    private void shielding(int c, int trim) {
        shell(c);
        disc(INK, 12);
        disc(trim, 11);
        for (int y = 7; y < 25; y++) for (int x = 7; x < 25; x++) {
            double dx = x - 15.5, dy = y - 15.5;
            if (dx * dx + dy * dy < 81 && cos(3 * atan2(dx, dy)) > 0) dot(INK, x, y);
        }
        disc(trim, 4);
        disc(INK, 2);
    }

    private void jaws(int c, int trim, int gap) {
        shell(c);
        box(INK, 2, 7, 28, 18);
        slab(STEEL, 0, 13, 32, 6, 0);
        for (int x : new int[]{10 - gap, 16 + gap}) {
            slab(trim, x, 8, 6, 16, 1);
            stud(c, x + 2, 14);
        }
    }

    private void plastic(int c, boolean ribs) {
        box(shade(c, -.57), 0, 0, 32, 32);
        slab(c, 1, 1, 30, 30, 3);
        slab(shade(c, -.23), 3, 3, 26, 26, 3);
        slab(c, 4, 4, 24, 24, 3);
        box(shade(c, .32), 6, 5, 9, 1);
        box(shade(c, .24), 5, 6, 2, 2);
        if (ribs) for (int x : new int[]{2, 25}) for (int y = 8; y < 25; y += 4) {
            slab(shade(c, -.24), x, y, 5, 3, 0);
        }
    }

    private void bricks(int c) {
        box(shade(c, -.62), 0, 0, 32, 32);
        for (int y = 0; y < 32; y += 8) {
            for (int x = -(y % 16); x < 32; x += 16) {
                int left = max(0, x), right = min(32, x + 15);
                slab(c, left, y, right - left, 7, 0);
                if (x < 0) box(c, 0, y + 1, 1, 5);
                if (x + 15 > 32) box(c, 31, y + 1, 1, 5);
            }
        }
    }

    private void masonry(int c, int rows) {
        box(shade(c, -.62), 0, 0, 32, 32);
        int size = 32 / rows;
        for (int y = 0; y < 32; y += size) for (int x = 0; x < 32; x += size) {
            slab(shade(c, ((x + y) / size % 2) * -.06), x, y, size - 1, size - 1, rows == 1 ? 0 : 1);
        }
        if (rows == 1) for (int i = 0; i < 65; i++) {
            int bits = mix(i + c);
            box(shade(c, (bits & 1) == 0 ? .2 : -.17), 1 + (bits >>> 1) % 29, 1 + (bits >>> 9) % 29, 2, 1);
        }
    }

    private void timber(int c, int trim, boolean end) {
        box(shade(c, -.62), 0, 0, 32, 32);
        if (end) {
            for (int i = 2; i < 16; i += 3) slab(c, i, i, 32 - 2 * i, 32 - 2 * i, 1);
        } else {
            for (int y = 0; y < 32; y += 8) {
                slab(c, 0, y, 32, 7, 0);
                for (int i = 0; i < 5; i++) {
                    int bits = mix(c + y + i);
                    box(shade(c, i % 2 == 0 ? -.22 : .16), (bits >>> 1) % 24, y + i + 1, 3 + (bits & 3), 1);
                }
            }
        }
        for (int x : new int[]{1, 26}) {
            slab(trim, x, 0, 5, 32, 0);
            if (end) slab(trim, 0, x, 32, 5, 0);
        }
        for (int x : new int[]{2, 27}) for (int y : new int[]{2, 27}) stud(SILVER, x, y);
    }

    private void leather(int c, int trim) {
        shell(trim);
        slab(c, 4, 4, 24, 24, 4);
        around(() -> {
            for (int x = 9; x < 24; x += 3) box(shade(c, .48), x, 6, 2, 1);
        });
    }

    private void pipe(int c, int trim, int count) {
        box(INK, 0, 0, 32, 32);
        int stride = 24 / count, width = stride - 2;
        for (int i = 0; i < count; i++) {
            int x = 5 + i * stride;
            for (int j = 0; j < width; j++) {
                double u = (j + .5) / width;
                box(shade(c, u < .15 ? -.32 : u < .35 ? .41 : u < .63 ? .08 : u < .8 ? -.17 : -.52), x + j, 0, 1, 32);
            }
        }
        for (int x : new int[]{0, 28}) slab(GRAPHITE, x, 0, 4, 32, 0);
        for (int y : new int[]{2, 24}) {
            slab(trim, 0, y, 32, 6, 1);
            for (int x : new int[]{2, 27}) stud(SILVER, x, y + 1);
        }
    }

    private void tank(int c, int light) {
        pipe(c, STEEL, 1);
        slab(GRAPHITE, 12, 7, 8, 18, 2);
        box(INK, 14, 9, 4, 14);
        box(light, 14, 13, 4, 10);
        box(shade(light, .62), 14, 13, 4, 1);
        for (int y = 11; y < 23; y += 3) box(SILVER, 17, y, 2, 1);
    }

    private void rail(int c, int light) {
        box(INK, 0, 0, 32, 32);
        for (int y = 1; y < 32; y += 8) slab(GRAPHITE, 0, y, 32, 6, 0);
        for (int x : new int[]{3, 21}) {
            slab(c, x, 0, 8, 32, 0);
            box(LIT | light, x + 3, 0, 2, 32);
            for (int y : new int[]{4, 24}) slab(SILVER, x - 1, y, 10, 4, 1);
        }
    }

    private void socket(int c, int trim) {
        shell(c);
        disc(INK, 13);
        disc(shade(c, .22), 12);
        disc(trim, 10);
        disc(GRAPHITE, 8);
        disc(INK, 6);
        around(() -> stud(SILVER, 15, 4));
    }

    private void gear(int c, int trim) {
        shell(c);
        disc(INK, 14);
        around(() -> {
            slab(trim, 13, 3, 6, 5, 1);
            slab(trim, 6, 6, 5, 5, 1);
        });
        disc(shade(trim, .35), 10);
        disc(trim, 9);
        disc(shade(c, -.58), 7);
        slab(c, 11, 11, 10, 10, 3);
        box(INK, 14, 14, 4, 4);
    }

    private void floral(int c, int light) {
        jewel(c, light);
        around(() -> {
            for (int i = 0; i < 7; i++) {
                int w = min(i, 6 - i);
                box(shade(c, -.34), 5 + i - w, 5 + i, 2 + w * 2, 1);
                box(shade(light, -.21), 5 + i - w, 5 + i, 1 + w, 1);
            }
        });
    }

    private void jewel(int c, int light) {
        shell(c);
        around(() -> {
            for (int i = 0; i < 8; i++) box(shade(c, -.46), 3 + i, 12 - i, 3, 1);
            box(shade(light, -.25), 14, 2, 4, 2);
            box(shade(c, -.43), 15, 4, 2, 5);
        });
        diamond(shade(c, -.62), 11);
        diamond(shade(light, -.21), 9);
        diamond(shade(c, -.52), 8);
        diamond(LIT | light, 6);
        for (int i = 0; i < 5; i++) box(LIT | shade(light, .5), 15 - i, 11 + i, 1 + i, 1);
        box(LIT | WHITE, 14, 13, 2, 2);
    }

    private void control(int c, int light) {
        shell(c);
        slab(GRAPHITE, 4, 6, 24, 20, 2);
        box(INK, 6, 8, 20, 9);
        for (int i = 0; i < 6; i++) {
            box(i == 5 ? 0xf56b55 : light, 7 + i * 3, 14 - i, 2, 2 + i);
        }
        for (int x = 7; x < 25; x += 5) {
            box(INK, x, 19, 3, 5);
            box(x == 7 ? light : SILVER, x, x % 2 == 0 ? 21 : 19, 3, 2);
        }
    }

    private void solar(int c) {
        shell(c);
        int cell = blend(0x1b316c, c, .18);
        box(INK, 3, 3, 26, 26);
        for (int y = 4; y < 28; y += 6) for (int x = 4; x < 28; x += 8) {
            slab(cell, x, y, 7, 5, 1);
            box(blend(cell, c, .74), x + 3, y, 1, 5);
        }
        for (int x : new int[]{3, 27}) box(c, x, 4, 2, 24);
    }

    private void receiver(int c) {
        shell(GRAPHITE);
        disc(INK, 14);
        disc(shade(c, -.41), 13);
        disc(shade(c, -.2), 10);
        disc(shade(c, .19), 7);
        around(() -> {
            for (int i = 0; i < 9; i++) box(GRAPHITE, 7 + i, 7 + i, 2, 1);
        });
        disc(INK, 4);
        disc(c, 3);
        box(WHITE, 14, 14, 2, 2);
    }

    private void detector(int c, int type) {
        shell(STEEL);
        slab(GRAPHITE, 4, 4, 24, 24, 3);
        box(INK, 6, 7, 20, 18);
        for (int i = 0; i < 18; i++) {
            int x = 7 + i, y = 9 + i * i / 23;
            switch (type) {
                case 0 -> {
                    if (i % 4 == 0) {
                        box(c, x, y, 3, 3);
                        dot(INK, x + 1, y + 1);
                    }
                }
                case 1 -> box(shade(c, (i % 3 - 1) * .21), x, y, 1, 3);
                case 2 -> {
                    if (i % 3 == 0) box(c, x, 8, 1, 16);
                    dot(WHITE, x, y);
                }
                case 3 -> {
                    if (i % 3 == 0) {
                        int height = (mix(i) & 7) + 5;
                        box(c, x, 23 - height, 2, height);
                    }
                }
            }
        }
    }

    private void broken(int c) {
        shell(c);
        slab(shade(c, -.64), 5, 5, 22, 22, 4);
        for (int i = 0; i < 10; i++) box(c, 9 + min(i, 9 - i), 11 + i, 3, 1);
        box(c, 16, 19, 6, 2);
        for (int i = 0; i < 24; i++) {
            int x = 24 - i / 2 + (i / 3 % 2) * 2;
            box(shade(c, .16), x, i, 4, 1);
            box(INK, x, i, 3, 1);
            if (i > 8 && i < 18) box(INK, x + i - 8, i, 3, 1);
        }
    }
}
