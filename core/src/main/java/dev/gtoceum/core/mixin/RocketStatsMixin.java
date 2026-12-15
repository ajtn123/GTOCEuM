// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import dev.gtoceum.core.api.space.SpaceTravel;
import org.exodusstudio.stellaris.common.modules.Modules;
import org.exodusstudio.stellaris.common.modules.rocket.RocketModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Stellaris 2.1 queries the same stats record from the fuel loader, flight checks and client. */
@Pseudo
@Mixin(targets = "org.exodusstudio.stellaris.common.modules.rocket.RocketStats", remap = false)
abstract class RocketStatsMixin {
    @Inject(method = "of", at = @At("RETURN"), cancellable = true)
    private static void gtoceum$drive(Modules<RocketModule> modules, CallbackInfoReturnable<Object> cir) {
        int tier = SpaceTravel.driveTier(modules);
        if (tier != 0) cir.setReturnValue(SpaceTravel.boostStats(cir.getReturnValue(), tier));
    }
}
