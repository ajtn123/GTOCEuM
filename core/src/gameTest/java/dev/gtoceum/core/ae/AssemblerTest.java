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

final class AssemblerTest {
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
