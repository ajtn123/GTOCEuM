// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/machine/part/IVacuumPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and adapted to GregTech Modern 8's machine lookup.
package dev.gtoceum.core.api.machine.part;

import dev.gtoceum.core.api.machine.feature.IVacuumMachine;

import com.gregtechceu.gtceu.api.machine.MetaMachine;

import net.minecraft.core.Direction;

/**
 * A multiblock part that passes a vacuum to its multiblock. By default it passes on the vacuum of a vacuum machine
 * beside it.
 */
public interface IVacuumPartMachine extends IVacuumMachine {

    @Override
    default int getVacuumTier() {
        var level = self().getLevel();
        if (level == null) return 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var pos = self().getBlockPos().relative(side);
            if (level.hasChunkAt(pos) && MetaMachine.getMachine(level, pos) instanceof IVacuumMachine vacuum &&
                    !(vacuum instanceof IVacuumPartMachine)) {
                return vacuum.getVacuumTier();
            }
        }
        return 0;
    }
}
