// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import dev.gtoceum.core.ae.AEMaterials;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;

import java.util.function.Function;

/** Skip the Glodium helper that would register both a silicon block and its item. */
@Pseudo
@Mixin(targets = "com.glodblock.github.extendedae.common.EAESingletons", remap = false)
abstract class ExtendedSiliconMixin {
    @Redirect(method = "init", slice = @Slice(
            from = @At(value = "CONSTANT", args = "stringValue=silicon_block"),
            to = @At(value = "FIELD", target = "Lcom/glodblock/github/extendedae/common/EAESingletons;SILICON_BLOCK:Lnet/neoforged/neoforge/registries/DeferredBlock;")),
            at = @At(value = "INVOKE", target = "Lcom/glodblock/github/extendedae/common/EAERegistryHandler;block(Ljava/lang/String;Ljava/util/function/Function;Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;)Lnet/neoforged/neoforge/registries/DeferredBlock;"),
            require = 1, expect = 1, allow = 1)
    private static DeferredBlock<Block> gtoceum$silicon(@Coerce Object registry, String name,
            Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
        return AEMaterials.siliconBlock(name);
    }
}
