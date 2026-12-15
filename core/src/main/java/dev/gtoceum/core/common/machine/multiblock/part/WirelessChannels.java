// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

final class WirelessChannels {
    private WirelessChannels() {}

    interface Endpoint {
        int channel();
        void setChannel(int value);
    }

    private static final Set<MultiblockPartMachine> SOURCES = Collections.newSetFromMap(new WeakHashMap<>());

    static void register(MultiblockPartMachine source) {
        if (source.getLevel() instanceof ServerLevel) SOURCES.add(source);
    }

    static void remove(MultiblockPartMachine source) {
        if (source.getLevel() instanceof ServerLevel) SOURCES.remove(source);
    }

    static <T extends MultiblockPartMachine & Endpoint> void cycle(T hatch, Player player) {
        if (player == null || hatch.isRemote()) return;
        UUID team = TeamResearch.team(hatch.getOwnerUUID());
        if (team == null || !team.equals(TeamResearch.team(player.getUUID()))) return;
        hatch.setChannel((hatch.channel() + (player.isShiftKeyDown() ? 15 : 1)) % 16);
        player.sendOverlayMessage(Component.translatable("gtoceum_core.wireless.channel", hatch.channel()));
    }

    static <T extends MultiblockPartMachine & Endpoint> List<T> sources(T target, Class<T> type) {
        if (!(target.getLevel() instanceof ServerLevel level) || !target.isFormed() || target.isRemoved())
            return List.of();
        var team = TeamResearch.team(target.getOwnerUUID());
        if (team == null) return List.of();
        return SOURCES.stream().filter(type::isInstance).map(type::cast)
                .filter(h -> h != target && h.channel() == target.channel() && !h.isRemoved() && h.isFormed() &&
                        h.getLevel() instanceof ServerLevel other && other.getServer() == level.getServer() &&
                        team.equals(TeamResearch.team(h.getOwnerUUID())))
                .sorted(java.util.Comparator.comparing((T h) -> h.getLevel().dimension().identifier().toString())
                        .thenComparing(MultiblockPartMachine::getBlockPos)).toList();
    }
}
