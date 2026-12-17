// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Patchouli snapshots the key map during plugin discovery. JEI exposes the live bindings after startup. */
@Pseudo
@Mixin(targets = "vazkii.patchouli.client.jei.PatchouliJeiPlugin", remap = false)
abstract class PatchouliKeysMixin {
    @Shadow private static IJeiRuntime jeiRuntime;

    @Inject(method = "handleRecipeKeybind", at = @At("HEAD"), cancellable = true)
    private static void gtoceum$liveKeys(KeyEvent event, ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (jeiRuntime == null || stack.isEmpty()) return;
        var mappings = jeiRuntime.getKeyMappings();
        var key = InputConstants.getKey(event);
        RecipeIngredientRole role;
        if (mappings.getShowRecipe().isActiveAndMatches(key)) role = RecipeIngredientRole.OUTPUT;
        else if (mappings.getShowUses().isActiveAndMatches(key)) role = RecipeIngredientRole.INPUT;
        else return;
        var focus = jeiRuntime.getJeiHelpers().getFocusFactory().createFocus(role, VanillaTypes.ITEM_STACK, stack);
        jeiRuntime.getRecipesGui().show(focus);
        result.setReturnValue(true);
    }
}
