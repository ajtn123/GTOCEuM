// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import dev.gtoceum.core.api.space.SpaceTravel;
import net.minecraft.world.level.material.Fluid;
import org.exodusstudio.stellaris.common.entities.vehicles.RocketEntity;
import org.exodusstudio.stellaris.common.modules.Modules;
import org.exodusstudio.stellaris.common.modules.rocket.RocketModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RocketEntity.class, remap = false)
abstract class RocketFuelMixin {
    // Checks the tank and debits it with the same amount.
    @ModifyConstant(method = "startRocket", constant = @Constant(intValue = 1000))
    private int gtoceum$launchCost(int original) {
        return SpaceTravel.launchCost(SpaceTravel.driveTier(((RocketEntity) (Object) this).getRocketModules()));
    }

    @Inject(method = "getTankCapacity", at = @At("RETURN"), cancellable = true)
    private void gtoceum$tierCapacity(CallbackInfoReturnable<Integer> cir) {
        int tier = SpaceTravel.driveTier(((RocketEntity) (Object) this).getRocketModules());
        if (tier > 0) cir.setReturnValue(cir.getReturnValue() + tier * 1000);
    }

    @Inject(method = "getExpectedFuelFluid(Lorg/exodusstudio/stellaris/common/modules/Modules;)Lnet/minecraft/world/level/material/Fluid;", at = @At("RETURN"), cancellable = true)
    private static void gtoceum$highestDriveFuel(Modules<RocketModule> modules, CallbackInfoReturnable<Fluid> cir) {
        int tier = SpaceTravel.driveTier(modules);
        if (tier > 0) cir.setReturnValue(SpaceTravel.fuelFluid(tier));
    }
}
