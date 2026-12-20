// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/machine/mana/multiblock/PulseMachineMaintenancePedestal.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Find same-team maintenance hatches in loaded chunks instead of GTOLib callbacks.
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.MaintenanceHatchPartMachine;
import dev.gtoceum.core.api.machine.multiblock.NoEnergyMultiblockMachine;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.server.level.ServerLevel;

public final class PulsePedestal extends NoEnergyMultiblockMachine {
    private static final int RANGE = 12;
    public PulsePedestal(BlockEntityCreationInfo info) { super(info); }

    public void pulse(int mana) {
        if (mana < 240 || !isFormed() || !isWorkingEnabled() || !(getLevel() instanceof ServerLevel level)) return;
        var owner = TeamResearch.team(getOwnerUUID());
        if (owner == null) return;
        var center = getBlockPos();
        MaintenanceHatchPartMachine selected = null;
        int matches = 0;
        for (int x = (center.getX() - RANGE) >> 4; x <= (center.getX() + RANGE) >> 4; x++) {
            for (int z = (center.getZ() - RANGE) >> 4; z <= (center.getZ() + RANGE) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var pos : chunk.getBlockEntities().keySet()) {
                    if (center.distSqr(pos) <= RANGE * RANGE &&
                            MetaMachine.getMachine(level, pos) instanceof MaintenanceHatchPartMachine hatch &&
                            hatch.hasMaintenanceProblems() && owner.equals(TeamResearch.team(hatch.getOwnerUUID())) &&
                            level.getRandom().nextInt(++matches) == 0) selected = hatch;
                }
            }
        }
        if (selected != null) selected.setMaintenanceFixed(Integer.numberOfTrailingZeros(~selected.getMaintenanceProblems()));
    }
}
