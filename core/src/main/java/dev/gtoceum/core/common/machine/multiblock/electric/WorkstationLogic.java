// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.electric;

import dev.gtoceum.core.common.data.GTORecipeTypes;

final class WorkstationLogic extends ElectrochemicalMachine.ReactionLogic {
    @Override public boolean threaded() { return true; }

    @Override
    protected boolean searchSelected() {
        if (getRLMachine().getRecipeType() == GTORecipeTypes.ELECTROPLATING_RECIPES.get()) return searchPairs();
        return super.searchSelected();
    }
}
