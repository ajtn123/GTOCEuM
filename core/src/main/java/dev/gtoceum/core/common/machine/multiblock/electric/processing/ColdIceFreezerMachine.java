// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/processing/ColdIceFreezerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's custom parallel multiblock for GregTech Modern
//   8, with its definition's modifiers (64 parallels at half the duration, GregTech's overclock) in the machine and
//   a recipe logic that waits while there is too little ice. GTOLib's upgrade and power amplifier modifiers are not
//   ported.
// - The atomization module is a structure module, which is not ported yet, so the atomization condensation recipes
//   do not run.
package dev.gtoceum.core.common.machine.multiblock.electric.processing;

import dev.gtoceum.core.api.machine.multiblock.CustomParallelMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;
import dev.gtoceum.core.api.machine.trait.FluidUpkeepRecipeLogic;
import dev.gtoceum.core.api.pattern.StructureModules;
import dev.gtoceum.core.common.data.GTORecipeTypes;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.fluids.FluidStack;

import org.jetbrains.annotations.Nullable;

/**
 * The Cold Ice Freezer: a vacuum freezer that runs 64 parallels at half the duration, and burns ice, 10 mB a second
 * doubled for every voltage tier past MV, to start and keep running.
 */
public final class ColdIceFreezerMachine extends CustomParallelMultiblockMachine
                                         implements IOwnRecipeModifier, FluidUpkeepRecipeLogic.Machine {

    public static final String ICE_SHORT = "gtoceum_core.issue.ice_short";
    public static final String ATOMIZATION = "gtoceum_core.multiblock.cold_ice_freezer.atomization";

    public ColdIceFreezerMachine(BlockEntityCreationInfo info) {
        super(info, new FluidUpkeepRecipeLogic(), m -> 64);
    }

    /** The ice a second of running burns, in mB. */
    public long getIcePerSecond() {
        return (1L << Math.max(0, getTier() - 2)) * 10L;
    }

    @Override
    public FluidStack getUpkeep() {
        return GTMaterials.Ice.getFluid((int) getIcePerSecond());
    }

    @Override
    public Component getUpkeepShortReason() {
        return Component.translatable(ICE_SHORT);
    }

    /** The atomization condensation recipes need the atomization module. */
    public boolean recipeTypeAvailable(GTRecipeType type) {
        return type != GTORecipeTypes.ATOMIZATION_CONDENSATION_RECIPES.get() ||
                StructureModules.has(this, ATOMIZATION);
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        if (!hasUpkeep()) return ModifierFunction.cancel(getUpkeepShortReason());
        return r -> {
            GTRecipe modified = ModifierFunction.builder().durationMultiplier(0.5).build().apply(r);
            if (modified == null) return null;
            modified = IParallelMachine.PARALLEL.getModifier(this, modified).apply(modified);
            if (modified == null) return null;
            return GTRecipeModifiers.OC_NON_PERFECT_SUBTICK.getModifier(this, modified).apply(modified);
        };
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe recipe) {
        if (!recipeTypeAvailable(recipe.recipeType)) {
            StructureModules.recordMissing(this, recipe, ATOMIZATION);
            return null;
        }
        return super.doModifyRecipe(recipe);
    }

    @Override
    public boolean beforeWorking(@Nullable GTRecipe recipe) {
        return super.beforeWorking(recipe) && burnUpkeep();
    }
}
