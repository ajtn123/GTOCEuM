// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.trait;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeCapabilityHolder;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import dev.gtoceum.core.api.machine.multiblock.RecoverableRecipeLogic;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * A recipe logic for GTOCore's machines that burn a fluid every second they run, such as the Blaze Blast Furnace's
 * blaze: it waits, as GTOLib's machines did, while there is too little.
 */
public class FluidUpkeepRecipeLogic extends RecoverableRecipeLogic {

    /** A machine that burns a fluid every second it runs. */
    public interface Machine extends IRecipeCapabilityHolder, IRecipeLogicMachine {

        /** The fluid a second of running burns. */
        FluidStack getUpkeep();

        /** Why the machine waits without its fluid. */
        Component getUpkeepShortReason();

        /** Whether the input hatches hold a second's fluid. */
        default boolean hasUpkeep() {
            return RecipeHelper.matchRecipe(this, upkeepRecipe(getUpkeep())).isSuccess();
        }

        /** Burns a second's fluid from the input hatches, if there is enough. */
        default boolean burnUpkeep() {
            GTRecipe upkeep = upkeepRecipe(getUpkeep());
            return RecipeHelper.matchRecipe(this, upkeep).isSuccess() &&
                    RecipeHelper.handleRecipeIO(this, upkeep, IO.IN, getRecipeLogic().getChanceCaches()).isSuccess();
        }
    }

    private static GTRecipe upkeepRecipe(FluidStack fluid) {
        return GTRecipeBuilder.ofRaw().inputFluids(fluid).build();
    }

    @Override
    public ActionResult handleTickRecipe(GTRecipe recipe) {
        if (getMachine() instanceof Machine machine && getMachine().getOffsetTimer() % 20 == 0 &&
                !machine.burnUpkeep()) {
            return ActionResult.fail(machine.getUpkeepShortReason(), null, IO.IN);
        }
        return super.handleTickRecipe(recipe);
    }
}
