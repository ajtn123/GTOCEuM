// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/space/SpaceElevatorDataModuleMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the existing team-bound holder and loaded elevator links.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.machine.multiblock.part.research.SimpleResearchTagPartMachine;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

public final class EngineeringModule extends ElectricMultiblockMachine {
    @SaveField private int remainder;
    @SaveField private UUID team;

    public EngineeringModule(BlockEntityCreationInfo info) { super(info); }

    static void record(SpaceElevatorMachine lift, int works) {
        if (!(lift.getLevel() instanceof ServerLevel level) || works <= 0) return;
        var owner = TeamResearch.team(lift.getOwnerUUID());
        if (owner == null) return;
        var front = lift.getFrontFacing();
        for (int side : new int[]{-3, 3}) {
            var pos = lift.getBlockPos().relative(front.getClockWise(), side);
            if (level.hasChunkAt(pos) && MetaMachine.getMachine(level, pos) instanceof EngineeringModule module &&
                    module.isFormed() && module.getFrontFacing() == front && StationNode.owned(module, owner)) {
                int threshold = Math.max(1, dev.gtoceum.core.config.GTORules.SPACE_DATA_WORKS.get() * 4 / (3 + lift.getTier()));
                long total = (owner.equals(module.team) ? module.remainder : 0L) + works;
                module.team = owner;
                module.remainder = (int) (total % threshold);
                level.getBlockEntity(pos).setChanged();
                if (total >= threshold) SimpleResearchTagPartMachine.collect(module, ResearchTag.INTERSTELLAR_ENGINEERING,
                        total / threshold * (linked(level, lift, owner) ? 2 : 1));
            }
        }
    }

    private static boolean linked(ServerLevel level, SpaceElevatorMachine lift, UUID team) {
        var body = SpaceBody.of(level.dimension());
        if (body == null || body.orbit() == null) return false;
        var orbit = level.getServer().getLevel(body.orbit());
        var pos = lift.getBlockPos();
        if (orbit == null || !orbit.hasChunkAt(pos)) return false;
        for (var other : orbit.getChunkAt(pos).getBlockEntities().keySet()) {
            if (other.getX() == pos.getX() && other.getZ() == pos.getZ() &&
                    MetaMachine.getMachine(orbit, other) instanceof StationNode node &&
                    node.part == SpaceInfrastructure.Part.CONNECTOR && StationNode.owned(node, team) &&
                    node.network().ready()) return true;
        }
        return false;
    }
}
