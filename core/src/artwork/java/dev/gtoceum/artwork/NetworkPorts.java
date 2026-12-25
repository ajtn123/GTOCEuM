// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;

/** ME connections, computation racks and the two kinds of magic carried by hatches. */
final class NetworkPorts extends PartFaces {
    NetworkPorts(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        switch (id) {
            case "source_input_hatch", "source_output_hatch", "mana_input_hatch", "mana_output_hatch",
                    "mana_extract_hatch" -> magicPort(id);
            case "mana_machine_hull", "mana_generator", "mana_to_source_converter", "primitive_magic_energy",
                    "super_mana_tank", "me_mana_interface", "exp_obelisk" -> magic(id);
            case "me_grid_supply", "me_teleportation_endpoint", "me_wireless_connection_machine",
                    "data_form_testing_me_interface", "intelligent_scanning_me_proxy", "performance_monitor" -> me(id);
            case "pattern_frame" -> frame();
            case "molecular_assembly_factory_pattern_hatch", "molecular_assembly_factory_pull_pattern_hatch",
                    "me_catalyst_pattern_buffer_v2", "me_wildcard_pattern_buffer_v2",
                    "me_craft_pattern_part_machine" -> pattern(id);
            case "nich_computing_components", "gwca_computing_components", "stellar_computing_components",
                    "nich_empty_component", "gwca_empty_component", "nich_bridge_component" -> rack(id);
            default -> { return false; }
        }
        return true;
    }

    private void magicPort(String id) {
        boolean source = id.startsWith("source");
        boolean extract = id.equals("mana_extract_hatch");
        boolean input = !id.endsWith("_output_hatch");
        int c = source ? PURPLE : CYAN;
        mount(source ? 0x7a5679 : 0x487879);
        if (source) gem(16, 17);
        else {
            disc(INK, 16, 17, 7);
            droplet(c, 16, 19, 4);
        }
        if (extract) {
            // An open scoop under the drop indicates an active pull from an adjacent store.
            for (int x : new int[]{8, 24}) {
                box(ICE, x - 1, 12, 2, 6);
                poly(GREEN, x - 3, 16, x + 3, 16, x, 20);
            }
            box(LIGHT, 10, 24, 12, 2);
            for (int x : new int[]{8, 22}) box(LIGHT, x, 21, 2, 4);
        } else {
            for (int side : new int[]{1, -1}) chevron(input ? GREEN : GOLD, 16 + side * 9, 17, input ? -side : side);
            box(c, 12, 24, 8, 2);
        }
    }

    private void gem(int x, int y) {
        diamond(GOLD, x, y, 6, 7);
        diamond(0x8559d8, x, y, 5, 6);
        poly(PURPLE, x, y - 6, x, y + 5, x - 5, y);
        diamond(LIGHT, x, y - 1, 2, 3);
    }

    private void magic(String id) {
        switch (id) {
            case "mana_machine_hull" -> {
                mount(TEAL);
                box(0x174652, 7, 10, 18, 15);
                for (int x : new int[]{8, 22}) {
                    box(GOLD, x, 12, 2, 11);
                    box(hi(TEAL), x, 14, 2, 7);
                }
                diamond(TEAL, 16, 17, 6, 7);
                diamond(DARK, 16, 17, 4, 5);
                box(CYAN, 15, 16, 2, 3);
            }
            case "mana_generator" -> {
                mount(0x397b87);
                disc(TEAL, 16, 17, 8);
                disc(INK, 16, 17, 6);
                for (int x : new int[]{7, 22}) box(CYAN, x, 15, 3, 4);
                bolt(GOLD, 16, 17);
            }
            case "primitive_magic_energy" -> {
                mount(0x745b66);
                diamond(PINK, 16, 15, 6, 6);
                diamond(LIGHT, 16, 15, 3, 3);
                box(PURPLE, 15, 19, 2, 6);
                for (int x : new int[]{8, 21}) {
                    box(GOLD, x, 17, 3, 7);
                    box(COPPER, x - 1, 22, 5, 3);
                }
                box(GOLD, 11, 23, 10, 2);
            }
            case "mana_to_source_converter" -> {
                bezel(0xa0785b);
                droplet(CYAN, 10, 17, 3);
                chevron(LIGHT, 16, 16, 1);
                diamond(GOLD, 22, 16, 4, 6);
                diamond(PURPLE, 22, 16, 3, 4);
                box(CYAN, 8, 23, 8, 2);
                box(PURPLE, 16, 23, 8, 2);
            }
            case "super_mana_tank" -> {
                bezel(TEAL);
                vial(CYAN, GOLD, 9, 6, 14, 21, 10);
                box(TEAL, 14, 19, 4, 2);
                spark(LIGHT, 17, 14, 3);
            }
            case "me_mana_interface" -> {
                bezel(0x6e5c99);
                taps(PURPLE);
                diamond(PURPLE, 16, 16, 9, 9);
                diamond(INK, 16, 16, 7, 7);
                droplet(CYAN, 16, 17, 3);
            }
            case "exp_obelisk" -> {
                plate(0x425f50, 6, 3, 20, 26);
                box(INK, 8, 5, 16, 21);
                poly(TEAL, 16, 5, 21, 11, 21, 23, 11, 23, 11, 11);
                poly(GREEN, 16, 5, 16, 23, 11, 23, 11, 11);
                diamond(LIME, 16, 15, 4, 7);
                box(LIGHT, 15, 12, 2, 5);
                plate(COPPER, 8, 22, 16, 5);
            }
            default -> throw new IllegalArgumentException(id);
        }
    }

    private void taps(int c) {
        for (int y : new int[]{10, 15, 20}) {
            box(c, 5, y, 5, 2);
            box(c, 22, y, 5, 2);
        }
    }

    private void me(String id) {
        bezel(id.equals("performance_monitor") ? SLATE : 0x675d8c);
        switch (id) {
            case "me_grid_supply" -> {
                taps(PURPLE);
                diamond(PURPLE, 16, 16, 10, 10);
                diamond(INK, 16, 16, 8, 8);
                bolt(GOLD, 16, 16);
                box(CYAN, 12, 24, 8, 2);
            }
            case "me_teleportation_endpoint" -> {
                for (int r : new int[]{10, 7}) {
                    diamond(r == 10 ? PURPLE : CYAN, 16, 15, r, r);
                    diamond(INK, 16, 15, r - 2, r - 2);
                }
                spark(LIGHT, 16, 15, 3);
                box(GOLD, 10, 24, 12, 2);
            }
            case "me_wireless_connection_machine" -> {
                for (int r : new int[]{10, 6}) {
                    disc(r == 10 ? PURPLE : CYAN, 16, 17, r);
                    disc(INK, 16, 17, r - 2);
                }
                box(INK, 6, 17, 20, 9);
                ball(CYAN, 16, 17, 4);
                box(ICE, 15, 20, 2, 4);
                box(PURPLE, 10, 23, 12, 2);
            }
            case "performance_monitor" -> {
                box(INK, 6, 7, 20, 17);
                for (int i = 0; i < 5; i++) {
                    int h = new int[]{4, 8, 6, 10, 14}[i];
                    box(i == 4 ? GOLD : CYAN, 7 + 4 * i, 22 - h, 3, h);
                    box(LIGHT, 7 + 4 * i, 22 - h, 3, 1);
                }
                box(GREEN, 12, 25, 8, 2);
            }
            case "data_form_testing_me_interface" -> {
                taps(PURPLE);
                plate(ICE, 10, 6, 12, 20);
                for (int y : new int[]{10, 13}) box(SLATE, 13, y, 6, 2);
                stroke(TEAL, 12, 18, 15, 21, 2);
                stroke(TEAL, 15, 21, 20, 16, 2);
            }
            case "intelligent_scanning_me_proxy" -> {
                taps(PURPLE);
                disc(INK, 15, 15, 8);
                disc(CYAN, 15, 15, 6);
                disc(DARK, 15, 15, 4);
                diamond(PURPLE, 15, 15, 3, 4);
                stroke(ICE, 19, 19, 24, 24, 3);
                box(LIGHT, 11, 11, 3, 2);
            }
        }
    }

    private void frame() {
        // GregTech puts the pipe, card and paint ring at the same depth. Leave the central 20 pixels clear.
        for (int y : new int[]{4, 26}) {
            box(INK, 4, y, 24, 2);
            box(STEEL, 6, y, 20, 1);
            for (int x : new int[]{11, 15, 19}) box(GOLD, x, y, 2, 2);
        }
        for (int x : new int[]{4, 26}) {
            box(DARK, x, 6, 2, 20);
            for (int y : new int[]{9, 15, 21}) {
                int start = x == 4 ? 2 : 26;
                box(INK, start, y - 1, 4, 4);
                box(PURPLE, start, y, 4, 2);
            }
        }
    }

    private void pattern(String id) {
        boolean buffer = id.endsWith("_buffer_v2");
        if (!buffer) {
            bezel(0x635b83);
            taps(PURPLE);
        }
        int c = switch (id) {
            case "me_wildcard_pattern_buffer_v2" -> PURPLE;
            case "me_catalyst_pattern_buffer_v2" -> GREEN;
            case "me_craft_pattern_part_machine" -> CYAN;
            case "molecular_assembly_factory_pattern_hatch" -> ICE;
            case "molecular_assembly_factory_pull_pattern_hatch" -> GOLD;
            default -> throw new IllegalArgumentException(id);
        };
        plate(c, buffer ? 8 : 9, 8, buffer ? 16 : 14, 16);
        box(INK, 11, 10, 10, 11);
        box(c, 12, 21, 8, 2);
        switch (id) {
            case "me_wildcard_pattern_buffer_v2" -> {
                for (int d : new int[]{-1, 1}) stroke(c, 16 + 4 * d, 12, 16 - 4 * d, 19, 2);
                box(LIGHT, 15, 10, 2, 11);
            }
            case "me_catalyst_pattern_buffer_v2" -> {
                box(GREEN, 14, 11, 4, 5);
                poly(GREEN, 14, 14, 18, 14, 21, 20, 11, 20);
                box(LIGHT, 13, 11, 6, 2);
                box(TEAL, 14, 17, 4, 2);
            }
            case "me_craft_pattern_part_machine" -> {
                for (int x = 12; x <= 18; x += 3) for (int y = 12; y <= 18; y += 3) box(c, x, y, 2, 2);
            }
            case "molecular_assembly_factory_pattern_hatch" -> {
                diamond(c, 16, 15, 5, 5);
                diamond(PURPLE, 16, 15, 3, 3);
            }
            case "molecular_assembly_factory_pull_pattern_hatch" -> {
                box(c, 14, 11, 4, 5);
                poly(c, 11, 15, 21, 15, 16, 20);
            }
        }
    }

    private void rack(String id) {
        int stage = id.startsWith("nich") ? 1 : id.startsWith("gwca") ? 2 : 3;
        int c = stage == 1 ? CYAN : stage == 2 ? PURPLE : GOLD;
        bezel(lo(c));
        for (int d = 8; d < 24; d += 4) {
            box(STEEL, d, 7, 2, 18);
            box(STEEL, 7, d, 18, 2);
        }
        box(INK, 8, 8, 16, 16);
        if (id.endsWith("empty_component")) {
            for (int y : new int[]{10, 14, 18}) box(SLATE, 10, y, 12, 2);
            box(c, 10, 10, 2, 10);
            if (stage == 2) box(c, 20, 10, 2, 10);
        } else if (id.equals("nich_bridge_component")) {
            for (int y : new int[]{12, 18}) box(c, 8, y, 16, 2);
            for (int x : new int[]{9, 19}) plate(STEEL, x - 1, 10, 6, 12);
            spark(LIGHT, 16, 16, 3);
        } else {
            plate(c, 8, 8, 16, 16);
            box(INK, 10, 10, 12, 12);
            for (int i = 0; i < stage; i++) {
                int x = 16 - 2 * stage + 4 * i;
                box(c, x, 11, 3, 10);
                box(LIGHT, x, 12, 3, 2);
                box(lo(c), x, 17, 3, 2);
            }
        }
        ports(c, stage);
    }
}
