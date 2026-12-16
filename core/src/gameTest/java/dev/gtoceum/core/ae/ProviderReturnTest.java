// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.List;

import appeng.api.AECapabilities;
import appeng.api.config.Actionable;
import appeng.api.config.LockCraftingMode;
import appeng.api.config.Settings;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.helpers.InterfaceLogicHost;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

final class ProviderReturnTest {
    static void check(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel();
        var block = helper.absolutePos(pos);
        var provider = (PatternProviderLogicHost) level.getBlockEntity(block);
        var logic = provider.getLogic();
        var result = AEItemKey.of(Items.OAK_PLANKS);
        var log = AEItemKey.of(Items.OAK_LOG);
        var water = AEFluidKey.of(Fluids.WATER);
        var source = IActionSource.empty();
        var interfacePos = pos.south(2);
        helper.setBlock(interfacePos, BuiltInRegistries.BLOCK.getOptional(Identifier.parse("extendedae:oversize_interface"))
                .orElseThrow());
        var oversized = (InterfaceLogicHost) level.getBlockEntity(helper.absolutePos(interfacePos));
        GtoceumCore.LOGGER.info("Oversize Interface stock limits: planks={} water={}",
                oversized.getConfig().getMaxAmount(result), oversized.getConfig().getMaxAmount(water));
        if (Boolean.getBoolean("gtoceum.smoke.reload")) {
            helper.assertTrue(oversized.getConfig().getMaxAmount(result) == 262144L &&
                    oversized.getConfig().getMaxAmount(water) == 16384000L,
                    "Staged ExtendedAE oversize interface multiplier");
        }
        var pattern = PatternDetailsHelper.encodeProcessingPattern(
                List.of(new GenericStack(log, 2)), List.of(new GenericStack(result, 8)));
        logic.getPatternInv().addItems(pattern);
        logic.getConfigManager().putSetting(Settings.LOCK_CRAFTING_MODE, LockCraftingMode.LOCK_UNTIL_RESULT);
        helper.setBlock(pos.below(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        helper.setBlock(pos.above(), Blocks.BARREL);
        helper.setBlock(pos.west(), CoreAE.DISK.get());
        var disk = (NetworkMachine) level.getBlockEntity(block.west());
        helper.runAfterDelay(30, () -> {
            var input = new KeyCounter();
            input.add(log, 2);
            var details = PatternDetailsHelper.decodePattern(pattern, level);
            helper.assertTrue(logic.pushPattern(details, new KeyCounter[]{input}), "Provider rejected valid pattern");
            var buffer = level.getCapability(AECapabilities.ME_STORAGE, block, Direction.UP);
            var part = level.getCapability(AECapabilities.ME_STORAGE, block.east(), Direction.UP);
            helper.assertTrue(buffer == logic.getReturnInv(), "Provider exposed the wrong inventory");
            helper.assertTrue(buffer.insert(result, 8, Actionable.MODULATE, source) == 8, "Item return failed");
            helper.assertTrue(part.insert(water, 1000, Actionable.MODULATE, source) == 1000, "Fluid return failed");
            helper.assertTrue(buffer.extract(result, 8, Actionable.MODULATE, source) == 0, "Return buffer was extractable");
        });
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(logic.getCraftingLockedReason() == LockCraftingMode.LOCK_UNTIL_RESULT,
                    "Buffered items unlocked a craft before storage accepted them");
            level.removeBlock(block.below(), false);
        });
        helper.runAfterDelay(85, () -> {
            helper.assertFalse(disk.getMainNode().isPowered(), "Return buffer must survive an unpowered grid");
            helper.assertTrue(logic.getCraftingLockedReason() == LockCraftingMode.LOCK_UNTIL_RESULT,
                    "Disconnecting cannot release an outstanding craft");
            disk.interact(FakePlayerFactory.getMinecraft(level), AEItems.CELL_COMPONENT_1K.stack());
            helper.setBlock(pos.below(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        });
        helper.runAfterDelay(155, () -> {
            var storage = disk.getMainNode().getGrid().getStorageService().getInventory();
            helper.assertTrue(storage.extract(result, 100, Actionable.MODULATE, source) == 8, "Wrong returned item amount");
            helper.assertTrue(storage.extract(water, 2000, Actionable.MODULATE, source) == 1000, "Wrong returned fluid amount");
            helper.assertTrue(logic.getCraftingLockedReason() == LockCraftingMode.NONE, "Provider stayed locked");
            helper.succeed();
        });
    }
}
