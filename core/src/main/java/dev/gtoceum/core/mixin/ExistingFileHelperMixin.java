// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.gregtechceu.gtceu.data.model.generator.ExistingFileHelper;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;

import dev.gtoceum.core.GtoceumCore;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * GTOCore's textures are not shipped while the question to GregTech Odyssey about their license is open, so the
 * machines' models name core textures that are not there yet. GregTech's model builders check that textures exist
 * during data runs; this lets them name core's textures, which show as missing until they are added. The mana
 * distributors also name Botania's, which the pack has but a core's data run does not. Only data runs check textures.
 */
@Mixin(value = ExistingFileHelper.class, remap = false)
public abstract class ExistingFileHelperMixin {

    @Inject(method = "exists(Lnet/minecraft/resources/Identifier;Lnet/minecraft/server/packs/PackType;)Z",
            at = @At("HEAD"), cancellable = true)
    private void gtoceum$coreTexturesExist(Identifier loc, PackType packType, CallbackInfoReturnable<Boolean> cir) {
        if ((GtoceumCore.ID.equals(loc.getNamespace()) || loc.getNamespace().equals("botania")) && loc.getPath().startsWith("textures/")) {
            cir.setReturnValue(true);
        }
    }
}
