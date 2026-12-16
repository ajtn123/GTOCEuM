// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.List;
import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.StorageCells;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.items.CraftingTermMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

final class TerminalTest {
    private static final BlockPos POS = new BlockPos(3, 4, 10);

    static void check(GameTestHelper h) {
        var player = FakePlayerFactory.get(h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "GreyTech"));
        var inv = player.getInventory();
        var item = CoreAE.ISSUE_TERMINAL.get();
        var terminal = new ItemStack(item);
        var locator = MenuLocators.forInventorySlot(0);
        inv.setItem(0, terminal);
        var host = item.getMenuHost(player, locator, null);
        var menu = new CraftingTermMenu(1, inv, host);
        var bays = menu.getSlots(appeng.menu.SlotSemantics.STORAGE_CELL);
        h.assertTrue(bays.size() == 5, "Five right-side drive slots");
        var stone = AEItemKey.of(Items.STONE);
        var water = AEFluidKey.of(Fluids.WATER);
        var source = IActionSource.empty();
        var issued = AEItems.ISSUE_ITEM_CELL.stack();
        StorageCells.getCellInventory(issued, null).insert(stone, 13, Actionable.MODULATE, source);
        int index = 0;
        for (var stack : List.of(issued, AEItems.ISSUE_FLUID_CELL.stack(), AEItems.PORTABLE_ITEM_CELL1K.stack())) {
            var slot = bays.get(index++);
            h.assertTrue(slot.mayPlace(stack), "Mount portable cell");
            slot.set(stack);
        }
        h.assertTrue(!bays.get(3).mayPlace(terminal) && !bays.get(3).mayPlace(AEItems.ITEM_CELL_1K.stack()),
                "Bays reject terminals and bare cells");
        var storage = host.getInventory();
        h.assertTrue(storage.extract(stone, 3, Actionable.MODULATE, source) == 3
                && storage.insert(water, 1000, Actionable.MODULATE, source) == 1000, "Combined item and fluid storage");
        menu.getCraftingMatrix().setItemDirect(0, new ItemStack(Items.OAK_LOG));
        inv.setItem(0, terminal.copy());
        var reopened = new CraftingTermMenu(3, inv, item.getMenuHost(player, locator, null));
        h.assertTrue(reopened.getCraftingMatrix().getStackInSlot(0).is(Items.OAK_LOG)
                && reopened.getCurrentRecipe() != null, "Persistent portable crafting recipe");
        var eject = reopened.getSlots(appeng.menu.SlotSemantics.STORAGE_CELL);
        h.assertTrue(StorageCells.getCellInventory(eject.get(0).getItem(), null)
                .extract(stone, 100, Actionable.SIMULATE, source) == 10
                && StorageCells.getCellInventory(eject.get(1).getItem(), null)
                .extract(water, 2000, Actionable.SIMULATE, source) == 1000, "Contents persisted on removable cells");
        eject.get(0).remove(1);
        h.assertTrue(item.getMenuHost(player, locator, null).getInventory().insert(stone, 1, Actionable.MODULATE, source) == 0,
                "Discharged cell received free power");

        var charged = AEItems.PORTABLE_ITEM_CELL1K.stack();
        AEItems.PORTABLE_ITEM_CELL1K.get().injectAEPower(charged, 100, Actionable.MODULATE);
        eject.get(4).set(charged);
        var live = reopened.getHost().getInventory();
        h.assertTrue(live.insert(stone, 5, Actionable.MODULATE, source) == 5, "Mounted powered cell transfer");
        var saved = item.getMenuHost(player, locator, null).getPortableCells().getStackInSlot(4);
        h.assertTrue(AEItems.PORTABLE_ITEM_CELL1K.get().getAECurrentPower(saved) < 100
                && StorageCells.getCellInventory(saved, null).extract(stone, 100, Actionable.SIMULATE, source) == 5,
                "Mounted cell persisted both payment and stock");
        var history = new ExchangeStorageMonitor.History();
        for (int i = 0; i <= 3610; i++) history.sample(4000 - i);
        h.assertTrue(history.change(1) == -1 && history.change(60) == -60 && history.change(3600) == -3600,
                "Rolling monitor windows after wrap");
        h.setBlock(POS.below(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        h.setBlock(POS.east(), AEBlocks.PATTERN_PROVIDER.block());
        h.setBlock(POS, AEBlocks.CABLE_BUS.block());
        var bus = (CableBusBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(POS));
        bus.addPart(AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT), null, null);
        var recovery = POS.east(3);
        h.setBlock(recovery, CoreAE.DISK.get());
        var bay = (NetworkMachine) h.getLevel().getBlockEntity(h.absolutePos(recovery));
        for (int i = 0; i < 4; i++) {
            var part = bus.addPart(CoreAE.INTERFACE_PARTS.get(i).get(), Direction.UP, null);
            var stock = part.getInterfaceLogic().getStorage();
            h.assertTrue(stock.size() == 36 && stock.getMaxAmount(water) == 4000L * (4096L << (6 * i)), "Part tier " + i);
            player.setShiftKeyDown(true);
            for (int page = 1; page <= 3; page++) {
                part.onUseWithoutItem(player, Vec3.ZERO);
                h.assertTrue(part.getInterfaceSlotOffset() == 9 * page, "Cable interface page " + (page + 1));
            }
            long items = stock.getMaxAmount(stone);
            long fluid = stock.getMaxAmount(water);
            stock.setStack(0, new GenericStack(stone, items));
            stock.setStack(35, new GenericStack(water, fluid));
            var drops = new java.util.ArrayList<ItemStack>();
            part.addAdditionalDrops(drops, true);
            h.assertTrue(drops.size() == 1 && drops.getFirst().is(CoreAE.DRIVE.get()), "Cable stock recovery");
            part.clearContent();
            bus.removePart(part);
            bay.interact(player, drops.getFirst());
            h.assertTrue(bay.disk.extract(stone, Long.MAX_VALUE, Actionable.MODULATE, source) == items
                    && bay.disk.extract(water, Long.MAX_VALUE, Actionable.MODULATE, source) == fluid
                    && bay.disk.getAvailableStacks().isEmpty(), "Cable item and fluid refund at tier " + (i + 2));
        }
        var terminalPart = bus.addPart(CoreAE.CONTENT.get(), Direction.UP, null);
        terminalPart.rules.setStack(0, new GenericStack(stone, 1));
        terminalPart.rules.setStack(1, new GenericStack(AEItemKey.of(Items.COBBLESTONE), 1));
        terminalPart.invalidate();
        var monitor = bus.addPart(CoreAE.MONITOR.get(), Direction.NORTH, null);
        monitor.setConfiguredItem(stone);
        monitor.setLocked(true);
        var provider = (PatternProviderLogicHost) h.getLevel().getBlockEntity(h.absolutePos(POS.east()));
        provider.getLogic().getPatternInv().addItems(PatternDetailsHelper.encodeProcessingPattern(
                List.of(new GenericStack(AEItemKey.of(Items.COBBLESTONE), 3)), List.of(new GenericStack(AEItemKey.of(Items.GRAVEL), 1))));
    }

    static void active(GameTestHelper h) {
        var bus = (CableBusBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(POS));
        var monitor = (ExchangeStorageMonitor) bus.getPart(Direction.NORTH);
        monitor.onUseWithoutItem(FakePlayerFactory.getMinecraft(h.getLevel()), Vec3.ZERO);
        h.assertTrue(monitor.getRateText().getString().endsWith("/min"), "Locked monitor cycles its interval");
        var logic = ((PatternProviderLogicHost) h.getLevel().getBlockEntity(h.absolutePos(POS.east()))).getLogic();
        var original = PatternDetailsHelper.decodePattern(logic.getPatternInv().getStackInSlot(0), h.getLevel());
        var preferred = logic.getAvailablePatterns().getFirst().getInputs()[0];
        h.assertTrue(preferred.getPossibleInputs()[0].what().equals(AEItemKey.of(Items.STONE))
                && preferred.getMultiplier() == 3 && original.getInputs()[0].getPossibleInputs()[0].what().equals(AEItemKey.of(Items.COBBLESTONE)),
                "Apply preferred key without rewriting pattern");
        var terminal = (PatternContentTerminal) bus.getPart(Direction.UP);
        var player = FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Pattern-Editor"));
        player.setPos(bus.getBlockPos().above().getCenter());
        var editor = new PatternContentMenu(9, player.getInventory(), terminal);
        // A competing alias and a cycle must not change the earlier choice.
        editor.setFilter(9, new ItemStack(Items.DIORITE));
        editor.setFilter(10, new ItemStack(Items.COBBLESTONE));
        editor.setFilter(18, new ItemStack(Items.COBBLESTONE));
        editor.setFilter(19, new ItemStack(Items.STONE));
        editor.setFilter(279, new ItemStack(Items.REDSTONE));
        editor.setFilter(287, GenericStack.wrapInItemStack(new GenericStack(AEFluidKey.of(Fluids.WATER), 1000)));
        player.setPos(bus.getBlockPos().east(30).getCenter());
        editor.setFilter(0, new ItemStack(Items.BRICKS));
        h.assertTrue(AEItemKey.of(Items.STONE).equals(editor.key(0)), "Remote edit after leaving terminal");
        h.runAfterDelay(3, () -> {
            h.assertTrue(terminal.conflicts == 6 && terminal.mixedTypes == Integer.MIN_VALUE,
                    "Expected conflict, cycle and fluid warning on row 32");
            h.assertTrue(logic.getAvailablePatterns().getFirst().getInputs()[0].getPossibleInputs()[0].what()
                    .equals(AEItemKey.of(Items.STONE)), "Conflicting preferences displaced the first row");
            bus.removePartFromSide(Direction.UP);
            h.runAfterDelay(5, () -> {
                h.assertTrue(logic.getAvailablePatterns().getFirst().equals(original), "Removal restores provider inputs");
                h.succeed();
            });
        });
    }
}
