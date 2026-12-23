// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.function.Predicate;

import appeng.api.implementations.items.IStorageComponent;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.common.block.BlockMap;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The access hatch owns the disk. A controller borrows capacity from its adjacent GT input buses and from the ME
 * storage cores connected to it.
 */
final class DiskArray {
    static final int MAX_CORES = 768;
    static final int INFINITE_COMPONENTS = 64;
    /** From this capacity on, infinite cell components lift the limit. */
    static final long LARGE = 1_000_000_000_000L;

    static boolean isAccess(BlockState state) {
        return state.is(CoreAE.ACCESS.get()) || MEHatches.STORAGE.stream().anyMatch(hatch -> state.is(hatch.getBlock()));
    }

    private static BlockPos uniqueNeighbor(Level level, BlockPos center, Predicate<BlockState> block) {
        BlockPos result = null;
        for (var side : Direction.values()) {
            var pos = center.relative(side);
            if (!level.hasChunkAt(pos) || !block.test(level.getBlockState(pos))) continue;
            if (result != null) return null;
            result = pos;
        }
        return result;
    }

    private static boolean isController(BlockState state) {
        return state.is(CoreAE.ARRAY.get());
    }

    /** Bytes in the bank of storage cores that touches this controller, or 0 when two controllers share a bank. */
    private static long coreBytes(Level level, BlockPos controller) {
        long total = 0;
        int cores = 0;
        var seen = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        queue.add(controller);
        seen.add(controller);
        while (!queue.isEmpty()) {
            var pos = queue.remove();
            for (var side : Direction.values()) {
                var next = pos.relative(side);
                if (!level.hasChunkAt(next) || !seen.add(next)) continue;
                var state = level.getBlockState(next);
                if (isController(state)) {
                    if (!pos.equals(controller)) return 0;
                    continue;
                }
                for (int i = 0; i < CoreAE.STORAGE.size(); i++) {
                    if (!state.is(CoreAE.STORAGE.get(i).get())) continue;
                    if (cores++ == MAX_CORES) return total;
                    total += 1L << 26 + 2 * (i + 1);
                    queue.add(next);
                }
            }
        }
        return total;
    }

    static long capacity(Level level, BlockPos hatch) {
        var controller = uniqueNeighbor(level, hatch, DiskArray::isController);
        if (controller == null || !hatch.equals(uniqueNeighbor(level, controller, DiskArray::isAccess))) return 0;
        int multiplier = 0;
        int infinite = 0;
        long total = 0;
        for (var side : Direction.values()) {
            var pos = controller.relative(side);
            if (!level.hasChunkAt(pos)) continue;
            var block = level.getBlockState(pos).getBlock();
            for (var entry : BlockMap.HERMETIC_CASING.int2ObjectEntrySet()) {
                if (block == entry.getValue().get()) multiplier = Math.max(multiplier, entry.getIntKey() + 1);
            }
            if (!(level.getBlockEntity(pos) instanceof ItemBusPartMachine bus) || bus.getIo() != IO.IN
                    || !controller.equals(uniqueNeighbor(level, pos, DiskArray::isController))) continue;
            var inventory = bus.getInventory();
            for (int i = 0; i < inventory.getSlots(); i++) {
                var stack = inventory.getStackInSlot(i);
                if (stack.is(GTOItems.INFINITE_CELL_COMPONENT.get())) infinite += stack.getCount();
                else if (stack.getItem() instanceof IStorageComponent component && component.isStorageComponent(stack)) {
                    total += (long) component.getBytes(stack) * stack.getCount();
                }
            }
        }
        long bytes = total * multiplier + coreBytes(level, controller);
        return bytes >= LARGE && infinite >= INFINITE_COMPONENTS ? DiskBay.UNLIMITED : bytes;
    }
}
