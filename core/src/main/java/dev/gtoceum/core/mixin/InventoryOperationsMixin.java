// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/mixin/inventoryessentials/ClientOnlyInventoryControlsMixin.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: protect ModularUI and AE2 slots in the current Inventory Essentials transfer paths.
package dev.gtoceum.core.mixin;

import dev.gtoceum.core.TransferSlots;
import net.blay09.mods.inventoryessentials.InventoryOperations.SlotPolicy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "net.blay09.mods.inventoryessentials.InventoryOperations", remap = false)
abstract class InventoryOperationsMixin {
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
    private static SlotPolicy gtoceum$filterTransfers(SlotPolicy original) {
        return slot -> !TransferSlots.excluded(slot) && original.isValidSlot(slot);
    }
}
