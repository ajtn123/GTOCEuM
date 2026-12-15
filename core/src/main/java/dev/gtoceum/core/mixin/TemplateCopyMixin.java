// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.utils.ResearchManager;
import dev.gtoceum.core.api.research.ResearchTemplate;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ResearchManager.DataStickCopyScannerLogic.class, remap = false)
abstract class TemplateCopyMixin {
    @Inject(method = "createDataRecipe", at = @At("HEAD"), cancellable = true)
    private void gtoceum$checkCarrier(ItemStack target, ItemStack source, CallbackInfoReturnable<GTRecipe> result) {
        if (!ResearchTemplate.canCopy(target, source)) result.setReturnValue(null);
    }
}
