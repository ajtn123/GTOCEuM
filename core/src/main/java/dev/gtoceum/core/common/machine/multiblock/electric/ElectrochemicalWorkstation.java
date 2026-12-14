// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/ElectrochemicalWorkstation.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern's active recipe type, shared inputs and coil parallelism for one recipe at a time.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine;
import dev.gtoceum.core.common.machine.multiblock.part.SemipermeableMembraneHatch;
import org.jetbrains.annotations.Nullable;

public final class ElectrochemicalWorkstation extends CoilMultiblockMachine {
    public ElectrochemicalWorkstation(BlockEntityCreationInfo info) {
        super(info, new ElectrochemicalMachine.ReactionLogic(), CoilMultiblockMachine::getCoilParallel);
    }

    @Nullable SemipermeableMembraneHatch hatch() {
        for (var part : getParts()) {
            if (part instanceof SemipermeableMembraneHatch hatch) return hatch;
        }
        return null;
    }

    @Override
    public long getParallelLimit() {
        var logic = (ElectrochemicalMachine.ReactionLogic) getRecipeLogic();
        return logic.parallelLimit(hatch(), super.getParallelLimit());
    }
}
