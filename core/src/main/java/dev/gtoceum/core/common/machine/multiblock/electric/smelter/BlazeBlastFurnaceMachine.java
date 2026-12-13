// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at a5edd56b:
// src/main/java/com/gtocore/common/machine/multiblock/electric/smelter/BlazeBlastFurnaceMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's coil multiblock for GregTech Modern 8, with
//   GregTech Modern 8's blast furnace overclock in place of GTOLib's upgradeable one, and a recipe logic that waits
//   while there is too little blaze.
package dev.gtoceum.core.common.machine.multiblock.electric.smelter;

import dev.gtoceum.core.api.machine.multiblock.CoilCustomParallelMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;

import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;

/**
 * The Blaze Blast Furnace: a blast furnace that runs 64 parallels at half the duration, and burns blaze, 10 mB a
 * second doubled for every voltage tier past MV, to start and keep running.
 */
public final class BlazeBlastFurnaceMachine extends CoilCustomParallelMultiblockMachine implements IOwnRecipeModifier {

    public static final String BLAZE_SHORT = "gtoceum_core.issue.blaze_short";

    public BlazeBlastFurnaceMachine(BlockEntityCreationInfo info) {
        super(info, new BlazeRecipeLogic(), m -> 64);
    }

    /** The blaze a second of running burns, in mB. */
    public long getBlazePerSecond() {
        return (1L << Math.max(0, getTier() - 2)) * 10L;
    }

    private GTRecipe blazeRecipe() {
        return GTRecipeBuilder.ofRaw().inputFluids(GTMaterials.Blaze.getFluid((int) getBlazePerSecond())).build();
    }

    /** Burns a second's blaze from the input hatches, if there is enough. */
    public boolean burnBlaze() {
        GTRecipe blaze = blazeRecipe();
        return RecipeHelper.matchRecipe(this, blaze).isSuccess() &&
                RecipeHelper.handleRecipeIO(this, blaze, IO.IN, getRecipeLogic().getChanceCaches()).isSuccess();
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        if (!RecipeHelper.matchRecipe(this, blazeRecipe()).isSuccess()) {
            return ModifierFunction.cancel(Component.translatable(BLAZE_SHORT));
        }
        return r -> {
            GTRecipe modified = ModifierFunction.builder().durationMultiplier(0.5).build().apply(r);
            if (modified == null) return null;
            modified = IParallelMachine.PARALLEL.getModifier(this, modified).apply(modified);
            if (modified == null) return null;
            return GTRecipeModifiers.ebfOverclock(this, modified).apply(modified);
        };
    }

    @Override
    public boolean beforeWorking(@Nullable GTRecipe recipe) {
        return super.beforeWorking(recipe) && burnBlaze();
    }

    /** Burns blaze every second of a run, and waits while there is too little. */
    private static final class BlazeRecipeLogic extends RecipeLogic {

        @Override
        public ActionResult handleTickRecipe(GTRecipe recipe) {
            if (getMachine() instanceof BlazeBlastFurnaceMachine furnace && furnace.getOffsetTimer() % 20 == 0 &&
                    !furnace.burnBlaze()) {
                return ActionResult.fail(Component.translatable(BLAZE_SHORT), null, IO.IN);
            }
            return super.handleTickRecipe(recipe);
        }
    }
}
