// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/noenergy/LargeCokeOvenMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's coke oven, with GTOCore's 8
//   parallels from its definition's modifier; its output tank keeps the coke oven's size.
package dev.gtoceum.core.common.machine.multiblock.noenergy;

import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.common.machine.multiblock.primitive.CokeOvenMachine;

/** The Large Coke Oven: a coke oven that runs 8 parallels. */
public final class LargeCokeOvenMachine extends CokeOvenMachine implements IParallelMachine, IOwnRecipeModifier {

    public LargeCokeOvenMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override
    public long getParallelLimit() {
        return isFormed() ? 8 : 1;
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return IParallelMachine.PARALLEL.getModifier(this, recipe);
    }
}
