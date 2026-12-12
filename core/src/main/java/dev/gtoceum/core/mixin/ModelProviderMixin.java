// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import com.tterrag.registrate.providers.generators.RegistrateModelProvider;
import dev.gtoceum.core.GtoceumCore;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.stream.Stream;

/**
 * Core's data run only makes the machines' blockstates and models, with GregTech's provider; the port scripts write
 * every other block's and item's. Registrate's model provider for core therefore must not require a definition for
 * every core block and item, as GregTech Modern 8 does for its own (its ModelProviderMixin). Only data runs create
 * model providers.
 */
@Mixin(ModelProvider.class)
public abstract class ModelProviderMixin {

    @Shadow
    @Final
    public String modId;

    @Inject(method = "getKnownBlocks", at = @At("HEAD"), cancellable = true)
    private void gtoceum$noKnownBlocks(CallbackInfoReturnable<Stream<? extends Holder<Block>>> cir) {
        if (gtoceum$isCoreRegistrateProvider()) cir.setReturnValue(Stream.empty());
    }

    @Inject(method = "getKnownItems", at = @At("HEAD"), cancellable = true)
    private void gtoceum$noKnownItems(CallbackInfoReturnable<Stream<? extends Holder<Item>>> cir) {
        if (gtoceum$isCoreRegistrateProvider()) cir.setReturnValue(Stream.empty());
    }

    @Unique
    private boolean gtoceum$isCoreRegistrateProvider() {
        return (Object) this instanceof RegistrateModelProvider && GtoceumCore.ID.equals(modId);
    }
}
