// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import dev.gtoceum.core.api.space.SpaceTravel;
import dev.gtoceum.core.api.space.SpaceBody;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import org.exodusstudio.stellaris.common.data.Planet;
import org.exodusstudio.stellaris.common.modules.Modules;
import org.exodusstudio.stellaris.common.modules.rocket.RocketModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** 2.1 checks these failures in the selection UI, server packet and autopilot launch. */
@Pseudo
@Mixin(targets = "org.exodusstudio.stellaris.common.travel.PlanetAccess", remap = false)
abstract class PlanetAccessMixin {
    // Far Orbits currently omits the 2.1 travel graph, so unrelated planets can have zero distance.
    @Inject(method = "getFuelCost", at = @At("RETURN"), cancellable = true)
    private static void gtoceum$unmappedCost(Modules<RocketModule> modules, Planet from, Planet to,
                                              CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValue() != 0 || from == null || from.dimension().equals(to.dimension())) return;
        var origin = SpaceBody.of(ResourceKey.create(Registries.DIMENSION, from.dimension()));
        var target = SpaceBody.of(ResourceKey.create(Registries.DIMENSION, to.dimension()));
        if (origin != null && target != null) {
            cir.setReturnValue(SpaceTravel.launchCost(Math.max(origin.tier(), target.tier())));
        }
    }

    @Inject(method = "checkRequirements", at = @At("RETURN"))
    private static void gtoceum$requirements(Player player, Modules<RocketModule> modules, Planet planet,
                                              CallbackInfoReturnable<List<Component>> cir) {
        var failure = SpaceTravel.failure(player, modules, ResourceKey.create(Registries.DIMENSION, planet.dimension()));
        if (failure != null) cir.getReturnValue().add(failure);
    }
}
