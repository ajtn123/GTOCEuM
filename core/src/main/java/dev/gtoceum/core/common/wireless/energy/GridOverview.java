// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;

public record GridOverview(String origin, List<Tower> towers, List<Link> links) implements CustomPacketPayload {
    public record Tower(String world, String position, int tier, long throughput, String stored, String capacity) {
        static final Codec<Tower> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("world").forGetter(Tower::world),
                Codec.STRING.fieldOf("position").forGetter(Tower::position),
                Codec.INT.fieldOf("tier").forGetter(Tower::tier),
                Codec.LONG.fieldOf("throughput").forGetter(Tower::throughput),
                Codec.STRING.fieldOf("stored").forGetter(Tower::stored),
                Codec.STRING.fieldOf("capacity").forGetter(Tower::capacity)).apply(i, Tower::new));
    }

    public record Link(String from, String to, int tier) {
        static final Codec<Link> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("from").forGetter(Link::from),
                Codec.STRING.fieldOf("to").forGetter(Link::to),
                Codec.INT.fieldOf("tier").forGetter(Link::tier)).apply(i, Link::new));
    }

    private static final Type<GridOverview> TYPE = new Type<>(GtoceumCore.id("grid_overview"));
    private static final Codec<GridOverview> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("origin").forGetter(GridOverview::origin),
            Tower.CODEC.listOf().fieldOf("towers").forGetter(GridOverview::towers),
            Link.CODEC.listOf().fieldOf("links").forGetter(GridOverview::links)).apply(i, GridOverview::new));

    @Override public Type<GridOverview> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, ByteBufCodecs.fromCodec(CODEC),
                (view, context) -> context.enqueueWork(() -> dev.gtoceum.core.client.GridScreen.open(view)));
    }
}
