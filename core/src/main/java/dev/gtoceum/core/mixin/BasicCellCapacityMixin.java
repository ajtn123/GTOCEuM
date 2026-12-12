// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "appeng.items.storage.BasicStorageCell", remap = false)
abstract class BasicCellCapacityMixin {
    @ModifyReturnValue(method = "getBytes", at = @At("RETURN"))
    private int gtoceum$doubleStandardCells(int bytes, ItemStack cell) {
        var id = BuiltInRegistries.ITEM.getKey(cell.getItem());
        var name = id.getPath();
        return id.getNamespace().equals("ae2") && bytes <= 256 * 1024
                && (name.startsWith("item_storage_cell_") || name.startsWith("fluid_storage_cell_"))
                ? bytes * 2 : bytes;
    }
}
