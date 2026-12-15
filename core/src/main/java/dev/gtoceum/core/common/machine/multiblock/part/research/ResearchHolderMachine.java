// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/research/ResearchHolderMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: use a single filtered GregTech input slot, consumed when the station starts.
package dev.gtoceum.core.common.machine.multiblock.part.research;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeHandlerList;
import dev.gtoceum.core.api.machine.part.ItemPartMachine;
import dev.gtoceum.core.api.research.DataCrystal;

import java.util.List;

public final class ResearchHolderMachine extends ItemPartMachine {
    public ResearchHolderMachine(BlockEntityCreationInfo info) {
        super(info, 1, stack -> DataCrystal.capacity(stack) > 0);
    }

    @Override
    public List<RecipeHandlerList> getRecipeHandlers() {
        return List.of(getHandlerList());
    }
}
