// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;

public record GridOverview(String origin, List<Tower> towers, String input, String output) implements CustomPacketPayload {
    public record Tower(GlobalPos location, int tier, long throughput, String stored, String capacity) {
        public String world() { return location.dimension().identifier().toString(); }
        public String position() { return location.pos().toShortString(); }

        static final Codec<Tower> CODEC = RecordCodecBuilder.create(i -> i.group(
                GlobalPos.CODEC.fieldOf("location").forGetter(Tower::location),
                Codec.INT.fieldOf("tier").forGetter(Tower::tier),
                Codec.LONG.fieldOf("throughput").forGetter(Tower::throughput),
                Codec.STRING.fieldOf("stored").forGetter(Tower::stored),
                Codec.STRING.fieldOf("capacity").forGetter(Tower::capacity)).apply(i, Tower::new));
    }

    private static final Type<GridOverview> TYPE = new Type<>(GtoceumCore.id("grid_overview"));
    private static final Codec<GridOverview> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("origin").forGetter(GridOverview::origin),
            Tower.CODEC.listOf().fieldOf("towers").forGetter(GridOverview::towers),
            Codec.STRING.fieldOf("input").forGetter(GridOverview::input),
            Codec.STRING.fieldOf("output").forGetter(GridOverview::output)).apply(i, GridOverview::new));

    @Override public Type<GridOverview> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, ByteBufCodecs.fromCodec(CODEC),
                (view, context) -> context.enqueueWork(() -> dev.gtoceum.core.client.GridScreen.open(view)));
    }
}
