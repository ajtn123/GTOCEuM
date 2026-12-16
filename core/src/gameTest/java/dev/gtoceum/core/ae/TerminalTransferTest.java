// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.config.Actionable;
import appeng.api.config.FuzzyMode;
import appeng.api.features.GridLinkables;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.util.ConfigInventory;
import com.ultramega.ae2importexportcard.registry.ModDataComponents;
import com.ultramega.ae2importexportcard.registry.ModItems;
import com.ultramega.ae2importexportcard.util.AEKeyFilterUtil;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.UUID;

final class TerminalTransferTest {
    static void place(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, AEBlocks.DRIVE.block());
        var drive = (DriveBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
        drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        drive.getInternalInventory().setItemDirect(1, AEItems.FLUID_CELL_1K.stack());
    }

    static void restock(ServerPlayer player, BlockPos access) {
        var filters = ConfigInventory.configTypes(18).build();
        filters.setStack(0, new GenericStack(AEItemKey.of(Items.CRAFTING_TABLE), 1));
        player.getInventory().setItem(1, ItemStack.EMPTY);
        player.getInventory().setItem(12, terminal(player, access, filters, true, true));
    }

    private static ItemStack terminal(ServerPlayer player, BlockPos access, ConfigInventory filters, boolean exporting) {
        var terminal = terminal(player, access, filters, exporting, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, terminal);
        return terminal;
    }

    private static ItemStack terminal(ServerPlayer player, BlockPos access, ConfigInventory filters,
            boolean exporting, boolean crafting) {
        var item = AEItems.WIRELESS_TERMINAL.get();
        var terminal = item.getDefaultInstance();
        item.injectAEPower(terminal, Double.MAX_VALUE, Actionable.MODULATE);
        GridLinkables.get(item).link(terminal, GlobalPos.of(player.level().dimension(), access));
        var card = new ItemStack(exporting ? ModItems.EXPORT_CARD.get() : ModItems.IMPORT_CARD.get());
        var tag = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, player.registryAccess());
        filters.writeToChildTag(tag, "");
        card.set(ModDataComponents.FILTER_CONFIG, tag.buildResult());
        var slots = new int[41];
        slots[1] = 1;
        if (crafting) {
            var upgrades = appeng.api.upgrades.UpgradeInventories.forItem(card, 5, null);
            if (!upgrades.addItems(AEItems.CRAFTING_CARD.stack()).isEmpty()
                    || !upgrades.addItems(AEItems.SPEED_CARD.stack()).isEmpty())
                throw new IllegalStateException("Could not install crafting and acceleration cards");
        } else {
            slots[2] = 2;
            slots[3] = 3;
        }
        card.set(ModDataComponents.SELECTED_INVENTORY_SLOTS, new IntArrayList(slots));
        if (!item.getUpgrades(terminal).addItems(card).isEmpty()) throw new AssertionError("Card installation failed");
        return terminal;
    }

    static void check(GameTestHelper h, ServerPlayer player, BlockPos access, NetworkMachine control) {
        var iron = AEItemKey.of(Items.IRON_INGOT);
        var water = AEFluidKey.of(Fluids.WATER);
        var filters = ConfigInventory.configTypes(18).build();
        var mode = FuzzyMode.IGNORE_ALL;
        h.assertTrue(!AEKeyFilterUtil.passesFilter(iron, filters, mode, false, false)
                && AEKeyFilterUtil.passesFilter(water, filters, mode, false, true), "Empty and inverted card filters");
        filters.setStack(0, new GenericStack(iron, 1));
        filters.setStack(1, new GenericStack(water, 1000));
        for (boolean fuzzy : new boolean[]{false, true}) {
            h.assertTrue(AEKeyFilterUtil.passesFilter(iron, filters, mode, fuzzy, false)
                    && AEKeyFilterUtil.passesFilter(water, filters, mode, fuzzy, false)
                    && !AEKeyFilterUtil.passesFilter(water, filters, mode, fuzzy, true)
                    && !AEKeyFilterUtil.passesFilter(AEFluidKey.of(Fluids.LAVA), filters, mode, fuzzy, false)
                    && AEKeyFilterUtil.passesFilter(AEItemKey.of(Items.GOLD_INGOT), filters, mode, fuzzy, true),
                    "Mixed card filter, fuzzy=" + fuzzy);
        }
        var storage = control.getMainNode().getGrid().getStorageService().getInventory();
        var inv = player.getInventory();
        inv.setItem(1, new ItemStack(Items.IRON_INGOT, 8));
        inv.setItem(2, new ItemStack(Items.WATER_BUCKET));
        inv.setItem(3, new ItemStack(Items.GOLD_INGOT));
        var importer = terminal(player, access, filters, false);
        for (int i = 0; i < 10; i++) importer.getItem().inventoryTick(importer, h.getLevel(), player, EquipmentSlot.MAINHAND);
        h.assertTrue(inv.getItem(1).isEmpty() && inv.getItem(2).is(Items.BUCKET) && inv.getItem(3).is(Items.GOLD_INGOT)
                && storage.extract(iron, 100, Actionable.SIMULATE, IActionSource.empty()) == 8
                && storage.extract(water, 2000, Actionable.SIMULATE, IActionSource.empty()) == 1000,
                "Mixed import: " + inv.getItem(1) + ", " + inv.getItem(2) + ", " + inv.getItem(3));
        var exporter = terminal(player, access, filters, true);
        control.owner = UUID.randomUUID();
        exporter.getItem().inventoryTick(exporter, h.getLevel(), player, EquipmentSlot.MAINHAND);
        h.assertTrue(inv.getItem(1).isEmpty() && inv.getItem(2).is(Items.BUCKET), "Revoked terminal restocked");
        control.owner = player.getUUID();
        for (int i = 0; i < 10; i++) exporter.getItem().inventoryTick(exporter, h.getLevel(), player, EquipmentSlot.MAINHAND);
        h.assertTrue(inv.getItem(1).is(Items.IRON_INGOT) && inv.getItem(1).getCount() == 8
                && inv.getItem(2).is(Items.WATER_BUCKET) && inv.getItem(3).is(Items.GOLD_INGOT)
                && storage.extract(iron, 1, Actionable.SIMULATE, IActionSource.empty()) == 0
                && storage.extract(water, 1, Actionable.SIMULATE, IActionSource.empty()) == 0,
                "Mixed restock: " + inv.getItem(1) + ", " + inv.getItem(2) + ", " + inv.getItem(3));
    }
}
