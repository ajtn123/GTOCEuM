// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import dev.gtoceum.core.common.data.GTORecipeDataKeys;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import org.jetbrains.annotations.Nullable;

import java.util.function.ToLongFunction;

/**
 * GTOLib's cross-recipe multiblock with tiered blocks. Like {@link CrossRecipeMultiblockMachine}, this stand-in runs
 * one recipe at a time with GTOLib's parallel limit.
 */
public class TierCasingCrossRecipeMultiblockMachine extends CrossRecipeMultiblockMachine implements ITierCasingMachine {

    private final TierCasings tierCasings;

    public TierCasingCrossRecipeMultiblockMachine(BlockEntityCreationInfo info,
                                                  ToLongFunction<? super TierCasingCrossRecipeMultiblockMachine> parallelLimit,
                                                  String... tierKeys) {
        super(info, machine -> parallelLimit.applyAsLong((TierCasingCrossRecipeMultiblockMachine) machine));
        this.tierCasings = new TierCasings(tierKeys);
    }

    public static MachineInstanceFactory<TierCasingCrossRecipeMultiblockMachine> createParallel(
            ToLongFunction<? super TierCasingCrossRecipeMultiblockMachine> parallelLimit, String... tierKeys) {
        return info -> new TierCasingCrossRecipeMultiblockMachine(info, parallelLimit, tierKeys);
    }

    /** A machine whose parallel limit is 4 to the power of its glass tier, as GTOCore's glass parallel tooltip says. */
    public static MachineInstanceFactory<TierCasingCrossRecipeMultiblockMachine> createGasTieredParallel() {
        return createParallel(machine -> glassParallel(machine), GTORecipeDataKeys.GLASS_TIER);
    }

    /** 4 to the power of the machine's glass tier. */
    public static long glassParallel(ITierCasingMachine machine) {
        return 1L << (2 * Math.min(31, machine.getCasingTier(GTORecipeDataKeys.GLASS_TIER)));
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
