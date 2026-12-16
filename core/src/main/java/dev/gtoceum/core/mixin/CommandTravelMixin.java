// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.ftb.mods.ftbessentials.api.TeleportResult;
import dev.ftb.mods.ftbessentials.config.FTBEStartupConfig;
import dev.ftb.mods.ftbessentials.util.FTBEPlayerData;
import dev.ftb.mods.ftbessentials.util.TeleportPos;
import dev.ftb.mods.ftbessentials.util.WarmupCooldownTeleporter;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Function;

/** FTB's public teleport event has a destination but no command identity. */
@Mixin(value = WarmupCooldownTeleporter.class, remap = false)
abstract class CommandTravelMixin {
    @Shadow @Final private FTBEPlayerData playerData;

    // After FTB resolves the current target, before it queues a warmup or runs success callbacks.
    @Inject(method = "teleport", cancellable = true, at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftbessentials/util/TeleportPos;getDimensionId()Lnet/minecraft/resources/ResourceKey;"))
    private void gtoceum$checkRequest(ServerPlayer player, Function<ServerPlayer, TeleportPos> resolve,
                                     CallbackInfoReturnable<TeleportResult> cir, @Local TeleportPos target) {
        gtoceum$checkDimension(player, target, cir);
    }

    // A player can enter a portal or replace a home during a server-configured warmup.
    @Inject(method = "teleportNow", at = @At("HEAD"), cancellable = true)
    private void gtoceum$checkArrival(ServerPlayer player, TeleportPos target,
                                     CallbackInfoReturnable<TeleportResult> cir) {
        gtoceum$checkDimension(player, target, cir);
    }

    @Unique
    private void gtoceum$checkDimension(ServerPlayer player, TeleportPos target,
                                       CallbackInfoReturnable<TeleportResult> cir) {
        if (player.level().dimension().equals(target.getDimensionId())) return;
        if (player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
                && FTBEStartupConfig.ADMINS_EXEMPT_DIMENSION_BLACKLISTS.get()) return;
        if ((Object) this == playerData.homeTeleporter && player.getUUID().equals(playerData.getUuid())
                && playerData.homeManager().destinations().anyMatch(home ->
                home.destination().getDimensionId().equals(target.getDimensionId())
                        && home.destination().getPos().equals(target.getPos()))) return;
        cir.setReturnValue(TeleportResult.failed(Component.translatable("gtoceum_core.transport.local_only")));
    }
}
