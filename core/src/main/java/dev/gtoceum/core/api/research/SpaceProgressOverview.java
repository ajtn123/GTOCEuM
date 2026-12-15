// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.research;

import dev.gtoceum.core.GtoceumCore;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;
import java.util.UUID;

/** Team-scoped completion status for the space progression hints on the star map. */
public record SpaceProgressOverview(List<Boolean> complete) implements CustomPacketPayload {
    private static final Type<SpaceProgressOverview> TYPE = new Type<>(GtoceumCore.id("space_progress_overview"));
    public static final List<String> NODES = List.of("super_rocket_tech", "space_elevator", "space_probe_surface_reception");
    public static final com.mojang.serialization.Codec<SpaceProgressOverview> CODEC =
            com.mojang.serialization.Codec.BOOL.listOf(NODES.size(), NODES.size())
                    .xmap(SpaceProgressOverview::new, SpaceProgressOverview::complete);

    @Override public Type<SpaceProgressOverview> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, ByteBufCodecs.fromCodec(CODEC), (view, context) -> context.enqueueWork(() ->
                dev.gtoceum.core.client.StarMapScreen.setResearchStatus(view.complete())));
    }

    public static int send(ServerPlayer player) {
        UUID team = TeamResearch.team(player.getUUID());
        if (team == null) return 0;
        var history = TeamResearch.get(player.level());
        var status = NODES.stream()
                .map(id -> ResearchNode.require(id).unlocked(history, team)).toList();
        PacketDistributor.sendToPlayer(player, new SpaceProgressOverview(status));
        return 1;
    }
}
