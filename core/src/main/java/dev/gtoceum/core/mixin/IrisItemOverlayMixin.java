// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Iris 1.11.4 routes item pipelines to entity shaders, which can sample the vanilla overlay at Sampler1. */
@Mixin(RenderSetup.class)
abstract class IrisItemOverlayMixin {
    @Shadow @Final private RenderPipeline pipeline;

    @ModifyExpressionValue(method = "getTextures", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/renderer/rendertype/RenderSetup;useOverlay:Z"))
    private boolean gtoceum$bindItemOverlay(boolean vanilla) {
        return vanilla || (pipeline == RenderPipelines.ITEM_CUTOUT || pipeline == RenderPipelines.ITEM_TRANSLUCENT)
                && IrisApi.getInstance().isShaderPackInUse();
    }
}
