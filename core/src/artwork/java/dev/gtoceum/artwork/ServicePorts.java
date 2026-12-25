// SPDX-License-Identifier: MIT
package dev.gtoceum.artwork;

import java.awt.Graphics2D;

/** Material routing, process equipment and workshop fittings. */
final class ServicePorts extends PartFaces {
    ServicePorts(Graphics2D g) {
        super(g);
    }

    boolean draw(String id) {
        switch (id) {
            case "void_output_bus", "filter_void_output_bus", "tag_filter_void_output_bus",
                    "void_output_hatch", "filter_void_output_hatch", "tag_filter_void_output_hatch" -> sink(id);
            case "advanced_heat_hatch", "heat_hatch", "creative_heat_source", "thermal_conductor_hatch" -> heat(id);
            case "neutron_accelerator", "neutron_irradiation_hatch", "radiation_hatch",
                    "creative_radiation_hatch", "pulse_core" -> nuclear(id);
            case "law_cleaning_maintenance_hatch", "law_configuration_cleaning_maintenance_hatch",
                    "sterile_cleaning_maintenance_hatch", "sterile_configuration_cleaning_maintenance_hatch" -> filter(id);
            case "advanced_catalyst_hatch", "catalyst_hatch", "advanced_semipermeable_membrane_hatch",
                    "semipermeable_membrane_hatch", "degassing_control_hatch", "infinite_intake_hatch",
                    "vacuum_interface" -> process(id);
            case "grind_ball_hatch", "connecting_rod_hatch", "rotor_hatch", "spool_hatch", "wind_mill_turbine",
                    "industrial_platform_deployment_tools", "drone_hatch" -> machinery(id);
            case "block_bus", "huge_item_import_bus", "vault_hatch", "village_trading_station" -> logistics(id);
            default -> { return false; }
        }
        return true;
    }

    private void sink(String id) {
        boolean fluid = id.endsWith("_hatch");
        int c = fluid ? CYAN : GOLD;
        bezel(fluid ? 0x386e84 : 0x966744);
        // A parcel or drop falls into the black chute. The right half shows the filter type.
        box(INK, 7, 8, 18, 16);
        if (fluid) droplet(c, 12, 14, 4);
        else {
            box(COPPER, 8, 9, 8, 8);
            box(c, 8, 9, 8, 3);
            box(hi(c), 11, 9, 2, 6);
        }
        if (id.startsWith("tag_")) {
            poly(GREEN, 17, 9, 22, 9, 25, 12, 21, 17, 17, 13);
            box(INK, 19, 10, 2, 2);
        } else if (id.startsWith("filter_")) {
            poly(ICE, 17, 9, 25, 9, 22, 14, 20, 14);
            box(ICE, 20, 13, 2, 4);
        } else {
            stroke(RED, 18, 10, 23, 15, 2);
            stroke(RED, 23, 10, 18, 15, 2);
        }
        poly(SLATE, 7, 18, 25, 18, 20, 24, 12, 24);
        box(INK, 10, 19, 12, 2);
        poly(c, 13, 20, 19, 20, 16, 24);
    }

    private void heat(String id) {
        boolean creative = id.equals("creative_heat_source");
        boolean advanced = id.equals("advanced_heat_hatch");
        bezel(creative ? PURPLE : advanced ? 0xad7044 : STEEL);
        if (id.equals("thermal_conductor_hatch")) {
            for (int y = 8; y < 25; y += 6) {
                box(COPPER, 7, y, 18, 4);
                box(GOLD, 8, y, 16, 1);
                box(RED, 8, y + 2, 16, 2);
            }
            for (int x : new int[]{9, 20}) plate(STEEL, x - 1, 6, 5, 20);
            return;
        }
        box(INK, 7, 8, 18, 16);
        for (int x : new int[]{10, 16, 22}) {
            stroke(RED, x - 1, 22, x + 1, 17, 3);
            stroke(COPPER, x + 1, 17, x - 1, 13, 3);
            stroke(GOLD, x - 1, 13, x + 1, 9, 3);
        }
        if (advanced) {
            box(ICE, 6, 7, 20, 2);
            box(GOLD, 6, 22, 20, 2);
            ports(GOLD, 3);
        }
        if (creative) {
            diamond(INK, 16, 16, 8, 8);
            spark(PURPLE, 16, 16, 6);
            diamond(LIGHT, 16, 16, 2, 4);
        }
    }

    private void nuclear(String id) {
        switch (id) {
            case "neutron_accelerator" -> {
                mount(0x6f7395);
                for (int i = 0; i < 3; i++) {
                    int x = 8 + i * 6;
                    oval(i == 1 ? GOLD : ICE, x, 10, 6, 15);
                    oval(DARK, x + 2, 12, 2, 11);
                }
                box(CYAN, 6, 16, 20, 3);
                box(LIGHT, 6, 16, 20, 1);
                poly(LIGHT, 21, 13, 27, 17, 21, 21);
            }
            case "neutron_irradiation_hatch" -> {
                bezel(0x776892);
                for (int r : new int[]{10, 7, 4}) {
                    disc(r == 4 ? GOLD : PURPLE, 16, 16, r);
                    disc(INK, 16, 16, r - 2);
                }
                for (int x : new int[]{9, 16, 23}) box(CYAN, x - 1, 8, 2, 6);
                spark(LIGHT, 16, 16, 3);
            }
            case "pulse_core" -> {
                bezel(TEAL);
                for (int d : new int[]{-1, 1}) {
                    box(CYAN, 16 + d * 7 - 2, 15, 5, 2);
                    stroke(CYAN, 16 + d * 5, 16, 16 + d * 2, 16 - d * 8, 2);
                }
                stroke(LIGHT, 14, 24, 18, 8, 2);
            }
            case "radiation_hatch", "creative_radiation_hatch" -> {
                boolean creative = id.startsWith("creative");
                int c = creative ? 0xdd9cff : 0xffda49;
                bezel(creative ? PURPLE : 0x9f7626);
                disc(INK, 16, 16, 11);
                poly(c, 14, 14, 7, 14, 8, 11, 12, 8, 15, 13);
                poly(c, 18, 14, 25, 14, 24, 11, 20, 8, 17, 13);
                poly(c, 15, 18, 17, 18, 21, 24, 16, 25, 11, 24);
                disc(c, 16, 16, 2);
                if (creative) {
                    spark(LIGHT, 16, 16, 4);
                    for (int x : new int[]{6, 25}) box(CYAN, x - 1, 22, 3, 3);
                }
            }
            default -> throw new IllegalArgumentException(id);
        }
    }

    private void filter(String id) {
        boolean law = id.startsWith("law");
        boolean configurable = id.contains("configuration");
        int c = law ? GOLD : CYAN;
        bezel(law ? 0x7e6391 : 0x78a7ae);
        for (int x = 7; x <= 23; x += 4) {
            box(lo(c), x, 8, 3, 16);
            box(hi(c), x, 8, 2, 16);
        }
        disc(INK, 16, 15, 7);
        if (law) {
            diamond(c, 16, 15, 6, 6);
            diamond(PURPLE, 16, 15, 3, 4);
            box(LIGHT, 15, 14, 2, 2);
        } else {
            box(c, 11, 13, 10, 4);
            box(c, 14, 10, 4, 10);
            box(LIGHT, 15, 12, 2, 6);
        }
        if (configurable) {
            box(INK, 7, 20, 18, 6);
            box(STEEL, 8, 22, 16, 2);
            box(c, 17, 20, 5, 6);
            box(LIGHT, 18, 21, 2, 2);
        }
    }

    private void process(String id) {
        boolean advanced = id.startsWith("advanced");
        bezel(advanced ? 0x987643 : 0x667f87);
        switch (id) {
            case "advanced_catalyst_hatch", "catalyst_hatch" -> {
                plate(STEEL, 8, 6, 16, 20);
                box(INK, 10, 9, 12, 13);
                for (int i = 0; i < (advanced ? 3 : 1); i++) {
                    int x = advanced ? 12 + i * 4 : 16;
                    int y = advanced ? (i == 1 ? 13 : 17) : 16;
                    ball(advanced ? LIME : GREEN, x, y, advanced ? 4 : 6);
                }
                box(advanced ? GOLD : ICE, 10, 7, 12, 2);
                ports(GREEN, advanced ? 3 : 1);
            }
            case "advanced_semipermeable_membrane_hatch", "semipermeable_membrane_hatch" -> {
                box(INK, 7, 7, 18, 18);
                for (int x : new int[]{14, 18}) {
                    if (x == 18 && !advanced) break;
                    box(advanced ? GOLD : ICE, x, 7, 2, 18);
                    for (int y = 9; y < 25; y += 4) box(SLATE, x, y, 2, 2);
                }
                for (int y = 9; y <= 21; y += 6) box(CYAN, 8, y, 4, 3);
                box(TEAL, 21, 14, 3, 4);
            }
            case "vacuum_interface" -> {
                for (int y : new int[]{8, 14, 20}) box(COPPER, 6, y, 20, 4);
                dial(RED, 16, 16, 10);
                box(RED, 11, 18, 10, 2);
            }
            case "degassing_control_hatch" -> {
                vial(TEAL, STEEL, 6, 5, 13, 22, 6);
                for (int i = 0; i < 3; i++) box(CYAN, 10 + i % 2 * 3, 11 + 3 * i, 2, 2);
                dial(CYAN, 20, 13, 7);
                box(GREEN, 20, 22, 4, 2);
            }
            case "infinite_intake_hatch" -> {
                disc(INK, 16, 16, 10);
                for (int x : new int[]{11, 21}) {
                    disc(CYAN, x, 16, 6);
                    disc(INK, x, 16, 3);
                }
                stroke(LIGHT, 13, 13, 19, 19, 2);
                stroke(CYAN, 13, 19, 19, 13, 2);
                ports(CYAN, 2);
            }
        }
    }

    private void machinery(String id) {
        switch (id) {
            case "wind_mill_turbine" -> {
                mount(0x927454);
                for (int i : new int[]{-1, 1}) {
                    stroke(ICE, 16 + 7 * i, 10, 16 - 7 * i, 24, 3);
                    stroke(COPPER, 16 + 7 * i, 10, 16 - 7 * i, 24, 1);
                }
                ball(STEEL, 16, 17, 6);
                disc(INK, 16, 17, 3);
            }
            case "grind_ball_hatch" -> {
                bezel(0x787681);
                for (int x : new int[]{11, 21}) ball(STEEL, x, 18, 5);
                ball(ICE, 16, 12, 5);
                box(GOLD, 8, 23, 16, 2);
            }
            case "connecting_rod_hatch" -> {
                bezel(0x886551);
                stroke(INK, 11, 21, 21, 11, 8);
                stroke(STEEL, 11, 21, 21, 11, 6);
                stroke(ICE, 11, 21, 21, 11, 2);
                for (int x : new int[]{11, 21}) {
                    disc(COPPER, x, 32 - x, 5);
                    disc(INK, x, 32 - x, 3);
                    disc(ICE, x, 32 - x, 2);
                }
            }
            case "rotor_hatch" -> {
                bezel(STEEL);
                pinwheel(COPPER, 16, 16, 10);
                ports(ICE, 2);
            }
            case "spool_hatch" -> {
                bezel(0x925a45);
                for (int y = 9; y <= 23; y += 3) {
                    box(COPPER, 10, y, 12, 3);
                    box(GOLD, 10, y, 12, 1);
                }
                for (int y : new int[]{6, 21}) plate(STEEL, 7, y, 18, 5);
                box(GOLD, 20, 15, 6, 2);
                box(COPPER, 24, 17, 2, 5);
            }
            case "industrial_platform_deployment_tools" -> {
                bezel(SLATE);
                for (int i = 0; i < 3; i++) {
                    int y = 10 + i * 5;
                    box(STEEL, 8, y, 16, 3);
                    box(ICE, 8, y, 16, 1);
                    box(GOLD, 10 + i * 4, y, 3, 2);
                }
                for (int x : new int[]{6, 24}) box(COPPER, x, 8, 2, 16);
                poly(GOLD, 16, 5, 22, 11, 10, 11);
            }
            case "drone_hatch" -> {
                mount(SLATE);
                for (int x : new int[]{9, 23}) {
                    box(CYAN, x - 3, 11, 6, 2);
                    box(ICE, x - 1, 13, 2, 5);
                    box(STEEL, x - 2, 16, 4, 3);
                }
                plate(ICE, 10, 14, 12, 8);
                box(INK, 13, 16, 6, 4);
                box(CYAN, 15, 17, 2, 2);
                for (int x : new int[]{9, 19}) box(GOLD, x, 23, 4, 2);
            }
            default -> throw new IllegalArgumentException(id);
        }
    }

    private void logistics(String id) {
        switch (id) {
            case "huge_item_import_bus" -> {
                bezel(0x996c4b);
                for (int x : new int[]{7, 17}) for (int y : new int[]{7, 17}) plate(COPPER, x, y, 8, 8);
                box(INK, 10, 11, 12, 10);
                box(GREEN, 13, 9, 6, 8);
                poly(GREEN, 9, 15, 23, 15, 16, 23);
            }
            case "block_bus" -> {
                bezel(SLATE);
                poly(ICE, 7, 12, 16, 7, 25, 12, 16, 17);
                poly(STEEL, 7, 12, 16, 17, 16, 26, 7, 21);
                poly(lo(STEEL), 16, 17, 25, 12, 25, 21, 16, 26);
                stroke(CYAN, 8, 16, 16, 21, 2);
                stroke(CYAN, 16, 21, 24, 16, 2);
            }
            case "vault_hatch" -> {
                bezel(0x796e50);
                plate(STEEL, 6, 6, 20, 20);
                for (int y : new int[]{8, 20}) plate(COPPER, 4, y, 6, 5);
                disc(INK, 17, 16, 7);
                disc(GOLD, 17, 16, 5);
                disc(DARK, 17, 16, 3);
                box(ICE, 16, 9, 2, 14);
                box(ICE, 10, 15, 14, 2);
                box(COPPER, 15, 14, 4, 4);
            }
            case "village_trading_station" -> {
                plate(0x946644, 4, 6, 24, 22);
                box(INK, 7, 10, 18, 13);
                for (int i = 0; i < 5; i++) {
                    int c = i % 2 == 0 ? RED : ICE;
                    box(c, 4 + i * 5, 5, 5, 6);
                    box(lo(c), 4 + i * 5, 10, 5, 2);
                }
                diamond(GREEN, 16, 18, 6, 6);
                diamond(hi(GREEN), 16, 17, 3, 4);
                box(LIGHT, 14, 15, 2, 2);
                box(GOLD, 6, 24, 20, 2);
            }
            default -> throw new IllegalArgumentException(id);
        }
    }
}
