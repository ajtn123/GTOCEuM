// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import appeng.menu.implementations.InterfaceMenu;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.gtoceum.core.ae.TieredInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Keep the stock screen's nine pairs of slots. Each slot holds its absolute index for amount edits. */
@Mixin(value = InterfaceMenu.class, remap = false)
abstract class InterfacePageMixin {
    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE", target = "Lappeng/util/ConfigMenuInventory;size()I"))
    private int gtoceum$pageSize(int size) {
        return ((InterfaceMenu) (Object) this).getHost() instanceof TieredInterface.Entity ? 9 : size;
    }

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE",
            target = "Lappeng/menu/slot/FakeSlot;<init>(Lappeng/api/inventories/InternalInventory;I)V"), index = 1)
    private int gtoceum$configIndex(int slot) { return gtoceum$offset(slot); }

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE",
            target = "Lappeng/menu/slot/AppEngSlot;<init>(Lappeng/api/inventories/InternalInventory;I)V"), index = 1)
    private int gtoceum$offset(int slot) {
        return ((InterfaceMenu) (Object) this).getHost() instanceof TieredInterface.Entity tile
                ? tile.getBlockState().getValue(TieredInterface.PAGE) * 9 + slot : slot;
    }
}
