// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import dev.gtoceum.core.client.menu.OdysseyMenus;
import dev.gtoceum.core.client.menu.OrbitBackdrop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Panorama;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Panorama.class)
abstract class PanoramaMixin {
    @Unique private double gtoceum$orbitMillis;

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void gtoceum$drawOrbit(GuiGraphicsExtractor graphics, int width, int height, boolean shouldSpin, CallbackInfo ci) {
        var mc = Minecraft.getInstance();
        if (!OdysseyMenus.enabled() || mc.isDemo()) return;

        if (shouldSpin) {
            double speed = mc.gameRenderer.getGameRenderState().optionsRenderState.panoramaSpeed;
            double elapsedMillis = mc.getDeltaTracker().getRealtimeDeltaTicks() * 50.0;
            gtoceum$orbitMillis = (gtoceum$orbitMillis + elapsedMillis * speed) % 720_000;
        }
        OrbitBackdrop.draw(graphics, width, height, (int) gtoceum$orbitMillis);
        ci.cancel();
    }
}
