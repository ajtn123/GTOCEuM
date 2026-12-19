// SPDX-License-Identifier: MIT
// The interval and condition follow GTOCore's BotaniaFlowerTicking and Botania GTO Edition.
package dev.gtoceum.core.mixin;

import dev.gtoceum.core.integration.magic.FlowerTicking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import velrondevs.botania.api.block_entity.SpecialFlowerBlockEntity;

/** Flowers built into a formed multiblock work once a second. */
@Mixin(SpecialFlowerBlockEntity.class)
abstract class FlowerTickMixin {
    @Unique private boolean gtoceum$builtIn;

    @Inject(method = "commonTick", at = @At("HEAD"), cancellable = true)
    private static void gtoceum$slowBuiltInFlowers(Level level, BlockPos pos, BlockState state,
                                                   SpecialFlowerBlockEntity flower, CallbackInfo ci) {
        if (!(level instanceof ServerLevel server)) return;
        var self = (FlowerTickMixin) (Object) flower;
        if (FlowerTicking.isDue(server, pos)) self.gtoceum$builtIn = FlowerTicking.isBuiltIn(server, pos);
        else if (self.gtoceum$builtIn) ci.cancel();
    }
}
