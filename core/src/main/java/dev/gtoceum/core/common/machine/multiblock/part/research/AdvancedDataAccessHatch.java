// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/mixin/gtm/machine/DataAccessHatchMachineMixin.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Override the inventory size only for the three GTO hatches.
package dev.gtoceum.core.common.machine.multiblock.part.research;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.common.machine.multiblock.part.DataAccessHatchMachine;

public final class AdvancedDataAccessHatch extends DataAccessHatchMachine {
    public AdvancedDataAccessHatch(BlockEntityCreationInfo info, int tier) {
        super(info, tier, false);
    }

    @Override
    protected int getInventorySize() {
        return switch (getTier()) {
            case GTValues.UHV -> 25;
            case GTValues.UIV -> 36;
            case GTValues.OpV -> 49;
            default -> super.getInventorySize();
        };
    }
}
