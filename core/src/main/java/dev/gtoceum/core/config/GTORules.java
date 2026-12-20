// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6:
// src/main/java/com/gtocore/config/GTORules.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core.
// - A stand-in until GTOCore's rule system (GTOLib's rules and presets) is ported: only the rules the ported recipes and machines
//   read, and the rules GTOCore's machines that are left out of the port read, fixed at the normal preset, GTOCore's
//   default. Rules cannot be changed yet.
package dev.gtoceum.core.config;

public final class GTORules {

    private GTORules() {}

    public static final TierRule RECIPE_TIER = new TierRule(Tier.NORMAL);
    public static final TierRule MOD_RECIPE_TIER = new TierRule(Tier.NORMAL);
    public static final TierRule ORE_TIER = new TierRule(Tier.NORMAL);
    public static final TierRule FLUID_TIER = new TierRule(Tier.NORMAL);
    /** Defaults 3, 3 and 4 for the easy, normal and expert presets. */
    public static final IntRule CIRCUIT_ASSEMBLY_LINE_AMOUNT = new IntRule(3);
    /** Defaults 50, 50 and 75. */
    public static final IntRule SPACE_DATA_WORKS = new IntRule(50);
    /** Defaults 1.2, 1.5 and 1.6. */
    public static final DoubleRule STEAM_DURATION = new DoubleRule(1.5);
    /** Defaults 16, 8 and 8. */
    public static final IntRule STEAM_PARALLELS = new IntRule(8);
    /** Defaults 1.0, 1.2 and 1.5. */
    public static final DoubleRule LARGE_STEAM_DURATION = new DoubleRule(1.2);
    /** Defaults 64, 32 and 32. */
    public static final IntRule LARGE_STEAM_PARALLELS = new IntRule(32);
    /** Defaults 4.0, 3.0 and 2.5. */
    public static final DoubleRule MEGA_TURBINE_OUTPUT = new DoubleRule(3.0);
    /** Defaults 4, 10 and 12. */
    public static final IntRule MEGA_TURBINE_ROTOR_DAMAGE = new IntRule(10);
    /** Defaults 4, 8 and 10. */
    public static final DoubleRule MEGA_TURBINE_FAULT = new DoubleRule(8.0);

    public static final DoubleRule CONFIGURABLE_MAINTENANCE_MAX = new DoubleRule(1.2);

    public static final DoubleRule CONFIGURABLE_MAINTENANCE_MIN = new DoubleRule(0.8);
    /** The Large Steam Storage Tank's capacity in mB. Defaults 12,960,000,000, 8,640,000,000 and 6,480,000,000. */
    public static final LongRule STEAM_TANK_CAPACITY = new LongRule(8640000000L);
    /** The Large Steam Circuit Assembler's parallels. Defaults 8, 4 and 4. */
    public static final IntRule STEAM_CIRCUIT_PARALLELS = new IntRule(4);
    /** The Large Steam Circuit Assembler's multiply mode duration. Defaults 2, 4 and 6. */
    public static final IntRule STEAM_CIRCUIT_DURATION = new IntRule(4);
    /** The Large Steam Circuit Assembler's multiply mode steam cost. Defaults 2, 4 and 6. */
    public static final IntRule STEAM_CIRCUIT_STEAM_COST = new IntRule(4);
    /** The Large Steam Circuit Assembler's multiply mode output. Defaults 4, 2 and 2. */
    public static final IntRule STEAM_CIRCUIT_OUTPUT = new IntRule(2);
    /** The circuits the Large Steam Circuit Assembler engraves before it runs one. Defaults 8, 16 and 32. */
    public static final IntRule STEAM_CIRCUIT_ENGRAVING = new IntRule(16);
    /** The Large Steam Solar Boiler's steam per collector tube and tick. Defaults 20, 15 and 10. */
    public static final IntRule STEAM_SOLAR_RATE = new IntRule(15);
    /** The chance that a lightning strike breaks the rod above a Lightning Rod. Defaults 0.2, 0.3 and 0.4. */
    public static final DoubleRule LIGHTNING_ROD_BREAK = new DoubleRule(0.3);
    /** The Wind Mill Turbine's output amperage. Defaults 2, 1 and 1. */
    public static final IntRule WIND_MILL_AMPERAGE = new IntRule(1);
    /** Normal electrical boost cycle. Easy and expert use 120 and 360 ticks. */
    public static final IntRule BIO_STIMULATION_DURATION = new IntRule(240);
    /** The field generators a Wireless Charger takes. Defaults 1, 16 and 64. */
    public static final IntRule WIRELESS_CHARGER_AMOUNT = new IntRule(16);
    /** The ME Simple Pattern Buffer's slots; 0 leaves it out. Defaults 9, 0 and 0. */
    public static final IntRule SIMPLE_PATTERN_BUFFER_SLOTS = new IntRule(0);

    /** The highest level the Primordial Reconstructor gives an enchantment. Defaults none, 16 and 8. */
    public static final IntRule RECONSTRUCTOR_ENCHANTMENT_LEVELS = new IntRule(16);
    /** The enchantments the Primordial Reconstructor puts on an item. Defaults none, 10 and 5. */
    public static final IntRule RECONSTRUCTOR_ENCHANTMENTS = new IntRule(10);
    /** The sockets the Primordial Reconstructor gives an item. Defaults 16, 8 and 5. */
    public static final IntRule RECONSTRUCTOR_SOCKETS = new IntRule(8);
    /** The work for the next virtual coin is this times n(n+1), after n coins. Defaults 250, 250 and 1000. */
    public static final LongRule VIRTUAL_COIN_COST = new LongRule(250);

    public enum Tier {
        EASY,
        NORMAL,
        EXPERT
    }

    public record TierRule(Tier tier) {

        public boolean isEasy() {
            return tier == Tier.EASY;
        }

        public boolean isNormal() {
            return tier == Tier.NORMAL;
        }

        public boolean isExpert() {
            return tier == Tier.EXPERT;
        }

        /** 1 for easy, 2 for normal and 3 for expert. */
        public int level() {
            return tier.ordinal() + 1;
        }
    }

    public record IntRule(int value) {

        public int get() {
            return value;
        }
    }

    public record LongRule(long value) {

        public long get() {
            return value;
        }
    }

    public record DoubleRule(double value) {

        public double get() {
            return value;
        }
    }
}
