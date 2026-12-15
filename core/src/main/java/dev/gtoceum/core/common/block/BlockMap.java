// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/block/BlockMap.java
// and the machine casing hook of src/main/java/com/gtocore/mixin/gtm/registry/GTBlocksMixin.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core.
// - Only the tier maps that multiblock patterns read are ported. The block categories of GTOCore's terminal (MAP, the
//   block arrays, BLOCK_CATEGORY_MAP and build) come with the terminal and the wireless energy and ME storage blocks.
// - GregTech's machine casings are added in init from GTBlocks' fields, in place of the GTBlocksMixin hook.
// - The hermetic casings are added in init with their voltage tier as key, which is the index GTOCore gave them.
package dev.gtoceum.core.common.block;

import java.util.function.Supplier;

import com.gregtechceu.gtceu.common.data.GTBlocks;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.world.level.block.Block;

import dev.gtoceum.core.common.data.GTOBlocks;

import static com.gregtechceu.gtceu.api.GTValues.*;

public final class BlockMap {

    private BlockMap() {}

    public static final Int2ObjectMap<Supplier<?>> SCMAP = new Int2ObjectOpenHashMap<>();

    public static final Int2ObjectMap<Supplier<?>> SEPMMAP = new Int2ObjectOpenHashMap<>();

    public static final Int2ObjectMap<Supplier<?>> CALMAP = new Int2ObjectOpenHashMap<>();

    public static final Int2ObjectMap<Supplier<?>> GLASSMAP = new Int2ObjectOpenHashMap<>();

    public static final Int2ObjectMap<Supplier<?>> MACHINECASINGMAP = new Int2ObjectOpenHashMap<>();

    public static final Int2ObjectMap<Supplier<?>> INTEGRALFRAMEWORKMAP = new Int2ObjectOpenHashMap<>();

    public static final Int2ObjectMap<Supplier<?>> GRAVITONFLOWMAP = new Int2ObjectOpenHashMap<>();

    public static final Int2ObjectMap<Supplier<?>> COMPUTER_CASING_MAP = new Int2ObjectOpenHashMap<>();

    public static final Int2ObjectMap<Supplier<?>> COMPUTER_HEAT_MAP = new Int2ObjectOpenHashMap<>();

    public static final Int2ObjectMap<Supplier<?>> HERMETIC_CASING = new Int2ObjectOpenHashMap<>();

    public static final Int2ObjectMap<Supplier<?>> ENERGY_CASING = new Int2ObjectOpenHashMap<>();
    public static final Int2ObjectMap<Supplier<?>> MACHINING_CASING = new Int2ObjectOpenHashMap<>();

    public static boolean test(Block block, Int2ObjectMap<Supplier<?>> map) {
        for (var supplier : map.values()) {
            if (supplier.get() == block) return true;
        }
        return false;
    }

    /** Adds GregTech's blocks and the blocks GTOCore lists by hand. Runs after GTOBlocks is declared. */
    public static void init() {
        GLASSMAP.put(2, GTBlocks.CASING_TEMPERED_GLASS);
        COMPUTER_CASING_MAP.put(1, GTBlocks.COMPUTER_CASING);
        COMPUTER_CASING_MAP.put(2, GTOBlocks.BIOCOMPUTER_CASING);
        COMPUTER_CASING_MAP.put(3, GTOBlocks.GRAVITON_COMPUTER_CASING);
        COMPUTER_HEAT_MAP.put(1, GTBlocks.COMPUTER_HEAT_VENT);
        COMPUTER_HEAT_MAP.put(2, GTOBlocks.PHASE_CHANGE_BIOCOMPUTER_COOLING_VENTS);
        COMPUTER_HEAT_MAP.put(3, GTOBlocks.ANTI_ENTROPY_COMPUTER_CONDENSATION_MATRIX);

        MACHINECASINGMAP.put(ULV, GTBlocks.MACHINE_CASING_ULV);
        MACHINECASINGMAP.put(LV, GTBlocks.MACHINE_CASING_LV);
        MACHINECASINGMAP.put(MV, GTBlocks.MACHINE_CASING_MV);
        MACHINECASINGMAP.put(HV, GTBlocks.MACHINE_CASING_HV);
        MACHINECASINGMAP.put(EV, GTBlocks.MACHINE_CASING_EV);
        MACHINECASINGMAP.put(IV, GTBlocks.MACHINE_CASING_IV);
        MACHINECASINGMAP.put(LuV, GTBlocks.MACHINE_CASING_LuV);
        MACHINECASINGMAP.put(ZPM, GTBlocks.MACHINE_CASING_ZPM);
        MACHINECASINGMAP.put(UV, GTBlocks.MACHINE_CASING_UV);
        MACHINECASINGMAP.put(UHV, GTBlocks.MACHINE_CASING_UHV);
        MACHINECASINGMAP.put(UEV, GTBlocks.MACHINE_CASING_UEV);
        MACHINECASINGMAP.put(UIV, GTBlocks.MACHINE_CASING_UIV);
        MACHINECASINGMAP.put(UXV, GTBlocks.MACHINE_CASING_UXV);
        MACHINECASINGMAP.put(OpV, GTBlocks.MACHINE_CASING_OpV);
        MACHINECASINGMAP.put(MAX, GTBlocks.MACHINE_CASING_MAX);

        // GTOCore's ULV and UEV to OpV hermetic casings are added as they register
        HERMETIC_CASING.put(LV, GTBlocks.HERMETIC_CASING_LV);
        HERMETIC_CASING.put(MV, GTBlocks.HERMETIC_CASING_MV);
        HERMETIC_CASING.put(HV, GTBlocks.HERMETIC_CASING_HV);
        HERMETIC_CASING.put(EV, GTBlocks.HERMETIC_CASING_EV);
        HERMETIC_CASING.put(IV, GTBlocks.HERMETIC_CASING_IV);
        HERMETIC_CASING.put(LuV, GTBlocks.HERMETIC_CASING_LuV);
        HERMETIC_CASING.put(ZPM, GTBlocks.HERMETIC_CASING_ZPM);
        HERMETIC_CASING.put(UV, GTBlocks.HERMETIC_CASING_UV);
        HERMETIC_CASING.put(UHV, GTBlocks.HERMETIC_CASING_UHV);

        ENERGY_CASING.put(1, GTOBlocks.ENERGY_CONTROL_CASING_MK1);
        ENERGY_CASING.put(2, GTOBlocks.ENERGY_CONTROL_CASING_MK2);
        ENERGY_CASING.put(3, GTOBlocks.ENERGY_CONTROL_CASING_MK3);
        MACHINING_CASING.put(1, GTOBlocks.MACHINING_CONTROL_CASING_MK1);
        MACHINING_CASING.put(2, GTOBlocks.MACHINING_CONTROL_CASING_MK2);
        MACHINING_CASING.put(3, GTOBlocks.MACHINING_CONTROL_CASING_MK3);
    }
}
