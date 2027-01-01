// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.water;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import org.jetbrains.annotations.Nullable;

public final class AtmosphericCondenser extends SimpleTieredMachine implements CustomRecipeLogic.Holder {
    public AtmosphericCondenser(BlockEntityCreationInfo info) {
        super(info, GTValues.MV, new WaterCycle(), tier -> 16000);
        getRecipeLogic().setKeepSubscribing(true);
    }

    @Override public @Nullable GTRecipe createCustomRecipe() {
        return WaterCycle.collect(this, 4, 20, 16);
    }
}
