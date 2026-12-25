// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.server.level.ServerLevel;

/** Apply only the strongest powered same-team field. Never load a neighboring chunk to find a controller. */
public final class DrillingControlCenterMachine extends ElectricMultiblockMachine {
    private long validUntil = -1;
    public DrillingControlCenterMachine(BlockEntityCreationInfo info) { super(info); }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (getOffsetTimer() % 20 != 0 || !isFormed() || !isWorkingEnabled() || getTier() <= GTValues.IV
                    || energyContainer == null) return;
            long cost = 20L * GTValues.VA[getTier()];
            if (energyContainer.getEnergyStored() >= cost && energyContainer.changeEnergy(-cost) == -cost)
                validUntil = getLevel().getGameTime() + 20;
        });
    }

    @Override public void invalidateStructure(String name) {
        validUntil = -1;
        super.invalidateStructure(name);
    }

    public static double multiplier(MetaMachine rig) {
        var team = TeamResearch.team(rig.getOwnerUUID());
        if (team == null || !(rig.getLevel() instanceof ServerLevel level)) return 1;
        var origin = rig.getBlockPos();
        int best = GTValues.IV;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            var chunk = level.getChunkSource().getChunkNow((origin.getX() >> 4) + x, (origin.getZ() >> 4) + z);
            if (chunk == null) continue;
            for (var pos : chunk.getBlockEntities().keySet()) {
                if (origin.distSqr(pos) <= 256 && MetaMachine.getMachine(level, pos) instanceof DrillingControlCenterMachine center
                        && center.isFormed() && center.isWorkingEnabled() && center.validUntil >= level.getGameTime()
                        && team.equals(TeamResearch.team(center.getOwnerUUID()))) best = Math.max(best, center.getTier());
            }
        }
        return Math.pow(1.5, best - GTValues.IV);
    }
}
