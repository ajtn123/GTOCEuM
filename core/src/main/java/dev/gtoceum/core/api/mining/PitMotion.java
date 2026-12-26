// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

import com.gregtechceu.gtceu.api.GTValues;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;

/** Only visible work and the operator's outline travel over the network. No entities or block updates. */
public record PitMotion(UUID id, BlockPos centre, BlockPos face, int radius, Kind kind) implements CustomPacketPayload {
    public enum Kind { SHOVEL, DRAGLINE, WHEEL, CHUTE, PIT_OUTLINE, SHAFT_OUTLINE }

    static final Type<PitMotion> TYPE = new Type<>(GtoceumCore.id("pit_motion"));
    static final StreamCodec<RegistryFriendlyByteBuf, PitMotion> CODEC = StreamCodec.ofMember(
            PitMotion::write, PitMotion::new);

    private PitMotion(RegistryFriendlyByteBuf buf) {
        this(buf.readUUID(), buf.readBlockPos(), buf.readBlockPos(), buf.readVarInt(), buf.readEnum(Kind.class));
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeUUID(id);
        buf.writeBlockPos(centre);
        buf.writeBlockPos(face);
        buf.writeVarInt(radius);
        buf.writeEnum(kind);
    }

    @Override public Type<PitMotion> type() { return TYPE; }

    static void show(ServerLevel level, MineBook.Site site, int tier, BlockPos pos, boolean filling) {
        if (level.getGameTime() < site.nextMotion || level.players().isEmpty()) return;
        site.nextMotion = level.getGameTime() + 5;
        var plan = site.work.plan;
        var centre = new BlockPos(plan.x(), plan.y(), plan.z());
        var kind = filling ? Kind.CHUTE : tier >= GTValues.EV ? Kind.WHEEL :
                tier == GTValues.HV ? Kind.DRAGLINE : Kind.SHOVEL;
        var motion = new PitMotion(site.id, centre, pos.immutable(), plan.radius(), kind);
        double reach = plan.radius() + 80;
        for (var player : level.players()) {
            if (Math.abs(player.getX() - plan.x()) <= reach && Math.abs(player.getZ() - plan.z()) <= reach &&
                    player.getY() >= pos.getY() - 80 && player.getY() <= plan.y() + 80) {
                PacketDistributor.sendToPlayer(player, motion);
            }
        }
    }

    static void outline(ServerPlayer player, MineBook.Site site) {
        if (player.level().dimension() != site.dimension) return;
        var plan = site.work.plan;
        var centre = new BlockPos(plan.x(), plan.y(), plan.z());
        var bottom = centre.atY(plan.yAt(plan.end() - 1));
        PacketDistributor.sendToPlayer(player, new PitMotion(site.id, centre, bottom, plan.radius(),
                site.work.pit() ? Kind.PIT_OUTLINE : Kind.SHAFT_OUTLINE));
    }
}
