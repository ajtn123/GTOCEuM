// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import dev.gtoceum.core.GtoceumCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.lib.client.level.block.BlockTextureColorUtils;

/** XaeroLib normally opens the PNG directly. Live brick finishes only exist in the stitched atlas. */
@Mixin(BlockTextureColorUtils.class)
abstract class XaeroMasonryMixin {
    @Inject(method = "getUncachedTextureColor", at = @At("HEAD"), cancellable = true)
    private void gtoceum$sampleMasonry(Identifier file, boolean top, CallbackInfoReturnable<Integer> result) {
        if (!file.getNamespace().equals(GtoceumCore.ID) || !file.getPath().startsWith("block/building/")
                || !file.getPath().endsWith(".png")) return;
        var mc = Minecraft.getInstance();
        var path = file.withPrefix("textures/");
        if (!mc.isSameThread() || mc.getResourceManager().getResource(path).isPresent()) return;
        var id = SpriteSource.TEXTURE_ID_CONVERTER.fileToId(path);
        var sprite = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(id).contents();
        if (!id.equals(sprite.name())) return;

        // Xaero caches this colour until the next reload. Sample the first frame
        // and weight transparent materials such as ice by their visible coverage.
        var pixels = sprite.getOriginalImage();
        long a = 0, r = 0, g = 0, b = 0;
        for (int y = 0; y < sprite.height(); y++) {
            for (int x = 0; x < sprite.width(); x++) {
                int color = pixels.getPixel(x, y);
                int alpha = ARGB.alpha(color);
                a += alpha;
                r += alpha * ARGB.red(color);
                g += alpha * ARGB.green(color);
                b += alpha * ARGB.blue(color);
            }
        }
        if (a != 0) result.setReturnValue(ARGB.color((int) (a / (sprite.width() * sprite.height())),
                (int) (r / a), (int) (g / a), (int) (b / a)));
    }
}
