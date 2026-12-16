// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/mixin/mousetweaks/GuiContainerHandlerMixin.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: use ModularUI's native hover lookup and skip ghost, hidden, locked and view-cell slots.
package dev.gtoceum.core.mixin;

import brachy.modularui.widgets.slot.ModularSlot;
import dev.gtoceum.core.TransferSlots;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "yalter.mousetweaks.handlers.GuiContainerHandler", remap = false)
abstract class MouseSlotsMixin {
    @Inject(method = "isIgnored", at = @At("HEAD"), cancellable = true)
    private void gtoceum$ignore(Slot slot, CallbackInfoReturnable<Boolean> cir) {
        if (TransferSlots.excluded(slot) || slot instanceof ModularSlot && !slot.mayPickup(Minecraft.getInstance().player)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "isCraftingOutput", at = @At("HEAD"), cancellable = true)
    private void gtoceum$takeOnly(Slot slot, CallbackInfoReturnable<Boolean> cir) {
        // A partial wheel transfer would try to return the remainder to an output-only slot.
        if (slot instanceof ModularSlot && slot.hasItem() && !slot.mayPlace(slot.getItem())
                && slot.mayPickup(Minecraft.getInstance().player)) {
            cir.setReturnValue(true);
        }
    }
}
