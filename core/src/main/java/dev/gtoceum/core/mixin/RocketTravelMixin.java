// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import dev.gtoceum.core.api.space.SpaceTravel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.exodusstudio.stellaris.common.entities.vehicles.RocketEntity;
import org.exodusstudio.stellaris.common.utils.TeleportUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Final authority for 2.0.11 and for autopilot destinations that changed after launch. */
@Mixin(value = TeleportUtil.class, remap = false)
abstract class RocketTravelMixin {
    @Inject(method = "teleportRocketToPlanet", at = @At("HEAD"), cancellable = true)
    private static void gtoceum$checkFlight(Entity passenger, ServerLevel level, RocketEntity rocket,
                                             BlockPos pos, boolean autopilot, CallbackInfo ci) {
        var player = passenger instanceof Player p ? p : null;
        var failure = SpaceTravel.failure(player, rocket.getRocketModules(), level.dimension());
        if (failure == null) return;
        ci.cancel();
        if (autopilot) rocket.getEntityData().set(RocketEntity.HAS_AUTOPILOT_DESTINATION, false);
        if (player != null) {
            player.sendSystemMessage(failure);
            if (autopilot) rocket.openPlanetSelectionScreen(player);
        }
    }
}
