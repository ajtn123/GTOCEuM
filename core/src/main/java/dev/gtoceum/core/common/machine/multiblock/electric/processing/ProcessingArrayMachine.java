// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/processing/ProcessingArrayMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a saved controller slot and native recipe selection, glass limits and parallel processing.
package dev.gtoceum.core.common.machine.multiblock.electric.processing;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import dev.gtoceum.core.api.machine.multiblock.MachineArray;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;


public final class ProcessingArrayMachine extends MachineArray {
    public ProcessingArrayMachine(BlockEntityCreationInfo info, int tier) {
        super(info, getMachineLimit(tier), GTORecipeDataKeys.GLASS_TIER);
    }

    public static Block getCasingState(int tier) {
        return tier == GTValues.IV ? GTBlocks.CASING_TUNGSTENSTEEL_ROBUST.get() : GTBlocks.CASING_HSSE_STURDY.get();
    }

    public static int getMachineLimit(int tier) { return tier == GTValues.IV ? 16 : 64; }

    @Override protected boolean eligible(GTRecipeType type) {
        return GTRecipeTypes.ELECTRIC.equals(type.group);
    }

    @Override public boolean accepts(ItemStack stack) {
        return super.accepts(stack) && definition(stack).getTier() <= getCasingTier(GTORecipeDataKeys.GLASS_TIER);
    }

    @Override public long getOverclockVoltage() {
        var def = definition(installed);
        return def == null ? 0 : Math.min(super.getOverclockVoltage(), GTValues.V[def.getTier()]);
    }

    @Override public @Nullable GTRecipe doModifyRecipe(GTRecipe recipe) {
        if (!accepts(installed) || recipe.recipeType != getRecipeType() ||
                recipe.getInputEUt().getTotalEU() > getOverclockVoltage()) return null;
        return super.doModifyRecipe(recipe);
    }
}
