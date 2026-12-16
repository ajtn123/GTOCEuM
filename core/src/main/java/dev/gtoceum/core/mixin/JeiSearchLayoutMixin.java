// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Keep JEI's size checks and alignment, but allocate the full row to the search field. */
@Mixin(targets = "mezz.jei.gui.overlay.IngredientListOverlayLayout$Layout", remap = false)
abstract class JeiSearchLayoutMixin {
    @ModifyArg(method = "getSearchAndConfigAreas", at = @At(value = "INVOKE",
            target = "Lmezz/jei/common/util/ImmutableRect2i;cropRight(I)Lmezz/jei/common/util/ImmutableRect2i;"))
    private int gtoceum$fullSearchWidth(int reservedWidth) {
        return 0;
    }

    @ModifyArg(method = "getSearchAndConfigAreas", at = @At(value = "INVOKE",
            target = "Lmezz/jei/common/util/ImmutableRect2i;keepRight(I)Lmezz/jei/common/util/ImmutableRect2i;"))
    private int gtoceum$emptyConfigButton(int buttonWidth) {
        return 0;
    }
}
