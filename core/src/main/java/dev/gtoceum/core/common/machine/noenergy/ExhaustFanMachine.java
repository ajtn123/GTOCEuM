// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/noenergy/ExhaustFanMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern muffler checks for a direct exhaust with three blocks of clearance.
package dev.gtoceum.core.common.machine.noenergy;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.machine.multiblock.part.MufflerPartMachine;

public final class ExhaustFanMachine extends MufflerPartMachine {
    public ExhaustFanMachine(BlockEntityCreationInfo info) {
        super(info, GTValues.LV);
    }

    @Override public boolean isFrontFaceFree() {
        for (int distance = 1; distance <= 3; distance++) {
            if (!getLevel().isEmptyBlock(getBlockPos().relative(getFrontFacing(), distance))) return false;
        }
        return true;
    }
}
