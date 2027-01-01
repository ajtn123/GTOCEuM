// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.gregtechceu.gtceu.common.recipe.condition.DimensionCondition;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ftb.mods.ftbquests.quest.task.DimensionTask;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** FTB Quests shows the ID of the world that a quest sends players to. Show its name. */
@Mixin(DimensionTask.class)
abstract class DimensionTaskMixin {
    @Shadow private ResourceKey<Level> dimension;

    @ModifyExpressionValue(method = "getAltTitle()Lnet/minecraft/network/chat/MutableComponent;", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
    private MutableComponent gtoceum$worldName(MutableComponent id) {
        return DimensionCondition.getDimensionName(dimension.identifier()).copy();
    }
}
