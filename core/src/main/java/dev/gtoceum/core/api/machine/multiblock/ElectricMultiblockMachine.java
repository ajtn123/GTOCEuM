// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;

import java.util.function.ToLongFunction;

/**
 * GTOLib's electric multiblock, which most of GTOCore's multiblocks are or extend. GTOLib is not available, so this
 * stand-in is GregTech Modern 8's workable electric multiblock with a parallel limit, written from GTOCore's usage.
 * It runs one recipe at a time unless a factory gives it a limit.
 */
public class ElectricMultiblockMachine extends WorkableElectricMultiblockMachine implements IParallelMachine {

    private final ToLongFunction<? super ElectricMultiblockMachine> parallelLimit;

    public ElectricMultiblockMachine(BlockEntityCreationInfo info) {
        this(info, machine -> 1);
    }

    public ElectricMultiblockMachine(BlockEntityCreationInfo info,
                                     ToLongFunction<? super ElectricMultiblockMachine> parallelLimit) {
        super(info, new RecoverableRecipeLogic());
        this.parallelLimit = parallelLimit;
    }

    public ElectricMultiblockMachine(BlockEntityCreationInfo info, RecipeLogic recipeLogic,
                                     ToLongFunction<? super ElectricMultiblockMachine> parallelLimit) {
        super(info, recipeLogic);
        this.parallelLimit = parallelLimit;
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        if (getRecipeLogic() instanceof RecoverableRecipeLogic jobs) jobs.afterFormation(this);
    }

    @Override
    public void invalidateStructure(String name) {
        if (getRecipeLogic() instanceof RecoverableRecipeLogic jobs) jobs.beforeInvalidation();
        super.invalidateStructure(name);
    }

    @Override
    public long getParallelLimit() {
        return isFormed() ? Math.max(1, parallelLimit.applyAsLong(this)) : 1;
    }

    /** The current parallel of the machine's Parallel Hatch, or 1 without one. */
    public long getHatchParallel() {
        return getParallelHatch().map(hatch -> (long) hatch.getCurrentParallel()).orElse(1L);
    }
}
