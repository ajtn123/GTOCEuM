// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/noenergy/game/slotMachine/SlotSymbol.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: New package, without GTOCore's comments.
package dev.gtoceum.core.common.machine.game;

import dev.gtoceum.core.common.data.GTOItems;

import com.gregtechceu.gtceu.common.data.GTItems;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public enum SlotSymbol {

    SYMBOL0(0, 2, 0, false),
    SYMBOL1(1, 3, 0, false),
    SYMBOL2(2, 4, 0, false),
    SYMBOL3(3, 6, 2, false),
    SYMBOL4(4, 10, 3, false),
    SYMBOL5(5, 20, 5, false),
    SYMBOL6(6, 35, 8, false),
    SYMBOL7(7, 120, 12, false),
    SYMBOL8(8, 0, 0, true);

    private static final SlotSymbol[] VALUES = values();

    private final int id;
    private final int threeMatchMultiplier;
    private final int twoMatchMultiplier;
    private final boolean wild;

    SlotSymbol(int id, int threeMatchMultiplier, int twoMatchMultiplier, boolean wild) {
        this.id = id;
        this.threeMatchMultiplier = threeMatchMultiplier;
        this.twoMatchMultiplier = twoMatchMultiplier;
        this.wild = wild;
    }

    public static SlotSymbol byId(int id) {
        if (id < 0 || id >= VALUES.length) return SYMBOL0;
        return VALUES[id];
    }

    static int count() {
        return VALUES.length;
    }

    public static ItemStack symbolItem(SlotSymbol symbol) {
        return switch (symbol) {
            case SYMBOL0 -> GTItems.TRANSISTOR.asStack();
            case SYMBOL1 -> GTItems.GRAVITATION_ENGINE.asStack();
            case SYMBOL2 -> GTItems.BLACKLIGHT.asStack();
            case SYMBOL3 -> GTItems.TOOL_DATA_MODULE.asStack();
            case SYMBOL4 -> GTOItems.SCINTILLATOR.asStack();
            case SYMBOL5 -> GTOItems.NUCLEAR_STAR.asStack();
            case SYMBOL6 -> GTOItems.OBSIDIAN_MATRIX.asStack();
            case SYMBOL7 -> GTOItems.CHAOTIC_CORE.asStack();
            case SYMBOL8 -> GTOItems.QUANTUM_ANOMALY.asStack();
        };
    }

    public static Component symbolName(SlotSymbol symbol) {
        return switch (symbol) {
            case SYMBOL0 -> Component.translatable("item.gtceu.transistor");
            case SYMBOL1 -> Component.translatable("item.gtceu.gravitation_engine_unit");
            case SYMBOL2 -> Component.translatable("item.gtceu.blacklight");
            case SYMBOL3 -> Component.translatable("item.gtceu.data_module");
            case SYMBOL4 -> Component.translatable("item.gtoceum_core.scintillator");
            case SYMBOL5 -> Component.translatable("item.gtoceum_core.nuclear_star");
            case SYMBOL6 -> Component.translatable("item.gtoceum_core.obsidian_matrix");
            case SYMBOL7 -> Component.translatable("item.gtoceum_core.chaotic_core");
            case SYMBOL8 -> Component.translatable("item.gtoceum_core.quantum_anomaly");
        };
    }

    public int id() {
        return id;
    }

    public int threeMatchMultiplier() {
        return threeMatchMultiplier;
    }

    public int twoMatchMultiplier() {
        return twoMatchMultiplier;
    }

    public boolean wild() {
        return wild;
    }
}
