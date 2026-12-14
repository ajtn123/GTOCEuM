// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/AdvancedSemipermeableMembraneHatch.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Provide nine selectable slots for single-batch reactions.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;

public final class AdvancedSemipermeableMembraneHatch extends SemipermeableMembraneHatch {
    public AdvancedSemipermeableMembraneHatch(BlockEntityCreationInfo info) {
        super(info, 9);
    }
}
