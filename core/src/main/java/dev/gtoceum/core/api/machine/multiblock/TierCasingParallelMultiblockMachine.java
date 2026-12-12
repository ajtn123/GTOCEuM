// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import org.jetbrains.annotations.Nullable;

import java.util.function.ToLongFunction;

/** GTOLib's multiblock with tiered blocks and a parallel limit of its own. A stand-in written from GTOCore's usage. */
public class TierCasingParallelMultiblockMachine extends CustomParallelMultiblockMachine implements ITierCasingMachine {

    private final TierCasings tierCasings;

    @SuppressWarnings("unchecked")
    public TierCasingParallelMultiblockMachine(BlockEntityCreationInfo info,
                                               ToLongFunction<? super TierCasingParallelMultiblockMachine> parallelLimit,
                                               String... tierKeys) {
        super(info, machine -> parallelLimit.applyAsLong((TierCasingParallelMultiblockMachine) machine));
        this.tierCasings = new TierCasings(tierKeys);
    }

    public static MachineInstanceFactory<TierCasingParallelMultiblockMachine> createParallel(
            ToLongFunction<? super TierCasingParallelMultiblockMachine> parallelLimit, String... tierKeys) {
        return info -> new TierCasingParallelMultiblockMachine(info, parallelLimit, tierKeys);
    }

    /** GTOLib's flag is not known from GTOCore's usage and is ignored. */
    public static MachineInstanceFactory<TierCasingParallelMultiblockMachine> createParallel(
            ToLongFunction<? super TierCasingParallelMultiblockMachine> parallelLimit, boolean flag,
            String... tierKeys) {
        return createParallel(parallelLimit, tierKeys);
    }

    @Override
    public TierCasings getTierCasings() {
        return tierCasings;
    }

    @Override
    public void formStructure(String substructureName) {
        super.formStructure(substructureName);
        tierCasings.read(getPatternState(substructureName));
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe recipe) {
        return tierCasings.allows(this, recipe) ? super.doModifyRecipe(recipe) : null;
    }
}
