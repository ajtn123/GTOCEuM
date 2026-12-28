// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/machine/part/IVacuumPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and adapted to GregTech Modern 8's machine lookup.
// - Select the strongest active pump in loaded chunks, regardless of placement order.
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
        return adjacentTier(self(), false);
    }

    /** A controller can use a nearby hatch. Interfaces never relay each other. */
    static int adjacentTier(MetaMachine machine, boolean allowParts) {
        var level = machine.getLevel();
        if (level == null) return 0;
        int best = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var pos = machine.getBlockPos().relative(side);
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk != null && MetaMachine.getMachine(chunk, pos) instanceof IVacuumMachine vacuum &&
                    (allowParts || !(vacuum instanceof IVacuumPartMachine))) {
                best = Math.max(best, vacuum.getVacuumTier());
            }
        }
        return best;
    }
}
