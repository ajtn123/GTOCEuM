// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.exodusstudio.stellaris.client.overlays.FadeOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FadeOverlay.class, remap = false)
abstract class FlightFadeMixin {
    @Unique private static long gtoceum$lastFrame;
    @Unique private static float gtoceum$step;

    // Stellaris schedules the menu after two seconds, but advances the veil by 1% per frame.
    // Compute once per frame so its subtraction and underflow check use the same delta.
    @Inject(method = "render", at = @At("HEAD"))
    private static void gtoceum$frameTime(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        long now = System.nanoTime();
        gtoceum$step = gtoceum$lastFrame == 0 ? 0 : Math.clamp((now - gtoceum$lastFrame) / 1_500_000_000f, 0f, 1f);
        gtoceum$lastFrame = now;
    }

    @ModifyConstant(method = "render", constant = @Constant(floatValue = 0.01f), require = 3)
    private static float gtoceum$fadeStep(float original) {
        return gtoceum$step;
    }
}
