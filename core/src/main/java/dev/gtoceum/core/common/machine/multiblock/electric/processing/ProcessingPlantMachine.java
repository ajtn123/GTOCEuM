// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/processing/ProcessingPlantMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Bind the installed single machine to the supply tier and use the matched extension for parallelism. The
// structure refuses cleaning hatches, which GTOCore's plant takes and ignores.
package dev.gtoceum.core.common.machine.multiblock.electric.processing;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.multiblock.MultiPredicate;
import com.gregtechceu.gtceu.api.multiblock.Predicates;
import com.gregtechceu.gtceu.api.multiblock.error.PartAbilityError;
import com.gregtechceu.gtceu.api.multiblock.error.PatternStringError;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import dev.gtoceum.core.api.machine.multiblock.MachineArray;
import dev.gtoceum.core.api.pattern.StructureModules;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.Set;

public final class ProcessingPlantMachine extends MachineArray {
    public ProcessingPlantMachine(BlockEntityCreationInfo info) {
        super(info, 1, GTORecipeDataKeys.INTEGRAL_FRAMEWORK_TIER);
    }

    /** Any maintenance hatch but the cleaning ones, because only a real cleanroom serves the plant. */
    public static MultiPredicate maintenance() {
        var cleaning = Set.<Block>of(GTMachines.CLEANING_MAINTENANCE_HATCH.getBlock(),
                GTOMachines.STERILE_CLEANING_MAINTENANCE_HATCH.getBlock(),
                GTOMachines.LAW_CLEANING_MAINTENANCE_HATCH.getBlock(),
                GTOMachines.CLEANING_CONFIGURATION_MAINTENANCE_HATCH.getBlock(),
                GTOMachines.STERILE_CONFIGURATION_CLEANING_MAINTENANCE_HATCH.getBlock(),
                GTOMachines.LAW_CONFIGURATION_CLEANING_MAINTENANCE_HATCH.getBlock());
        var hatches = PartAbility.MAINTENANCE.getAllBlocks().stream().filter(block -> !cleaning.contains(block)).toList();
        return Predicates.builder(PartAbility.MAINTENANCE.getName())
                .predicate(cell -> hatches.contains(cell.state().getBlock()))
                .blocks(hatches)
                .contents(text -> text.append(PartAbility.MAINTENANCE.getName()))
                .errorHandler((cell, predicate) -> {
                    if (cleaning.contains(cell.state().getBlock())) {
                        cell.clearErrors(); // The other parts that fit this cell do not help the player.
                        cell.appendError(PatternStringError.of(
                                Component.translatable("gtoceum_tooltips.processing_plant.2"), cell.pos()));
                    } else cell.appendError(new PartAbilityError(cell.pos(), PartAbility.MAINTENANCE));
                })
                .toMultiPredicate();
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
