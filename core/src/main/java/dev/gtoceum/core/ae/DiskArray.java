// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.implementations.items.IStorageComponent;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.common.block.BlockMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** The access hatch owns the disk. A controller borrows capacity from its adjacent GT input buses. */
final class DiskArray {
    private static BlockPos uniqueNeighbor(Level level, BlockPos center, Block block) {
        BlockPos result = null;
        for (var side : Direction.values()) {
            var pos = center.relative(side);
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(block)) continue;
            if (result != null) return null;
            result = pos;
        }
        return result;
    }

    static long capacity(Level level, BlockPos hatch) {
        var controller = uniqueNeighbor(level, hatch, CoreAE.ARRAY.get());
        if (controller == null || !hatch.equals(uniqueNeighbor(level, controller, CoreAE.ACCESS.get()))) return 0;
        int multiplier = 0;
        long total = 0;
        for (var side : Direction.values()) {
            var pos = controller.relative(side);
            if (!level.hasChunkAt(pos)) continue;
            var block = level.getBlockState(pos).getBlock();
            for (var entry : BlockMap.HERMETIC_CASING.int2ObjectEntrySet()) {
                if (block == entry.getValue().get()) multiplier = Math.max(multiplier, entry.getIntKey() + 1);
            }
            if (!(level.getBlockEntity(pos) instanceof ItemBusPartMachine bus) || bus.getIo() != IO.IN
                    || !controller.equals(uniqueNeighbor(level, pos, CoreAE.ARRAY.get()))) continue;
            var inventory = bus.getInventory();
            for (int i = 0; i < inventory.getSlots(); i++) {
                var stack = inventory.getStackInSlot(i);
                if (stack.getItem() instanceof IStorageComponent component && component.isStorageComponent(stack)) {
                    total += (long) component.getBytes(stack) * stack.getCount();
                }
            }
        }
        return total * multiplier;
    }
}
