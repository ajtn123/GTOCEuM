// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/mixin/mousetweaks/MainMixin.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: the handler filters sources before searching. Also check placement on occupied targets.
package dev.gtoceum.core.mixin;

import brachy.modularui.widgets.slot.ModularSlot;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "yalter.mousetweaks.Main", remap = false)
abstract class MouseWheelMixin {
    private static final String MATCH = "Lyalter/mousetweaks/Main;areStacksCompatible(" +
            "Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z";

    @ModifyExpressionValue(method = "findPullSlot", at = @At(value = "INVOKE", target = MATCH))
    private static boolean gtoceum$pull(boolean matches, @Local(argsOnly = true) Slot destination,
                                        @Local(ordinal = 1) Slot source) {
        return matches && (!(destination instanceof ModularSlot) || destination.mayPlace(source.getItem()));
    }

    @ModifyExpressionValue(method = "findPushSlots", at = @At(value = "INVOKE", target = MATCH))
    private static boolean gtoceum$push(boolean matches, @Local(argsOnly = true) Slot source,
                                        @Local(ordinal = 1) Slot destination) {
        return matches && (!(destination instanceof ModularSlot) || destination.mayPlace(source.getItem()));
    }
}
