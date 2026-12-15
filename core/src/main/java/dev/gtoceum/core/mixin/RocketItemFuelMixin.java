// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import dev.gtoceum.core.api.space.SpaceTravel;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.exodusstudio.stellaris.common.items.RocketItem;
import org.exodusstudio.stellaris.common.modules.Modules;
import org.exodusstudio.stellaris.common.modules.rocket.RocketModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Stable uses a separate fixed tank on the rocket item, ahead of entity placement. */
@Mixin(value = RocketItem.class, remap = false)
abstract class RocketItemFuelMixin {
    @SuppressWarnings("unchecked")
    @ModifyConstant(method = "getFluidTank", constant = @Constant(longValue = 3000L), require = 0)
    private long gtoceum$capacity(long capacity, ItemStack rocket) {
        var key = (DataComponentType<Modules<RocketModule>>) BuiltInRegistries.DATA_COMPONENT_TYPE
                .getValue(Identifier.parse("stellaris:rocket_modules"));
        var modules = rocket.get(key);
        return modules == null ? capacity : capacity + 1000L * SpaceTravel.driveTier(modules);
    }
}
