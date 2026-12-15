// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/processing/ProcessingPlantMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Bind the installed single machine to the supply tier and use the matched extension for parallelism.
package dev.gtoceum.core.common.machine.multiblock.electric.processing;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import dev.gtoceum.core.api.machine.multiblock.MachineArray;
import dev.gtoceum.core.api.pattern.StructureModules;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import net.minecraft.world.item.ItemStack;

public final class ProcessingPlantMachine extends MachineArray {
    public ProcessingPlantMachine(BlockEntityCreationInfo info) {
        super(info, 1, GTORecipeDataKeys.INTEGRAL_FRAMEWORK_TIER);
    }

    @Override protected boolean eligible(GTRecipeType type) { return GTRecipeTypes.ELECTRIC.equals(type.group); }

    @Override public boolean accepts(ItemStack stack) {
        return super.accepts(stack) && definition(stack).getTier() == getTier();
    }

    public static int getParallelPerTier(boolean extension) { return extension ? 8 : 4; }

    @Override public long getParallelLimit() {
        return !isFormed() ? 0 : (long) getTier() * getParallelPerTier(
                StructureModules.has(this, "gtoceum_core.multiblock.extension"));
    }

    @Override public GTRecipe doModifyRecipe(GTRecipe recipe) {
        if (!accepts(installed) || recipe.recipeType != getRecipeType()) return null;
        var scaled = ModifierFunction.builder().eutMultiplier(0.9).durationMultiplier(0.8).build().apply(recipe.copy());
        return scaled == null ? null : super.doModifyRecipe(scaled);
    }
}
