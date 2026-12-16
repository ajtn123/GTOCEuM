// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import dev.gtoceum.core.client.menu.OdysseyMenus;
import dev.gtoceum.core.client.menu.OrbitBackdrop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelLoadingScreen.class)
abstract class LevelLoadingScreenMixin {
    @Shadow private LevelLoadingScreen.Reason reason;

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void gtoceum$drawOrbit(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (reason == LevelLoadingScreen.Reason.OTHER && OdysseyMenus.enabled() && !Minecraft.getInstance().isDemo()) {
            OrbitBackdrop.draw(graphics);
            ci.cancel();
        }
    }
}
