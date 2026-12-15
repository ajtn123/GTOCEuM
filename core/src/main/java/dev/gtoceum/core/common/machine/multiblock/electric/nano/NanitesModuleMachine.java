// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/nano/NanitesModuleMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Check the live GT8 parent, module family and parent coil temperature at recipe selection.
package dev.gtoceum.core.common.machine.multiblock.electric.nano;

import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

public final class NanitesModuleMachine extends ElectricMultiblockMachine {
    NanitesIntegratedMachine center;
    final int type;

    public NanitesModuleMachine(BlockEntityCreationInfo info, int type) {
        super(info, ElectricMultiblockMachine::getHatchParallel);
        this.type = type;
    }

    @Override
    public GTRecipe doModifyRecipe(GTRecipe recipe) {
        if (center == null || !center.connected(this) || recipe.data.getIntOr(GTORecipeDataKeys.MODULE, 0) != type ||
                recipe.data.getIntOr("ebf_temp", 0) > center.getTemperature()) return null;
        return center.preserve(super.doModifyRecipe(recipe));
    }
}
