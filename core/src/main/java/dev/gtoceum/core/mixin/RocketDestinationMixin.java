// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.gtoceum.core.api.space.SpaceTravel;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import org.exodusstudio.stellaris.common.data.Planet;
import org.exodusstudio.stellaris.common.entities.vehicles.RocketEntity;
import org.exodusstudio.stellaris.common.network.packets.TeleportToPlanetPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Reject the server-resolved target before the stable packet can place a station or close the menu. */
@Mixin(value = TeleportToPlanetPacket.class, remap = false)
abstract class RocketDestinationMixin {
    @ModifyExpressionValue(method = "lambda$handle$0", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lorg/exodusstudio/stellaris/common/data/PlanetsData;getPlanet(Lnet/minecraft/resources/ResourceKey;)Lorg/exodusstudio/stellaris/common/data/Planet;"))
    private static Planet gtoceum$destination(Planet planet, @Local ServerPlayer player, @Local RocketEntity rocket) {
        if (planet == null) return null;
        var failure = SpaceTravel.failure(player, rocket.getRocketModules(),
                ResourceKey.create(Registries.DIMENSION, planet.dimension()));
        if (failure == null) return planet;
        player.sendSystemMessage(failure);
        return null;
    }
}
