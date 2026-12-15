// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModList;
import org.exodusstudio.stellaris.client.overlays.RocketBarOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Move both parts of Stellaris' altitude gauge together, leaving the minimap configuration alone. */
@Mixin(value = RocketBarOverlay.class, remap = false)
abstract class RocketBarOverlayMixin {
    @Unique
    private static final Identifier GTOCEUM_MINIMAP = Identifier.parse("xaerominimap:minimap");

    @WrapMethod(method = "render")
    private static void gtoceum$flightHud(GuiGraphicsExtractor graphics, DeltaTracker delta, Operation<Void> render) {
        if (ModList.get().isLoaded("xaerominimap") && xaero.common.HudMod.INSTANCE != null) {
            var hud = xaero.common.HudMod.INSTANCE.getHud();
            var map = hud == null ? null : hud.getModuleManager().get(GTOCEUM_MINIMAP);
            if (map != null && !map.getUsedTransform().fromRight) {
                graphics.pose().pushMatrix();
                try {
                    graphics.pose().translate(graphics.guiWidth() - 16, 0);
                    render.call(graphics, delta);
                } finally {
                    graphics.pose().popMatrix();
                }
                return;
            }
        }
        render.call(graphics, delta);
    }
}
