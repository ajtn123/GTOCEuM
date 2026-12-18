// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.HashSet;
import java.util.List;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;

/** Populate every hatch slot with an overlapping query and retain the same hatch through /reload. */
public final class PatternLoadTest {
    private PatternLoadTest() {}

    public static Runnable beforeReload(GameTestHelper h) {
        var pos = new BlockPos(3, 3, 3);
        h.setBlock(pos, BuiltInRegistries.BLOCK.getOptional(CoreAE.id("me_wildcard_pattern_buffer_v2")).orElseThrow());
        h.setBlock(pos.east(2), MultiBlockA.INTEGRATED_ASSEMBLER.get().getBlock());
        var hatch = (PatternHatches.Buffer) h.getLevel().getBlockEntity(h.absolutePos(pos));
        var machine = (MultiblockControllerMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(pos.east(2)));
        hatch.addedToController(machine, MultiblockControllerMachine.DEFAULT_STRUCTURE);
        var wildcard = List.of(new GenericStack(AEItemKey.of(CoreAE.WILDCARD.get()), 1));
        var template = PatternDetailsHelper.encodeProcessingPattern(wildcard, wildcard);
        var slots = hatch.getPatternInventory();
        for (int i = 0; i < slots.getSlots(); i++) {
            slots.setStackInSlot(i, template.copy());
            hatch.onPatternChange(i);
        }
        var before = hatch.getAvailablePatterns();
        h.assertTrue(before.size() > 500 && before.size() == new HashSet<>(before).size(),
                "Unexpected wildcard expansion " + before.size());
        for (int i = 0; i < 100; i++)
            h.assertTrue(before == hatch.getAvailablePatterns(), "Unchanged pattern list rebuilt on read");
        var unique = new HashSet<IPatternDetails>(before);
        return () -> {
            var after = hatch.getAvailablePatterns();
            h.assertFalse(after == before, "Wildcard reload did not rebuild the advertised list");
            var reloaded = new HashSet<>(after);
            h.assertValueEqual(after.size(), reloaded.size(), "Wildcard reload contains no duplicate patterns");
            if (!unique.equals(reloaded)) {
                var missing = unique.stream().filter(pattern -> !reloaded.contains(pattern)).findFirst();
                var added = reloaded.stream().filter(pattern -> !unique.contains(pattern)).findFirst();
                h.fail("Wildcard reload changed recipes: missing " + missing.map(PatternLoadTest::describe).orElse("none")
                        + "; added " + added.map(PatternLoadTest::describe).orElse("none"));
            }
            for (int i = 1; i < slots.getSlots(); i++) {
                slots.setStackInSlot(i, net.minecraft.world.item.ItemStack.EMPTY);
                hatch.onPatternChange(i);
            }
            h.assertTrue(unique.equals(new HashSet<>(hatch.getAvailablePatterns())),
                    "Removing a duplicate template removed recipes still covered by another slot");
            slots.setStackInSlot(0, net.minecraft.world.item.ItemStack.EMPTY);
            hatch.onPatternChange(0);
            h.assertTrue(hatch.getAvailablePatterns().isEmpty(), "Last template left cached patterns behind");
            GtoceumCore.LOGGER.info("Wildcard reload passed: {} overlapping slots, {} unique patterns",
                    slots.getSlots(), unique.size());
        };
    }

    private static String describe(IPatternDetails pattern) {
        if (pattern instanceof appeng.crafting.pattern.AEProcessingPattern processing) {
            return processing.getSparseInputs() + " -> " + processing.getSparseOutputs();
        }
        return pattern.getDefinition().toString();
    }
}
