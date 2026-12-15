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
        super(info, part.tier(), false);
        this.part = part;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if ((part.isCore() || part == Part.CONVERTER) && getLevel() instanceof ServerLevel) {
            subscribeServerTick(() -> {
                if (getOffsetTimer() % 20 == 0) supply();
            });
        }
    }

    static boolean owned(MetaMachine machine, UUID team) {
        return team != null && team.equals(TeamResearch.team(machine.getOwnerUUID()));
    }

    public record Network(StationNode core, int size, int extensions, boolean environment, boolean dock, boolean conversion) {
        public int capacity() { return Math.min(32, (core != null && core.part == Part.LARGE_CORE ? 16 : 4) + extensions * 4); }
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
            return new Network(null, 0, 0, false, false, false);
        var queue = new ArrayDeque<StationNode>();
        var seen = new HashSet<BlockPos>();
        queue.add(this);
        seen.add(getBlockPos());
        int extensions = 0;
        boolean environment = false, dock = false, conversion = false;
        StationNode core = null;
        while (!queue.isEmpty()) {
            var node = queue.remove();
            switch (node.part) {
                case CORE, LARGE_CORE -> {
                    if (core != null) return new Network(null, seen.size(), extensions, environment, dock, false);
                    core = node;
                }
                case EXPANSION -> extensions++;
                case ENVIRONMENT -> environment = true;
                case DOCK, GLASS_DOCK, OBSERVATORY -> dock = true;
                case CONVERTER -> conversion |= node.poweredUntil > level.getGameTime();
                default -> {}
            }
            for (var direction : Direction.values()) {
                var pos = node.getBlockPos().relative(direction);
                if (!seen.contains(pos) && level.hasChunkAt(pos) &&
                        MetaMachine.getMachine(level, pos) instanceof StationNode next && owned(next, team)) {
                    if (seen.size() >= 32) return new Network(null, seen.size(), extensions, environment, dock, false);
                    seen.add(pos);
                    queue.add(next);
                }
            }
        }
        return new Network(core, seen.size(), extensions, environment, dock, conversion);
    }

    void supply() {
        var net = network();
        if (part == Part.CONVERTER) {
            long cost = 20L * GTValues.VA[GTValues.UXV];
            if (net.ready() && !net.conversion && energyContainer.getEnergyStored() >= cost &&
                    energyContainer.removeEnergy(cost) == cost) poweredUntil = getLevel().getGameTime() + 20;
            return;
        }
        if (net.core != this || !net.dock || !net.environment || net.size > net.capacity()) return;
        long cost = net.demand();
        if (energyContainer.getEnergyStored() >= cost && energyContainer.removeEnergy(cost) == cost) {
            paid = cost;
            poweredUntil = getLevel().getGameTime() + 20;
        }
    }

    public static boolean workspace(MetaMachine machine) {
        return workspace(machine, false);
    }

    public static boolean workspace(MetaMachine machine, boolean requireConversion) {
        if (!(machine.getLevel() instanceof ServerLevel level) || !SpaceBody.isOrbit(level.dimension())) return false;
        if (!requireConversion && machine instanceof com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine host &&
                host.getParts().stream().anyMatch(part ->
                        part instanceof dev.gtoceum.core.common.machine.multiblock.part.SpaceShieldHatch shield && shield.ready(host)))
            return true;
        var team = TeamResearch.team(machine.getOwnerUUID());
        for (var direction : Direction.values()) {
            var pos = machine.getBlockPos().relative(direction);
            if (level.hasChunkAt(pos) && MetaMachine.getMachine(level, pos) instanceof StationNode node &&
                    node.part.isDock() && owned(node, team)) {
                var net = node.network();
                if (net.ready() && (!requireConversion || net.conversion)) return true;
            }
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
