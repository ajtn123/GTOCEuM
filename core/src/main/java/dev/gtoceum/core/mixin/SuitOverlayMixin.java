// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModList;
import org.exodusstudio.stellaris.client.overlays.SpaceSuitOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** The suit replaces the altitude gauge on foot. Reserve the same corner for its module stack. */
@Mixin(value = SpaceSuitOverlay.class, remap = false)
abstract class SuitOverlayMixin {
    @Unique private static final Identifier GTOCEUM_MAP = Identifier.parse("xaerominimap:minimap");

    @WrapMethod(method = "render")
    private static void gtoceum$suitHud(GuiGraphicsExtractor graphics, DeltaTracker delta, Operation<Void> render) {
        if (ModList.get().isLoaded("xaerominimap") && xaero.common.HudMod.INSTANCE != null) {
            var hud = xaero.common.HudMod.INSTANCE.getHud();
            var map = hud == null ? null : hud.getModuleManager().get(GTOCEUM_MAP);
            if (map != null && !map.getUsedTransform().fromRight && !map.getUsedTransform().fromBottom) {
                graphics.pose().pushMatrix();
                try {
                    graphics.pose().translate(Math.max(0, graphics.guiWidth() - 100), 0);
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
