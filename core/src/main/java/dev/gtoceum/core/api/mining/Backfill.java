// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;

/** One real BlockItem from the selected feed inventory, with its placement rules and components. */
final class Backfill {
    private Backfill() {}

    static String place(MiningRig rig, MineBook.Site site, MineAccess access, BlockPos pos) {
        ServerLevel level = access.level;
        if (!access.permitted(pos)) return "protected";
        if (!level.getBlockState(pos).isAir()) return "occupied";
        var supply = rig.machine.getBlockPos().relative(site.supply);
        if (!rig.level.hasChunkAt(supply)) return "supply";
        var feed = rig.level == level ? access : new MineAccess(rig.level, site.operator);
        if (!feed.permitted(supply)) return "protected";
        var handler = rig.level.getCapability(Capabilities.Item.BLOCK, supply, site.supply.getOpposite());
        if (handler == null || handler.size() == 0) return "supply";
        boolean blocked = false;
        int attempts = 0;
        // Bound the scan even for an inventory exposing many thousands of virtual slots.
        for (int i = 0; i < Math.min(64, handler.size()); i++) {
            int slot = Math.floorMod(site.supplySlot++, handler.size());
            var resource = handler.getResource(slot);
            if (!(resource.getItem() instanceof BlockItem block)) continue;
            if (block.getBlock() instanceof FallingBlock && FallingBlock.isFree(level.getBlockState(pos.below()))) {
                blocked = true;
                continue;
            }
            // Do not call another mod's placement code inside an open transfer transaction.
            // Simulate extraction, capture placement, then recheck and debit the same slot.
            try (var tx = Transaction.openRoot()) {
                if (handler.extract(slot, resource, 1, tx) != 1) continue;
            }
            var snapshots = tryPlace(access, pos, block, resource.toStack(1));
            if (snapshots.isEmpty()) {
                blocked = true;
                if (++attempts >= 8) break;
                continue;
            }
            boolean paid = false;
            try {
                var current = rig.level.getCapability(Capabilities.Item.BLOCK, supply, site.supply.getOpposite());
                if (current == null || slot >= current.size() || !feed.permitted(supply)) return "supply";
                try (var tx = Transaction.openRoot()) {
                    if (current.extract(slot, resource, 1, tx) != 1) return "supply";
                    tx.commit();
                }
                paid = true;
            } finally {
                if (!paid) rollback(level, snapshots);
            }
            var snapshot = snapshots.getFirst();
            var state = level.getBlockState(pos);
            state.onPlace(level, pos, snapshot.getState(), false);
            level.markAndNotifyBlock(pos, level.getChunkAt(pos), snapshot.getState(), state, snapshot.getFlags(), 512);
            site.supplySlot = slot;
            return "";
        }
        return blocked ? "placement" : "supply";
    }

    /** Capture first so multi-block items and cancelled placements cannot escape the excavated cell. */
    private static List<BlockSnapshot> tryPlace(MineAccess access, BlockPos pos, BlockItem block, ItemStack stack) {
        var level = access.level;
        if (level.captureBlockSnapshots || !level.capturedBlockSnapshots.isEmpty() ||
                !level.getBlockState(pos).isAir()) return List.of();
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos, false);
        var context = new BlockPlaceContext(access.player, InteractionHand.MAIN_HAND, stack, hit);
        var previous = access.player.getMainHandItem();
        boolean accepted = false;
        List<BlockSnapshot> snapshots = List.of();
        try {
            access.player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
            boolean placed;
            try {
                level.captureBlockSnapshots = true;
                placed = block.place(context).consumesAction();
            } finally {
                level.captureBlockSnapshots = false;
                snapshots = List.copyOf(level.capturedBlockSnapshots);
                level.capturedBlockSnapshots.clear();
            }
            if (!placed || snapshots.isEmpty()) return List.of();
            for (var snap : snapshots) {
                if (!snap.getPos().equals(pos)) return List.of();
            }
            var newState = level.getBlockState(pos);
            if (newState.isAir() || EventHooks.onBlockPlace(access.player, snapshots.getFirst(), Direction.UP) ||
                    level.getBlockState(pos) != newState) return List.of();
            accepted = true;
            return snapshots;
        } finally {
            access.player.setItemInHand(InteractionHand.MAIN_HAND, previous);
            if (!accepted && !snapshots.isEmpty()) rollback(level, snapshots);
        }
    }

    private static void rollback(ServerLevel level, List<BlockSnapshot> snapshots) {
        try {
            level.restoringBlockSnapshots = true;
            for (var snap : snapshots.reversed()) snap.restore(snap.getFlags() | Block.UPDATE_CLIENTS);
        } finally {
            level.restoringBlockSnapshots = false;
        }
    }
}
