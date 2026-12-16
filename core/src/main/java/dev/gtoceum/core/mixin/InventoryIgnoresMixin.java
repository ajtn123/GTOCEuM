// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/mixin/inventoryessentials/ClientOnlyInventoryControlsMixin.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: protect ModularUI and AE2 slots in the current Inventory Essentials transfer paths.
package dev.gtoceum.core.mixin;

import dev.gtoceum.core.TransferSlots;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.blay09.mods.inventoryessentials.InventoryEssentialsIgnores", remap = false)
abstract class InventoryIgnoresMixin {
    @Inject(method = "shouldIgnoreSlot", at = @At("HEAD"), cancellable = true)
    private static void gtoceum$skipSpecialSlots(AbstractContainerScreen<?> screen, Slot slot,
                                                 CallbackInfoReturnable<Boolean> cir) {
        if (TransferSlots.excluded(slot)) cir.setReturnValue(true);
    }
}
