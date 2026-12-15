// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.gregtechceu.gtceu.common.data.GTItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import org.exodusstudio.stellaris.common.utils.Utils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only extend the slot-specific seal check. Stellaris owns the helmet, oxygen storage and drain. */
@Mixin(value = Utils.class, remap = false)
abstract class SpaceSuitMixin {
    @Inject(method = "isSpaceSuitPart(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/equipment/ArmorType;)Z",
            at = @At("RETURN"), cancellable = true)
    private static void gtoceum$sealed(ItemStack stack, ArmorType slot, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() || stack.isEmpty()) return;
        boolean sealed = switch (slot) {
            case CHESTPLATE -> stack.is(GTItems.NANO_CHESTPLATE.asItem()) || stack.is(GTItems.QUANTUM_CHESTPLATE.asItem());
            case LEGGINGS -> stack.is(GTItems.NANO_LEGGINGS.asItem()) || stack.is(GTItems.QUANTUM_LEGGINGS.asItem());
            case BOOTS -> stack.is(GTItems.NANO_BOOTS.asItem()) || stack.is(GTItems.QUANTUM_BOOTS.asItem());
            default -> false;
        };
        if (sealed) cir.setReturnValue(true);
    }
}
