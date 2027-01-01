// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import brachy.modularui.widgets.slot.ModularSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Machine slots keep their order. In creative mode, the same click copies the stack under it, as in vanilla. */
@Pseudo
@Mixin(targets = "net.blay09.mods.inventoryessentials.client.ClientOnlyInventoryControls", remap = false)
abstract class InventorySortMixin {
    @Inject(method = "sort", at = @At("HEAD"), cancellable = true)
    private void gtoceum$skipSorting(AbstractContainerScreen<?> screen, Slot slot, CallbackInfoReturnable<Boolean> cir) {
        boolean machine = slot instanceof ModularSlot && !(slot.container instanceof Inventory);
        var player = Minecraft.getInstance().player;
        if (machine || player != null && player.hasInfiniteMaterials() && slot.hasItem()) cir.setReturnValue(false);
    }
}
