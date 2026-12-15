// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TieredEnergyMachine;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.api.space.SpaceInfrastructure.Part;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.UUID;

/** A workspace is the connected component of loaded modules belonging to one team. */
public final class StationNode extends TieredEnergyMachine {
    public final Part part;
    private long poweredUntil = Long.MIN_VALUE;

    public StationNode(BlockEntityCreationInfo info, Part part) {
        super(info, GTValues.HV, false);
        this.part = part;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (part == Part.CORE && getLevel() instanceof ServerLevel) {
            subscribeServerTick(() -> {
                if (getOffsetTimer() % 20 == 0) supply();
            });
        }
    }

    static boolean owned(MetaMachine machine, UUID team) {
        return team != null && team.equals(TeamResearch.team(machine.getOwnerUUID()));
    }

    public record Network(StationNode core, int size, int extensions, boolean environment, boolean dock) {
        public int capacity() { return Math.min(32, 4 + extensions * 4); }
        public long demand() { return 20L * (32 + 12 * size); }
        public boolean ready() {
            return core != null && size <= capacity() && environment && dock &&
                    core.poweredUntil > core.getLevel().getGameTime() && core.paid >= demand();
        }
    }

    private long paid;

    public Network network() {
        var team = TeamResearch.team(getOwnerUUID());
        if (team == null || !(getLevel() instanceof ServerLevel level) || !SpaceBody.isOrbit(level.dimension()))
            return new Network(null, 0, 0, false, false);
        var queue = new ArrayDeque<StationNode>();
        var seen = new HashSet<BlockPos>();
        queue.add(this);
        seen.add(getBlockPos());
        int extensions = 0;
        boolean environment = false, dock = false;
        StationNode core = null;
        while (!queue.isEmpty()) {
            var node = queue.remove();
            switch (node.part) {
                case CORE -> {
                    if (core != null) return new Network(null, seen.size(), extensions, environment, dock);
                    core = node;
                }
                case EXPANSION -> extensions++;
                case ENVIRONMENT -> environment = true;
                case DOCK -> dock = true;
                default -> {}
            }
            for (var direction : Direction.values()) {
                var pos = node.getBlockPos().relative(direction);
                if (!seen.contains(pos) && level.hasChunkAt(pos) &&
                        MetaMachine.getMachine(level, pos) instanceof StationNode next && owned(next, team)) {
                    if (seen.size() >= 32) return new Network(null, seen.size(), extensions, environment, dock);
                    seen.add(pos);
                    queue.add(next);
                }
            }
        }
        return new Network(core, seen.size(), extensions, environment, dock);
    }

    void supply() {
        var net = network();
        if (net.core != this || !net.dock || !net.environment || net.size > net.capacity()) return;
        long cost = net.demand();
        if (energyContainer.getEnergyStored() >= cost && energyContainer.removeEnergy(cost) == cost) {
            paid = cost;
            poweredUntil = getLevel().getGameTime() + 20;
        }
    }

    public static boolean workspace(MetaMachine machine) {
        if (!(machine.getLevel() instanceof ServerLevel level) || !SpaceBody.isOrbit(level.dimension())) return false;
        var team = TeamResearch.team(machine.getOwnerUUID());
        for (var direction : Direction.values()) {
            var pos = machine.getBlockPos().relative(direction);
            if (level.hasChunkAt(pos) && MetaMachine.getMachine(level, pos) instanceof StationNode node &&
                    node.part == Part.DOCK && owned(node, team) && node.network().ready()) return true;
        }
        return false;
    }

    @Override
    public InteractionResult onUse(ExtendedUseOnContext context) {
        if (context.getPlayer() instanceof ServerPlayer player) {
            if (!owned(this, TeamResearch.team(player.getUUID()))) {
                player.sendSystemMessage(Component.translatable("gtoceum_core.space.foreign"));
            } else if (part == Part.CONNECTOR && player.isShiftKeyDown()) {
                SpaceElevatorMachine.travel(player, this);
            } else {
                var net = network();
                player.sendSystemMessage(Component.translatable("gtoceum_core.space.station",
                        net.size, net.capacity(), net.environment, net.dock, net.ready()));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
