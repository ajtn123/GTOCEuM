// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** BetterF3 18.0.2 reads the moon phase to calculate local difficulty. It is a positional attribute in 26.1.2. */
@Pseudo
@Mixin(targets = "me.cominixo.betterf3.modules.LocationModule", remap = false)
abstract class BetterF3LocationMixin {
    @WrapOperation(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/attribute/EnvironmentAttributeSystem;getDimensionValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;)Ljava/lang/Object;"))
    private Object gtoceum$localPhase(EnvironmentAttributeSystem system, EnvironmentAttribute<?> attribute,
                                     Operation<Object> original, @Local(argsOnly = true) Minecraft client) {
        var camera = client.getCameraEntity();
        if (attribute == EnvironmentAttributes.MOON_PHASE && camera != null)
            return system.getValue(attribute, camera.position(), null);
        return original.call(system, attribute);
    }
}
