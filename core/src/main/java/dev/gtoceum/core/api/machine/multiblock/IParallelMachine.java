// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import org.jetbrains.annotations.Nullable;
import net.minecraft.network.chat.Component;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;

/**
 * A multiblock that runs a recipe several times at once, up to its own limit. GTOLib's machines each worked out their
 * parallel limit; the stand-ins for them say it here, and {@link #PARALLEL} applies it.
 */
public interface IParallelMachine {

    /** Runs a recipe as many times as the machine's limit, its inputs and its power allow. */
    RecipeModifier PARALLEL = IParallelMachine::parallel;

    /**
     * GTOLib's parallelizable machines: the machine's own limit when it has one, otherwise its Parallel Hatch's. The
     * stand-ins that take the hatch's parallel already count it in their own limit, so it is not applied twice.
     */
    RecipeModifier PARALLEL_OR_HATCH = IParallelMachine::parallelOrHatch;

    /**
     * GregTech Odyssey's fork's accurate parallel: runs a recipe as many times as the limit, the inputs and the
     * power allow, without overclocking.
     */
    static RecipeModifier accurateParallel(long limit) {
        return (machine, recipe) -> parallel(machine, recipe, limit);
    }

    /** How many times the machine may run a recipe at once. */
    long getParallelLimit();

    /** Why the machine cannot run the recipe at all, or null when it can. */
    default @Nullable Component rejectRecipe(GTRecipe recipe) {
        return null;
    }

    private static ModifierFunction parallel(MetaMachine machine, GTRecipe recipe) {
        if (!(machine instanceof IParallelMachine parallelMachine)) return ModifierFunction.IDENTITY;
        var reason = parallelMachine.rejectRecipe(recipe);
        if (reason != null) return ModifierFunction.cancel(reason);
        return parallel(machine, recipe, parallelMachine.getParallelLimit());
    }

    private static ModifierFunction parallelOrHatch(MetaMachine machine, GTRecipe recipe) {
        if (machine instanceof IParallelMachine parallelMachine) {
            var reason = parallelMachine.rejectRecipe(recipe);
            if (reason != null) return ModifierFunction.cancel(reason);
        }
        long limit = machine instanceof IParallelMachine parallelMachine ? parallelMachine.getParallelLimit() : 1;
        if (limit <= 1 && machine instanceof MultiblockControllerMachine controller && controller.isFormed()) {
            limit = controller.getParallelHatch().map(hatch -> (long) hatch.getCurrentParallel()).orElse(1L);
        }
        return parallel(machine, recipe, limit);
    }

    private static ModifierFunction parallel(MetaMachine machine, GTRecipe recipe, long limit) {
        if (limit <= 1) return ModifierFunction.IDENTITY;
        int parallels = ParallelLogic.getParallelAmount(machine, recipe, (int) Math.min(Integer.MAX_VALUE, limit));
        if (parallels <= 1) return ModifierFunction.IDENTITY;
        return ModifierFunction.builder()
                .modifyAllContents(ContentModifier.multiplier(parallels))
                .eutMultiplier(parallels)
                .parallels(parallels)
                .build();
    }
}
