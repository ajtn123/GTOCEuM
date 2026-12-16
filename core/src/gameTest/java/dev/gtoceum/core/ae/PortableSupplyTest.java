// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.config.Actionable;
import appeng.api.features.GridLinkables;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.items.tools.powered.PortableCellItem;
import com.gregtechceu.gtceu.api.multiblock.util.AutobuildHelper;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.item.behavior.TerminalBehavior;
import dev.gtoceum.core.EquippedCells;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockEvent;

final class PortableSupplyTest {
    private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
    private static final IActionSource SOURCE = IActionSource.empty();

    static void check(GameTestHelper h) {
        var level = h.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Builder"));
        var pos = new BlockPos(3, 3, 3);
        h.setBlock(pos.below(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        h.setBlock(pos, CoreAE.DISK.get());
        h.setBlock(pos.west(), CoreAE.SECURITY.get());
        h.setBlock(pos.above(), AEBlocks.WIRELESS_ACCESS_POINT.block().defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        var disk = (NetworkMachine) level.getBlockEntity(h.absolutePos(pos));
        var security = (NetworkMachine) level.getBlockEntity(h.absolutePos(pos.west()));
        security.owner = UUID.randomUUID();
        disk.interact(player, AEItems.CELL_COMPONENT_1K.stack());
        var access = h.absolutePos(pos.above());
        player.setPos(Vec3.atCenterOf(access.east()));
        h.runAfterDelay(40, () -> {
            var grid = disk.getMainNode().getGrid().getStorageService().getInventory();
            h.assertTrue(grid.insert(STONE, 3, Actionable.MODULATE, SOURCE) == 3, "Network fixture");
            var terminal = new ItemStack(GTItems.TERMINAL.asItem());
            var inv = player.getInventory();
            inv.setItem(0, terminal);
            GridLinkables.get(terminal.getItem()).link(terminal, GlobalPos.of(level.dimension(), access));
            inv.setItem(1, new ItemStack(Items.STONE));
            inv.setItem(2, new ItemStack(Items.STONE));
            var named = new ItemStack(Items.STONE);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Reserved"));
            inv.setItem(3, named);
            var issued = AEItems.ISSUE_ITEM_CELL.stack();
            var powered = AEItems.PORTABLE_ITEM_CELL1K.stack();
            inv.setItem(4, issued);
            inv.setItem(5, powered);
            fill(issued, 2);
            fill(powered, 1);
            h.assertTrue(available(player, terminal) == 4, "Counted locked grid, named stack or empty battery");
            AEItems.PORTABLE_ITEM_CELL1K.get().injectAEPower(powered, 50, Actionable.MODULATE);
            security.owner = player.getUUID();
            h.assertTrue(available(player, terminal) == 8 && available(player, terminal) == 8
                    && AEItems.PORTABLE_ITEM_CELL1K.get().getAECurrentPower(powered) == 50, "Preview charged or missed stock");
            player.setPos(Vec3.atCenterOf(access.east(256)));
            h.assertTrue(available(player, terminal) == 5, "Out-of-range grid supplied materials");
            player.setPos(Vec3.atCenterOf(access.east()));
            var start = h.absolutePos(new BlockPos(2, 5, 6));
            for (int i = 0; i < 5; ++i) {
                h.assertTrue(place(player, terminal, start.east(i)), "Placement " + i);
                h.assertTrue(count(issued) == Math.max(0, Math.min(2, 3 - i))
                        && count(powered) == (i < 4 ? 1 : 0)
                        && grid.extract(STONE, 9, Actionable.SIMULATE, SOURCE) == 3, "Wrong order " + i);
            }
            h.assertTrue(!place(player, terminal, start) && named.getCount() == 1, "Replaced an occupied block");
            for (int i = 1; i < 36; ++i) if (inv.getItem(i).isEmpty()) inv.setItem(i, new ItemStack(Items.DIRT, 64));
            var target = start.north();
            var original = level.getBlockState(target);
            h.assertTrue(original.canBeReplaced() && available(player, terminal) == 3,
                    "Expected replaceable target " + original + " with three ME blocks, found " + available(player, terminal));
            Consumer<BlockEvent.EntityPlaceEvent> veto = event -> {
                if (event.getEntity() == player) event.setCanceled(true);
            };
            NeoForge.EVENT_BUS.addListener(veto);
            try {
                h.assertTrue(!place(player, terminal, target), "Cancelled placement accepted");
                h.assertTrue(level.getBlockState(target) == original, "Veto left " + level.getBlockState(target));
                h.assertTrue(available(player, terminal) == 3, "Veto left stock " + available(player, terminal));
            } finally {
                NeoForge.EVENT_BUS.unregister(veto);
            }
            Consumer<BlockEvent.EntityPlaceEvent> revoke = event -> {
                if (event.getEntity() == player) security.owner = UUID.randomUUID();
            };
            NeoForge.EVENT_BUS.addListener(revoke);
            try {
                h.assertTrue(!place(player, terminal, target) && level.getBlockState(target) == original
                        && available(player, terminal) == 0, "Permission change during placement ignored");
            } finally {
                NeoForge.EVENT_BUS.unregister(revoke);
            }
            security.owner = player.getUUID();
            h.assertTrue(place(player, terminal, target) && available(player, terminal) == 2, "Network debit");
            buildFurnace(h, player, terminal, grid);
            h.setBlock(pos.above(), Blocks.AIR);
            h.assertTrue(available(player, terminal) == 0, "Disconnected grid still accessible");
            // Keep the drop in a clear line of sight beneath the newly built furnace.
            player.setPos(Vec3.atCenterOf(h.absolutePos(new BlockPos(1, 2, 1))));
            cards(h, player);
            mounted(h, player);
            h.succeed();
        });
    }

    private static void buildFurnace(GameTestHelper h, ServerPlayer player, ItemStack terminal,
                                     appeng.api.storage.MEStorage grid) {
        var pos = new BlockPos(3, 7, 2);
        h.setBlock(pos, GTMultiMachines.PRIMITIVE_BLAST_FURNACE.get().getBlock());
        var center = h.absolutePos(pos);
        var controller = (MultiblockControllerMachine) MetaMachine.getMachine(h.getLevel(), center);
        var inventory = player.getInventory();
        inventory.clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, terminal);
        var bricks = GTBlocks.CASING_PRIMITIVE_BRICKS.asItem();
        var key = AEItemKey.of(bricks);
        inventory.setItem(1, new ItemStack(bricks, 5));
        var carried = AEItems.ISSUE_ITEM_CELL.stack();
        var portable = new ItemStack(CoreAE.ISSUE_TERMINAL.get());
        inventory.setItem(2, portable);
        var powered = equipped();
        if (net.neoforged.fml.ModList.get().isLoaded("curios")) powered = EquippedCells.equip(player, powered);
        else inventory.setItem(3, powered);
        var first = StorageCells.getCellInventory(carried, null);
        var second = StorageCells.getCellInventory(powered, null);
        h.assertTrue(first.insert(key, 9, Actionable.MODULATE, SOURCE) == 9, "Seed issued cell");
        portable.set(net.minecraft.core.component.DataComponents.CONTAINER,
                net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(carried)));
        h.assertTrue(!player.isCreative() && second.insert(key, 7, Actionable.MODULATE, SOURCE) == 7
                        && grid.insert(key, 11, Actionable.MODULATE, SOURCE) == 11
                        && AutobuildHelper.available(player, terminal, bricks, 64) == 32,
                "Survival furnace needs 32 firebricks from inventory, two cells and ME");
        var behavior = new TerminalBehavior();
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(center), Direction.NORTH, center, false));
        h.assertTrue(behavior.onItemUseFirst(terminal, context) == InteractionResult.SUCCESS,
                "Load the furnace in the terminal");
        player.setShiftKeyDown(true);
        try {
            h.assertTrue(behavior.useOn(context) == InteractionResult.SUCCESS && controller.isFormed(),
                    "Build the primitive furnace in survival " + controller.getDefaultPatternState().getErrors());
        } finally {
            player.setShiftKeyDown(false);
        }
        h.assertTrue(AutobuildHelper.available(player, terminal, bricks, 64) == 0
                        && CoreAE.ISSUE_TERMINAL.get().getMenuHost(player, appeng.menu.locator.MenuLocators.forInventorySlot(2), null)
                        .getInventory().getAvailableStacks().isEmpty()
                        && StorageCells.getCellInventory(powered, null).getAvailableStacks().isEmpty()
                        && grid.extract(key, 1, Actionable.SIMULATE, SOURCE) == 0,
                "Autobuild did not charge all four sources exactly once");
    }

    private static int available(ServerPlayer player, ItemStack terminal) {
        return AutobuildHelper.available(player, terminal, Items.STONE, 64);
    }

    private static boolean place(ServerPlayer player, ItemStack terminal, BlockPos pos) {
        return AutobuildHelper.placeFromSupply(player, terminal, pos, Blocks.STONE.defaultBlockState());
    }

    private static long fill(ItemStack cell, int count) {
        return StorageCells.getCellInventory(cell, null).insert(STONE, count, Actionable.MODULATE, SOURCE);
    }

    private static long count(ItemStack cell) {
        return StorageCells.getCellInventory(cell, null).extract(STONE, Long.MAX_VALUE, Actionable.SIMULATE, SOURCE);
    }

    private static ItemStack equipped(Item... cards) {
        var stack = AEItems.PORTABLE_ITEM_CELL1K.stack();
        var cell = (PortableCellItem) stack.getItem();
        cell.injectAEPower(stack, 1000, Actionable.MODULATE);
        var upgrades = cell.getUpgrades(stack);
        for (var card : cards) {
            if (!upgrades.addItems(new ItemStack(card)).isEmpty()) throw new AssertionError("Unsupported " + card);
        }
        return stack;
    }

    private static void mounted(GameTestHelper h, ServerPlayer player) {
        var inv = player.getInventory();
        inv.clearContent();
        var item = CoreAE.ISSUE_TERMINAL.get();
        var terminal = new ItemStack(item);
        inv.setItem(0, terminal);
        var locator = appeng.menu.locator.MenuLocators.forInventorySlot(0);
        var host = item.getMenuHost(player, locator, null);
        var menu = new appeng.menu.me.items.CraftingTermMenu(5, inv, host);
        var oldMenu = player.containerMenu;
        player.containerMenu = menu;
        try {
            var bays = menu.getSlots(appeng.menu.SlotSemantics.STORAGE_CELL);
            var first = equipped(CoreAE.RESTOCK.get(), CoreAE.DEPOSIT.get());
            fill(first, 1);
            bays.get(0).set(first);
            bays.get(3).set(equipped(CoreAE.PICKUP.get(), CoreAE.MAGNET.get()));
            inv.setItem(1, new ItemStack(Items.STONE, 60));
            inv.setItem(10, new ItemStack(Items.STONE, 8));
            h.assertTrue(PortableSupply.deposit(player) && inv.getItem(10).isEmpty(), "Mounted matching deposit");
            PortableSupply.restock(player);
            h.assertTrue(inv.getItem(1).getCount() == 64 && count(bays.get(0).getItem()) == 5,
                    "Mounted restock must spend the deposited stone");
            var drop = new ItemEntity(h.getLevel(), player.getX(), player.getY(), player.getZ() + 1,
                    new ItemStack(Items.STONE, 3));
            drop.setNoPickUpDelay();
            drop.setDeltaMovement(Vec3.ZERO);
            h.getLevel().addFreshEntity(drop);
            PortableSupply.attract(player);
            h.assertTrue(drop.getDeltaMovement().z < 0, "Mounted magnet");
            drop.playerTouch(player);
            h.assertTrue(drop.isRemoved() && count(bays.get(3).getItem()) == 3
                    && host.getInventory().extract(STONE, 64, Actionable.SIMULATE, SOURCE) == 8,
                    "Mounted pickup should reach only the upgraded cell");
            var log = AEItemKey.of(Items.OAK_LOG);
            h.assertTrue(host.getInventory().insert(log, 3, Actionable.MODULATE, SOURCE) == 3, "Store crafting stock");
            menu.getCraftingMatrix().setItemDirect(0, new ItemStack(Items.OAK_LOG));
            menu.slotsChanged(inv);
            var result = menu.slots.stream().filter(appeng.menu.slot.CraftingTermSlot.class::isInstance)
                    .findFirst().orElseThrow();
            var expected = result.getItem().copy();
            menu.doAction(player, appeng.helpers.InventoryAction.CRAFT_ITEM, result.index, 0);
            h.assertTrue(!expected.isEmpty() && ItemStack.matches(menu.getCarried(), expected)
                    && menu.getCraftingMatrix().getStackInSlot(0).is(Items.OAK_LOG)
                    && host.getInventory().extract(log, 10, Actionable.SIMULATE, SOURCE) == 2,
                    "Portable craft must consume one log and refill the grid once");
            inv.setItem(0, terminal.copy());
            var reopened = item.getMenuHost(player, locator, null);
            var saved = reopened.getPortableCells();
            h.assertTrue(count(saved.getStackInSlot(0)) == 5 && count(saved.getStackInSlot(3)) == 3
                    && AEItems.PORTABLE_ITEM_CELL1K.get().getAECurrentPower(saved.getStackInSlot(0)) < 1000
                    && AEItems.PORTABLE_ITEM_CELL1K.get().getAECurrentPower(saved.getStackInSlot(3)) < 1000
                    && reopened.getInventory().extract(log, 10, Actionable.SIMULATE, SOURCE) == 2,
                    "Reopening the terminal must retain both card inventories, craft and power charges");
        } finally {
            player.containerMenu = oldMenu;
        }
    }

    private static void cards(GameTestHelper h, ServerPlayer player) {
        var inv = player.getInventory();
        inv.clearContent();
        var cell = equipped(CoreAE.RESTOCK.get(), CoreAE.DEPOSIT.get());
        inv.setItem(1, cell);
        inv.setItem(2, new ItemStack(Items.STONE, 60));
        inv.setItem(9, new ItemStack(Items.STONE, 11));
        inv.setItem(10, new ItemStack(Items.DIRT, 6));
        fill(cell, 1);
        h.assertTrue(PortableSupply.deposit(player) && count(cell) == 12 && inv.getItem(9).isEmpty()
                && inv.getItem(10).getCount() == 6 && inv.getItem(2).getCount() == 60, "Matching deposit");
        var host = AEItems.PORTABLE_ITEM_CELL1K.get().getMenuHost(player,
                appeng.menu.locator.MenuLocators.forInventorySlot(1), null);
        var oldMenu = player.containerMenu;
        player.containerMenu = new appeng.menu.me.common.MEStorageMenu(
                appeng.menu.me.common.MEStorageMenu.PORTABLE_ITEM_CELL_TYPE, 1, inv, host);
        try {
            h.assertTrue(host.getInventory().extract(STONE, 64, Actionable.SIMULATE, SOURCE) == 12, "Open cell stock");
            PortableSupply.restock(player);
            h.assertTrue(count(cell) == 8 && inv.getItem(2).getCount() == 64
                    && host.getInventory().extract(STONE, 64, Actionable.SIMULATE, SOURCE) == 8, "Open cell restock");
        } finally {
            player.containerMenu = oldMenu;
        }
        var pickup = equipped(CoreAE.PICKUP.get(), CoreAE.MAGNET.get());
        inv.setItem(1, pickup);
        long capacity = fill(pickup, 100000);
        StorageCells.getCellInventory(pickup, null).extract(STONE, 2, Actionable.MODULATE, SOURCE);
        var drop = new ItemEntity(h.getLevel(), player.getX(), player.getY(), player.getZ() + 2,
                new ItemStack(Items.STONE, 5));
        drop.setNoPickUpDelay();
        drop.setDeltaMovement(Vec3.ZERO);
        h.getLevel().addFreshEntity(drop);
        drop.setTarget(UUID.randomUUID());
        drop.playerTouch(player);
        PortableSupply.attract(player);
        h.assertTrue(drop.getItem().getCount() == 5 && drop.getDeltaMovement().equals(Vec3.ZERO), "Private drop stolen");
        drop.setTarget(null);
        PortableSupply.attract(player);
        h.assertTrue(drop.getDeltaMovement().z < 0, "Magnet failed");
        drop.playerTouch(player);
        h.assertTrue(count(pickup) == capacity && drop.getItem().getCount() == 3
                && inv.countItem(Items.STONE) == 64, "Partial pickup duplicated or lost items");
        drop.playerTouch(player);
        h.assertTrue(count(pickup) == capacity && inv.countItem(Items.STONE) == 67, "Vanilla fallback");
    }
}
