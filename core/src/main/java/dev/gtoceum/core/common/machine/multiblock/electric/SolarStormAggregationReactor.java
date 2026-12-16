// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/SolarStormAggregationReactor.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Match the solar surface weather rule used by the pack’s AE links.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.CrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.space.SpaceEnvironment;

public final class SolarStormAggregationReactor extends CrossRecipeMultiblockMachine {
    public SolarStormAggregationReactor(BlockEntityCreationInfo info) {
        super(info, ElectricMultiblockMachine::getHatchParallel);
    }

    public boolean stormActive() {
        return SpaceEnvironment.solarStorm(getLevel());
    }

    @Override public boolean beforeWorking(GTRecipe recipe) { return stormActive() && super.beforeWorking(recipe); }
    @Override public boolean onWorking() { return stormActive() && super.onWorking(); }
}
