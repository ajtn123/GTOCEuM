// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.part.TieredPartMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

/** The tooltip specifies a duration divisor of tier minus six per fourfold increase in EU/t. */
public final class OverclockPartMachine extends TieredPartMachine {
    public OverclockPartMachine(BlockEntityCreationInfo info, int tier) { super(info, tier); }

    @Override
    public GTRecipe modifyRecipe(GTRecipe recipe) {
        if (recipe.ocLevel <= 0 || recipe.duration <= 1 || getTier() <= 8) return recipe;
        // Modern has already halved the duration for each standard electric overclock.
        var result = recipe.copy();
        result.duration = Math.max(1, (int) (result.duration * Math.pow(2.0 / (getTier() - 6), recipe.ocLevel)));
        return result;
    }
}
