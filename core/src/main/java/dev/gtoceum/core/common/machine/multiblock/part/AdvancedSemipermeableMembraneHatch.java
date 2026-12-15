// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/AdvancedSemipermeableMembraneHatch.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Provide nine slots and cap parallel batches at Modern's integer limit.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;

public final class AdvancedSemipermeableMembraneHatch extends SemipermeableMembraneHatch {
    public AdvancedSemipermeableMembraneHatch(BlockEntityCreationInfo info) {
        super(info, 9);
    }

    @Override
    public int parallelLimit(int remaining) {
        return super.parallelLimit(super.parallelLimit(remaining));
    }

    @Override
    public int wear(int runs) {
        return super.wear(super.wear(runs));
    }
}
