// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.config.Actionable;
import appeng.api.config.OperationMode;
import appeng.api.config.PowerMultiplier;
import appeng.api.config.YesNo;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import appeng.api.config.RedstoneMode;
import appeng.api.config.Settings;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartHost;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.StorageCells;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import com.glodblock.github.extendedae.common.parts.PartActiveFormationPlane;
import com.glodblock.github.extendedae.common.parts.PartPreciseExportBus;
import com.glodblock.github.extendedae.common.tileentities.TileExMolecularAssembler;
import com.glodblock.github.extendedae.common.tileentities.TileExIOPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

final class ExtendedTransferTest {
    private static final BlockPos BUS = new BlockPos(6, 7, 5);
    private static final BlockPos PORT = new BlockPos(10, 7, 5);
    private static final IActionSource SOURCE = IActionSource.empty();

    static void check(GameTestHelper h) {
        h.setBlock(BUS.east(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        h.setBlock(BUS, AEBlocks.CABLE_BUS.block());
        h.setBlock(BUS.below(), Blocks.BARREL);
        drive(h, BUS.east().above());
        var host = (IPartHost) h.getLevel().getBlockEntity(h.absolutePos(BUS));
        host.addPart(AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT), null, null);
        var part = (IPartItem<?>) BuiltInRegistries.ITEM.getOptional(Identifier.parse("extendedae:precise_export_bus"))
                .orElseThrow();
        var bus = (PartPreciseExportBus) host.addPart(part, Direction.DOWN, null);
        bus.getConfig().setStack(0, new GenericStack(AEItemKey.of(Items.OAK_PLANKS), 16));
        bus.getUpgrades().setItemDirect(0, new ItemStack(CoreAE.SPEED_CARDS.getFirst().get()));
        var plane = (IPartItem<?>) BuiltInRegistries.ITEM.getOptional(Identifier.parse("extendedae:active_formation_plane"))
                .orElseThrow();
        host.addPart(plane, Direction.NORTH, null);

        h.setBlock(PORT.above(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        h.setBlock(PORT, BuiltInRegistries.BLOCK.getOptional(Identifier.parse("extendedae:ex_io_port")).orElseThrow());
        var cells = drive(h, PORT.below()).getInternalInventory();
        cells.setItemDirect(1, new ItemStack(BuiltInRegistries.ITEM.getOptional(
                CoreAE.id("infinity_white_concrete_cell")).orElseThrow()));
    }

    private static DriveBlockEntity drive(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, AEBlocks.DRIVE.block());
        var drive = (DriveBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
        drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
        return drive;
    }

    static void active(GameTestHelper h) {
        var level = h.getLevel();
        var cable = (IPartHost) level.getBlockEntity(h.absolutePos(BUS));
        var bus = (PartPreciseExportBus) cable.getPart(Direction.DOWN);
        var barrel = (Container) level.getBlockEntity(h.absolutePos(BUS.below()));
        var node = bus.getGridNode();
        h.assertTrue(node.isActive(), "Precise export bus joined AE grid");
        var oak = AEItemKey.of(Items.OAK_PLANKS);
        var service = node.getGrid().getStorageService();
        var store = service.getInventory();
        h.assertTrue(store.insert(oak, 15, Actionable.MODULATE, SOURCE) == 15, "Seed precise export grid");
        service.invalidateCache();
        bus.tickingRequest(node, 5);
        h.assertTrue(barrel.isEmpty(), "Partial source batch leaked");
        for (int i = 1; i < barrel.getContainerSize(); i++) barrel.setItem(i, new ItemStack(Items.STONE, 64));
        h.assertTrue(store.insert(oak, 145, Actionable.MODULATE, SOURCE) == 145, "Seed exact exports");
        service.invalidateCache();
        for (int space : new int[] {15, 16, 31, 48, 64}) {
            barrel.setItem(0, space == 64 ? ItemStack.EMPTY : new ItemStack(Items.OAK_PLANKS, 64 - space));
            long before = store.extract(oak, 1000, Actionable.SIMULATE, SOURCE);
            bus.tickingRequest(node, 5);
            int sent = space / 16 * 16;
            h.assertTrue(barrel.getItem(0).getCount() == 64 - space + sent
                            && before - store.extract(oak, 1000, Actionable.SIMULATE, SOURCE) == sent,
                    "Precise export free space=" + space + ", received " + barrel.getItem(0));
        }
        // Pulse mode consumes exactly one batch per rising edge even with higher-tier acceleration.
        barrel.setItem(0, ItemStack.EMPTY);
        store.insert(oak, 64, Actionable.MODULATE, SOURCE);
        service.invalidateCache();
        bus.getUpgrades().setItemDirect(1, AEItems.REDSTONE_CARD.stack());
        bus.getConfigManager().putSetting(Settings.REDSTONE_CONTROLLED, RedstoneMode.SIGNAL_PULSE);
        for (int i = 1; i <= 2; i++) {
            h.setBlock(BUS.above(), Blocks.REDSTONE_BLOCK);
            bus.onRedstoneLevelMayHaveChanged();
            bus.tickingRequest(node, 5);
            bus.tickingRequest(node, 5);
            h.assertTrue(barrel.getItem(0).getCount() == 16 * i, "Precise export pulse " + i);
            h.setBlock(BUS.above(), Blocks.AIR);
            bus.onRedstoneLevelMayHaveChanged();
        }

        var plane = (PartActiveFormationPlane) cable.getPart(Direction.NORTH);
        var diamond = AEItemKey.of(Items.DIAMOND);
        plane.getConfigManager().putSetting(Settings.PLACE_BLOCK, YesNo.NO);
        plane.getConfig().setStack(0, new GenericStack(diamond, 1));
        store.insert(diamond, 256, Actionable.MODULATE, SOURCE);
        service.invalidateCache();
        int remaining = 256;
        for (int cards = 0; cards <= 4; cards++) {
            if (cards > 0) plane.getUpgrades().setItemDirect(cards - 1, AEItems.SPEED_CARD.stack());
            plane.tickingRequest(plane.getGridNode(), 5);
            // The drop strategy can spawn only one ordinary item stack per operation.
            remaining -= Math.min(64, appeng.parts.automation.IOBusPart.getOperationsForSpeedCards(cards));
            long available = store.extract(diamond, 256, Actionable.SIMULATE, SOURCE);
            h.assertTrue(available == remaining, "Active formation plane with " + cards + " cards left " + available);
        }

        var port = (TileExIOPort) level.getBlockEntity(h.absolutePos(PORT));
        var grid = port.getMainNode().getGrid();
        var inventory = grid.getStorageService().getInventory();
        var concrete = AEItemKey.of(Items.WHITE_CONCRETE);
        h.assertTrue(inventory.isInfinite(concrete) && !inventory.isInfinite(oak), "Drive infinity must be per key");
        var sourceCell = AEItems.ITEM_CELL_64K.stack();
        StorageCells.getCellInventory(sourceCell, null).insert(oak, 40000, Actionable.MODULATE, SOURCE);
        port.getInternalInventory().setItemDirect(0, sourceCell);
        port.getUpgrades().setItemDirect(0, new ItemStack(CoreAE.SPEED_CARDS.getFirst().get()));
        port.tickingRequest(port.getMainNode().getNode(), 1);
        var amount = inventory.extract(oak, 40000, Actionable.SIMULATE, SOURCE);
        h.assertTrue(amount == 32768, "Extended IO port tier II moved " + amount + " of 40000");
        port.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
        port.getConfigManager().putSetting(Settings.OPERATION_MODE, OperationMode.FILL);
        grid.getStorageService().invalidateCache();
        port.tickingRequest(port.getMainNode().getNode(), 1);
        var filled = StorageCells.getCellInventory(port.getInternalInventory().getStackInSlot(0), null);
        h.assertTrue(filled != null && filled.getAvailableStacks().get(oak) == 32768
                        && filled.getAvailableStacks().get(concrete) == 0,
                "Adjacent infinity cell should neither mint concrete nor block finite transfers");
    }

    static void assemblers(GameTestHelper h, IPatternDetails details) {
        for (int x : new int[]{6, 10}) {
            var pos = new BlockPos(x, 2, 4);
            h.setBlock(pos, BuiltInRegistries.BLOCK.getOptional(Identifier.parse("extendedae:ex_molecular_assembler"))
                    .orElseThrow());
            h.setBlock(pos.below(), AEBlocks.ENERGY_CELL.block());
            var cell = (EnergyCellBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos.below()));
            cell.injectAEPower(cell.getAEMaxPower(), Actionable.MODULATE);
        }
        h.runAfterDelay(35, () -> {
            assembler(h, details, 6, 0, 5, 100);
            assembler(h, details, 10, 5, 1, 500);
            h.succeed();
        });
    }

    private static void assembler(GameTestHelper h, IPatternDetails details, int x, int cards, int ticks, int cost) {
        var machine = (TileExMolecularAssembler) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(x, 2, 4)));
        var node = machine.getMainNode().getNode();
        var energy = node.getGrid().getEnergyService();
        for (int i = 0; i < cards; i++) machine.getUpgrades().setItemDirect(i, AEItems.SPEED_CARD.stack());
        for (int i = 0; i < TileExMolecularAssembler.MAX_THREAD; i++) {
            var inputs = new KeyCounter();
            inputs.add(AEItemKey.of(Items.OAK_PLANKS), 4);
            h.assertTrue(machine.pushPattern(details, new KeyCounter[]{inputs}, Direction.UP), "Assembler job " + i);
        }
        double before = energy.extractAEPower(1e6, Actionable.SIMULATE, PowerMultiplier.CONFIG);
        for (int i = 1; i <= ticks; i++) {
            machine.tickingRequest(node, 1);
            for (int lane = 0; lane < TileExMolecularAssembler.MAX_THREAD; lane++) {
                var result = machine.getCraftInventory(lane).getStackInSlot(9);
                h.assertTrue(i == ticks ? result.is(Items.CRAFTING_TABLE) && result.getCount() == 1 : result.isEmpty(),
                        "Extended assembler lane " + lane + " tick " + i + " cards " + cards + " result " + result);
            }
        }
        double used = before - energy.extractAEPower(1e6, Actionable.SIMULATE, PowerMultiplier.CONFIG);
        h.assertTrue(Math.abs(used - cost * TileExMolecularAssembler.MAX_THREAD) < 0.01,
                "Extended assembler cost with " + cards + " cards " + used);
    }
}
