// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;
import java.util.UUID;

/** Only the requesting team's visible progress travels to the client. Queue edits use the existing commands. */
public record ResearchOverview(List<Entry> nodes, ResearchPoints points, List<Slot> slots,
                               java.util.Optional<ResearchNode> focus) implements CustomPacketPayload {
    public record Slot(String location, java.util.Optional<ResearchNode> target) {
        static final Codec<Slot> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("location").forGetter(Slot::location),
                ResearchNode.CODEC.optionalFieldOf("target").forGetter(Slot::target)).apply(i, Slot::new));
    }

    public record Entry(ResearchNode node, long work, long required, boolean scanned, boolean unlocked) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResearchNode.CODEC.fieldOf("node").forGetter(Entry::node),
                Codec.LONG.fieldOf("work").forGetter(Entry::work),
                Codec.LONG.fieldOf("required").forGetter(Entry::required),
                Codec.BOOL.fieldOf("scanned").forGetter(Entry::scanned),
                Codec.BOOL.fieldOf("unlocked").forGetter(Entry::unlocked)).apply(i, Entry::new));
    }

    private static final Type<ResearchOverview> TYPE = new Type<>(GtoceumCore.id("research_overview"));
    public static final Codec<ResearchOverview> CODEC = RecordCodecBuilder.create(i -> i.group(
            Entry.CODEC.listOf().fieldOf("nodes").forGetter(ResearchOverview::nodes),
            ResearchPoints.CODEC.fieldOf("points").forGetter(ResearchOverview::points),
            Slot.CODEC.listOf().fieldOf("slots").forGetter(ResearchOverview::slots),
            ResearchNode.CODEC.optionalFieldOf("focus").forGetter(ResearchOverview::focus)).apply(i, ResearchOverview::new));

    @Override public Type<ResearchOverview> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, ByteBufCodecs.fromCodec(CODEC),
                (view, context) -> context.enqueueWork(() -> dev.gtoceum.core.client.ResearchScreen.open(view)));
    }

    public static ResearchOverview snapshot(TeamResearch history, ResearchQueue queue, UUID team) {
        var entries = ResearchNode.values().stream().map(n -> new Entry(n, history.work(team, n),
                n.requiredWork(history, team), history.scanned(team, n.discoveryKey()), n.unlocked(history, team))).toList();
        var slots = queue.slots(team).stream().map(s -> new Slot(s.position().dimension().identifier() + " " +
                s.position().pos().toShortString(), s.target())).toList();
        return new ResearchOverview(entries, history.points(team), slots, java.util.Optional.empty());
    }

    public ResearchOverview focused(ResearchNode node) {
        return new ResearchOverview(nodes, points, slots, java.util.Optional.of(node));
    }

    public static int send(ServerPlayer player) {
        return send(player, null);
    }

    public static int send(ServerPlayer player, ResearchNode focus) {
        var team = TeamResearch.team(player.getUUID());
        if (team == null) return 0;
        var view = snapshot(TeamResearch.get(player.level()), ResearchQueue.get(player.level()), team);
        PacketDistributor.sendToPlayer(player, focus == null ? view : view.focused(focus));
        return 1;
    }
}
