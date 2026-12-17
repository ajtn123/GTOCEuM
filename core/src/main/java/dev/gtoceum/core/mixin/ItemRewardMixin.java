// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/mixin/ftbq/ItemRewardMixin.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Keep the native claim, item event, split counts and automation. Defer only the final player delivery.
package dev.gtoceum.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ftb.mods.ftbquests.quest.reward.ItemReward;
import dev.gtoceum.core.integration.ftb.PendingRewards;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.Consumer;

@Mixin(ItemReward.class)
abstract class ItemRewardMixin {
    @Shadow public abstract ItemStack getItem();

    @ModifyExpressionValue(method = "claim", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Inventory;contains(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean gtoceum$onlyOne(boolean inInventory, @Local(argsOnly = true) ServerPlayer player) {
        return inInventory || PendingRewards.contains(player, getItem());
    }

    @ModifyArg(method = "claim", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftbquests/quest/reward/ItemReward;processItems(ILjava/util/function/Consumer;)V"), index = 1)
    private Consumer<ItemStack> gtoceum$deliver(Consumer<ItemStack> normal, @Local(argsOnly = true) ServerPlayer player) {
        return PendingRewards.receiver(player, normal);
    }
}
