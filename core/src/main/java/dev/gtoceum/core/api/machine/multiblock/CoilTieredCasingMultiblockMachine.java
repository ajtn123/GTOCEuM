// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import dev.gtoceum.core.common.data.GTORecipeDataKeys;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import org.jetbrains.annotations.Nullable;

import java.util.function.ToLongFunction;

/** GTOLib's coil multiblock with tiered blocks. A stand-in written from GTOCore's usage. */
public class CoilTieredCasingMultiblockMachine extends CoilMultiblockMachine implements ITierCasingMachine {

    private final TierCasings tierCasings;

    public CoilTieredCasingMultiblockMachine(BlockEntityCreationInfo info,
                                             ToLongFunction<? super CoilTieredCasingMultiblockMachine> parallelLimit,
                                             String... tierKeys) {
        super(info, machine -> parallelLimit.applyAsLong((CoilTieredCasingMultiblockMachine) machine));
        this.tierCasings = new TierCasings(tierKeys);
    }

    /**
     * A machine whose parallel limit is 4 to the power of its glass tier. GTOLib's two flags are not known from
     * GTOCore's usage and are ignored.
     */
    public static MachineInstanceFactory<CoilTieredCasingMultiblockMachine> createGlassTieredParallel(boolean first,
                                                                                                      boolean second) {
        return info -> new CoilTieredCasingMultiblockMachine(info, TierCasingCrossRecipeMultiblockMachine::glassParallel,
                GTORecipeDataKeys.GLASS_TIER);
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
