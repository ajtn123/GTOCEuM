// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.Arrays;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.inventories.InternalInventory;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.RecipeAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class AssemblerTest {
    public static void hatch(GameTestHelper helper) {
        var level = helper.getLevel();
        var machine = (dev.gtoceum.core.common.machine.multiblock.electric.SuperMolecularAssemblerMachine)
                dev.gtoceum.core.MachinePortTest.form(helper,
                        dev.gtoceum.core.common.data.machines.MultiBlockG.SUPER_MOLECULAR_ASSEMBLER.get(),
                        new BlockPos(32, 12, 28));
        helper.assertTrue(machine.isFormed(), "Assembler structure " + machine.getDefaultPatternState().getErrors());
        var hatch = machine.getParts().stream().filter(CraftPatternHatch.class::isInstance)
                .map(CraftPatternHatch.class::cast).findFirst().orElseThrow();
        var facing = Arrays.stream(net.minecraft.core.Direction.values())
                .filter(d -> d.getAxis().isHorizontal() && level.isEmptyBlock(hatch.getBlockPos().relative(d))
                        && level.isEmptyBlock(hatch.getBlockPos().relative(d, 2))).findFirst().orElseThrow();
        hatch.setFrontFacing(facing);
        var power = hatch.getBlockPos().relative(facing);
        level.setBlockAndUpdate(power, appeng.core.definitions.AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        var slots = new ItemStack[9];
        Arrays.fill(slots, ItemStack.EMPTY);
        for (int slot : new int[]{0, 1, 3, 4}) slots[slot] = new ItemStack(Items.OAK_PLANKS);
        var input = CraftingInput.of(3, 3, Arrays.asList(slots));
        var recipe = RecipeAccess.getRecipeFor(level, RecipeType.CRAFTING, input);
        var pattern = PatternDetailsHelper.encodeCraftingPattern(recipe, slots, recipe.value().assemble(input), false, false);
        hatch.getTerminalPatternInventory().setItemDirect(0, pattern);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(hatch.getMainNode().isActive() && hatch.getAvailablePatterns().size() == 1,
                    "Powered craft hatch exposes its installed pattern");
            var plan = hatch.getAvailablePatterns().getFirst();
            var oak = AEItemKey.of(Items.OAK_PLANKS);
            var stock = new KeyCounter();
            stock.add(oak, 4);
            var inputs = new KeyCounter[]{stock};
            helper.assertTrue(!hatch.pushPattern(plan, inputs) && stock.get(oak) == 4, "No free unpowered craft");
            var energy = machine.getEnergyContainer();
            energy.changeEnergy(100);
            long before = energy.getEnergyStored();
            helper.assertTrue(hatch.pushPattern(plan, inputs) && stock.isEmpty() && hatch.isBusy()
                    && energy.getEnergyStored() == before - 1, "One paid craft waits for storage");
            stock.add(oak, 4);
            helper.assertTrue(!hatch.pushPattern(plan, inputs) && stock.get(oak) == 4, "Busy hatch refuses a second craft");
            var pos = power.relative(facing);
            level.setBlockAndUpdate(pos, appeng.core.definitions.AEBlocks.DRIVE.block().defaultBlockState());
            var drive = (appeng.blockentity.storage.DriveBlockEntity) level.getBlockEntity(pos);
            drive.getInternalInventory().setItemDirect(0, appeng.core.definitions.AEItems.ITEM_CELL_1K.stack());
            helper.succeedWhen(() -> {
                helper.assertTrue(!hatch.isBusy(), "Pending craft drains after storage reconnects");
                var stored = hatch.getMainNode().getGrid().getStorageService().getInventory().getAvailableStacks();
                helper.assertTrue(stored.get(AEItemKey.of(Items.CRAFTING_TABLE)) == 1, "Exactly one result");
            });
        });
    }

    static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getOptional(Identifier.parse("extendedae:ex_molecular_assembler"))
                .orElseThrow());
        var machine = (ICraftingMachine) level.getBlockEntity(helper.absolutePos(pos));
        var slots = new ItemStack[9];
        Arrays.fill(slots, ItemStack.EMPTY);
        for (int slot : new int[]{0, 1, 3, 4}) slots[slot] = new ItemStack(Items.OAK_PLANKS);
        var input = CraftingInput.of(3, 3, Arrays.asList(slots));
        var recipe = RecipeAccess.getRecipeFor(level, RecipeType.CRAFTING, input);
        helper.assertTrue(recipe != null, "No crafting-table recipe");
        var pattern = PatternDetailsHelper.encodeCraftingPattern(recipe, slots, recipe.value().assemble(input), false, false);
        var details = PatternDetailsHelper.decodePattern(pattern, level);
        var stone = AEItemKey.of(Items.STONE);
        var bad = new KeyCounter();
        bad.add(stone, 4);
        helper.assertTrue(CraftPatternHatch.plan(level, details, new KeyCounter[]{bad}).isEmpty() &&
                bad.get(stone) == 4, "Rejected super assembler inputs stay with the requester");
        var oak = AEItemKey.of(Items.OAK_PLANKS);
        var valid = new KeyCounter();
        valid.add(oak, 4);
        var products = CraftPatternHatch.plan(level, details, new KeyCounter[]{valid});
        helper.assertTrue(products.size() == 1 && products.getFirst().is(Items.CRAFTING_TABLE)
                && valid.get(oak) == 4, "Quote an AE2 crafting plan without taking its ingredients");
        helper.assertFalse(machine.pushPattern(details, new KeyCounter[]{bad}, Direction.UP),
                "Extended assembler accepted stone for a plank pattern");
        helper.assertTrue(bad.get(stone) == 4, "Rejected push consumed inputs");
        var good = new KeyCounter();
        good.add(AEItemKey.of(Items.OAK_PLANKS), 4);
        helper.assertTrue(machine.pushPattern(details, new KeyCounter[]{good}, Direction.UP), "Next valid push blocked");
        good.removeZeros();
        helper.assertTrue(good.isEmpty(), "Accepted push left duplicate inputs");

        // Exercise the add-on's own serialization path with a mismatched saved grid.
        try {
            var threads = machine.getClass().getDeclaredField("threads");
            threads.setAccessible(true);
            var thread = ((Object[]) threads.get(machine))[0];
            var type = thread.getClass();
            var grid = (InternalInventory) type.getMethod("getInternalInventory").invoke(thread);
            var saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            type.getMethod("writeNBT", ValueOutput.class).invoke(thread, saved);
            var tag = saved.buildResult();
            var read = type.getMethod("readNBT", ValueInput.class);
            read.invoke(thread, TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
            helper.assertTrue(type.getMethod("getCurrentPattern").invoke(thread) != null, "Valid plan discarded");
            grid.clear();
            grid.setItemDirect(0, new ItemStack(Items.STONE, 4));
            read.invoke(thread, TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
            helper.assertTrue(type.getMethod("getCurrentPattern").invoke(thread) == null,
                    "Saved plan survived a grid mismatch");
            helper.assertTrue(grid.getStackInSlot(0).isEmpty() && grid.getStackInSlot(9).is(Items.STONE)
                    && grid.getStackInSlot(9).getCount() == 4, "Stranded inputs did not reach the return slot");
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
        helper.succeed();
    }
}
