// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Keep the fitting requirements on the paid copy. Recheck them for each active job, including after repairs. */
public class FittedRecipeLogic extends ThreadedRecipeLogic {
    public static GTRecipe privateData(GTRecipe source, GTRecipe job) {
        // GTRecipe.copy() shares its tag with the recipe from the reload index.
        if (job == source) job = job.copy();
        job.data = job.data.copy();
        return job;
    }

    @Override
    protected final @Nullable Component missingEquipment(GTRecipe job) {
        return ((IParallelMachine) getMachine()).rejectRecipe(job);
    }
}
