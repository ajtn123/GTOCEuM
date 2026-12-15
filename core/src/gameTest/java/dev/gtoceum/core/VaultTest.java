// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEBlocks;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.machines.MultiBlockG;
import dev.gtoceum.core.common.machine.multiblock.part.MEStorageHatch;
import dev.gtoceum.core.common.machine.multiblock.storage.MultiblockMEStorageMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;

public final class VaultTest {
    private static MultiblockMEStorageMachine build(GameTestHelper helper, int offset, MultiblockMachineDefinition def) {
        var vault = build(helper.getLevel(), helper.absolutePos(new BlockPos(offset, 4, 6)), def);
        helper.assertTrue(vault.isFormed(), "Form an LV vault at " + offset);
        return vault;
    }

    public static MultiblockMEStorageMachine build(net.minecraft.server.level.ServerLevel level, BlockPos base,
                                                   MultiblockMachineDefinition def) {
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = 0; z <= 2; z++) {
            var block = GTBlocks.STEEL_HULL.get();
            if (x == 0 && y == 0) block = switch (z) {
                case 0 -> def.getBlock();
                case 1 -> GTBlocks.HERMETIC_CASING_LV.get();
                default -> GTOMachines.VAULT_HATCH.get().getBlock();
            };
            level.setBlockAndUpdate(base.offset(x, y, z), block.defaultBlockState());
        }
        var vault = (MultiblockMEStorageMachine) MetaMachine.getMachine(level, base);
        vault.setFrontFacing(Direction.NORTH);
        var hatch = (MEStorageHatch) MetaMachine.getMachine(level, base.south(2));
        hatch.setFrontFacing(Direction.SOUTH);
        vault.checkAndFormStructure();
        return vault;
    }

    static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var items = build(helper, 4, MultiBlockG.ITEM_VAULT.get());
        var fluids = build(helper, 10, MultiBlockG.FLUID_VAULT.get());
        var mixed = build(helper, 16, MultiBlockG.GENERAL_VAULT.get());
        var supply = mixed.getBlockPos().south(3);
        level.setBlockAndUpdate(supply, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        var key = AEItemKey.of(Items.COPPER_INGOT);
        var water = AEFluidKey.of(Fluids.WATER);
        var source = IActionSource.empty();
        var simulate = Actionable.SIMULATE;
        var write = Actionable.MODULATE;
        helper.assertTrue(items.insert(water, 1, simulate, source) == 0 && fluids.insert(key, 1, simulate, source) == 0 &&
                items.insert(key, Long.MAX_VALUE, simulate, source) == 38400 &&
                fluids.insert(water, Long.MAX_VALUE, simulate, source) == 1600000, "Vault filters and LV capacity");
        var hatch = (MEStorageHatch) MetaMachine.getMachine(level, mixed.getBlockPos().south(2));
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(hatch.isOnline(), "Vault ME hatch must join the grid");
            var inventory = hatch.getMainNode().getGrid().getStorageService().getInventory();
            helper.assertTrue(inventory.insert(key, 19200, write, source) == 19200 &&
                    inventory.insert(water, Long.MAX_VALUE, write, source) == 800000 &&
                    inventory.insert(key, 1, write, source) == 0, "Mixed vault shares one capacity");
            var tag = mixed.saveWithFullMetadata(level.registryAccess());
            var restored = (MultiblockMEStorageMachine) BlockEntity.loadStatic(mixed.getBlockPos(),
                    mixed.getBlockState(), tag, level.registryAccess());
            helper.assertTrue(restored != null && restored.collectComponents().equals(mixed.collectComponents()) &&
                    restored.collectComponents().has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),
                    "Controller data must survive reload and remain on the dropped item");
            mixed.invalidateStructure();
            helper.assertTrue(inventory.extract(water, 1, write, source) == 0, "Invalid vault must disconnect");
            mixed.checkAndFormStructure();
            helper.assertTrue(mixed.isFormed() && inventory.extract(water, Long.MAX_VALUE, simulate, source) == 800000,
                    "Reformation restores the same contents");
            level.removeBlock(supply, false);
        });
        helper.runAfterDelay(90, () -> {
            helper.assertFalse(hatch.isOnline(), "Removing power disconnects the vault");
            level.setBlockAndUpdate(supply, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        });
        helper.runAfterDelay(150, () -> {
            helper.assertTrue(hatch.isOnline(), "Restore grid power");
            var inventory = hatch.getMainNode().getGrid().getStorageService().getInventory();
            helper.assertTrue(inventory.extract(key, Long.MAX_VALUE, write, source) == 19200 &&
                    inventory.extract(water, Long.MAX_VALUE, write, source) == 800000 &&
                    inventory.extract(key, 1, write, source) == 0, "Reconnect without duplication or loss");
            helper.succeed();
        });
    }
}
