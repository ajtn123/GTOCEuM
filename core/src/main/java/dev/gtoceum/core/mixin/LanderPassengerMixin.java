// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.exodusstudio.stellaris.common.entities.vehicles.LanderEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayer.class)
abstract class LanderPassengerMixin {
    // After a dimension change the pilot can mount before tracking the new lander.
    // ServerEntity sends the current passengers in the spawn bundle, after the entity itself.
    @WrapWithCondition(method = "startRiding", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private boolean gtoceum$trackedLander(ServerGamePacketListenerImpl connection, Packet<?> packet,
                                          @Local(argsOnly = true) Entity vehicle) {
        if (!(packet instanceof ClientboundSetPassengersPacket) || !(vehicle instanceof LanderEntity)) return true;
        var pilot = (ServerPlayer) (Object) this;
        return pilot.level().getChunkSource().chunkMap.getPlayersWatching(vehicle).contains(pilot);
    }
}
