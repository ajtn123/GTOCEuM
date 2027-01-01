// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTAEMachines;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.MEInputHatchPartMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.MEOutputBusPartMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.MEOutputHatchPartMachine;
import com.gregtechceu.gtceu.integration.ae2.slot.ExportOnlyAEFluidList;
import dev.gtoceum.core.api.recipe.DimensionRecords;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.MultiBlockD;
import dev.gtoceum.core.common.machine.multiblock.noenergy.HarmonyMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.UUID;

final class HarmonyBulkTest {
    static BlockState port(BlockState state) {
        var block = state.getBlock();
        if (PartAbility.EXPORT_ITEMS.isApplicable(block))
            return GTAEMachines.ITEM_EXPORT_BUS_ME.get().getBlock().defaultBlockState();
        if (PartAbility.IMPORT_FLUIDS.isApplicable(block))
            return GTAEMachines.FLUID_IMPORT_HATCH_ME.get().getBlock().defaultBlockState();
        if (PartAbility.EXPORT_FLUIDS.isApplicable(block))
            return GTAEMachines.FLUID_EXPORT_HATCH_ME.get().getBlock().defaultBlockState();
        return state;
    }

    private static <T> T part(HarmonyMachine eye, Class<T> type) {
        return eye.getParts().stream().filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }

    static void run(GameTestHelper helper) {
        var level = helper.getLevel();
        var eye = (HarmonyMachine) MachinePortTest.formExtended(helper, MultiBlockD.EYE_OF_HARMONY.get(),
                new BlockPos(26, 20, 6));
        var owner = UUID.randomUUID();
        eye.setOwnerUUID(owner);
        var tower = MachinePortTest.buildTower(level, helper.absolutePos(new BlockPos(4, 2, 6)), owner, true);
        var cost = HarmonyMachine.cost(1, 1);
        var rate = BigInteger.valueOf(tower.throughput());
        helper.assertTrue(eye.isFormed() && tower.isFormed() && tower.capacity().compareTo(cost) >= 0 &&
                rate.compareTo(cost) < 0 && rate.shiftLeft(1).compareTo(cost) >= 0,
                "Expected a two-tick storage array, capacity " + tower.capacity() + " rate " + rate);
        var node = MEGridFixture.power(level, tower);
        MEGridFixture.join(node, eye);
        var job = level.recipeAccess().recipeMap().byType(GTORecipeTypes.COSMOS_SIMULATION_RECIPES.get()).stream()
                .map(holder -> holder.value()).filter(recipe -> recipe.id.getPath().endsWith("/overworld"))
                .findFirst().orElseThrow();
        var input = eye.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .filter(p -> !(p instanceof MEOutputBusPartMachine)).map(ItemBusPartMachine.class::cast)
                .findFirst().orElseThrow().getInventory().storage;
        input.setStackInSlot(0, IntCircuitBehaviour.stack(1));
        input.setStackInSlot(1, DimensionRecords.stack(Level.OVERWORLD));
        var slots = ((ExportOnlyAEFluidList) part(eye, MEInputHatchPartMachine.class).tank).getInventory();
        var feeds = new GenericStack[] {
                new GenericStack(AEFluidKey.of(GTOMaterials.CosmicElement.getFluid(1)), 1_024_000),
                new GenericStack(AEFluidKey.of(GTMaterials.Hydrogen.getFluid(1)), HarmonyMachine.GAS),
                new GenericStack(AEFluidKey.of(GTMaterials.Helium.getFluid(1)), HarmonyMachine.GAS)
        };
        var expected = new HashMap<AEKey, Long>();
        class Benchmark {
            long nanos;
            void run(int batch) {
                tower.store(cost);
                for (int i = 0; i < feeds.length; i++) {
                    slots[i].setConfig(feeds[i]);
                    slots[i].setStock(feeds[i]);
                }
                var logic = eye.getRecipeLogic();
                helper.assertTrue(!logic.checkMatchedRecipeAvailable(job) && tower.stored().equals(cost.subtract(rate)),
                        "First transfer must use the physical rate, remaining " + tower.stored());
                helper.assertTrue(!logic.checkMatchedRecipeAvailable(job) && tower.stored().equals(cost.subtract(rate)),
                        "A second lookup cannot bypass the tick budget");
                for (int i = 0; i < feeds.length; i++)
                    helper.assertTrue(slots[i].getAmountAsLong(0) == feeds[i].amount(), "Premature gas debit " + i);
                helper.runAfterDelay(1, () -> {
                    helper.assertTrue((logic.isWorking() || logic.checkMatchedRecipeAvailable(job)) && tower.stored().signum() == 0,
                            "The next transfer must start the simulation exactly once");
                    for (int i = 0; i < feeds.length; i++)
                        helper.assertTrue(slots[i].getAmountAsLong(0) == 0, "Unpaid fluid " + i);
                    helper.assertTrue(!input.getStackInSlot(1).isEmpty(), "Consumed survey record");
                    long start = System.nanoTime();
                    for (var stack : RecipeHelper.getOutputItems(job)) expected.merge(AEItemKey.of(stack), (long) stack.getCount(), Long::sum);
                    for (var fluid : RecipeHelper.getOutputFluids(job)) expected.merge(AEFluidKey.of(fluid), (long) fluid.getAmount(), Long::sum);
                    // Advance the production logic for every tick. There is only enough gas for one run.
                    for (int tick = 0; tick < job.duration && logic.isWorking(); tick++) logic.serverTick();
                    helper.assertTrue(logic.isIdle(), "Simulation did not finish within the loaded duration");
                    nanos += System.nanoTime() - start;
                    var actual = new HashMap<AEKey, Long>();
                    part(eye, MEOutputBusPartMachine.class).storageIterator().forEachRemaining(e -> actual.put(e.getKey(), e.getLongValue()));
                    part(eye, MEOutputHatchPartMachine.class).storageIterator().forEachRemaining(e -> actual.put(e.getKey(), e.getLongValue()));
                    helper.assertTrue(!expected.isEmpty() && expected.equals(actual), "Bulk yield " + actual + " expected " + expected);
                    if (batch < 8) helper.runAfterDelay(1, () -> run(batch + 1));
                    else {
                        GtoceumCore.LOGGER.info("Harmony bulk passed {} batches of {} ticks, {} EU, {} mB per gas, {} ms logic",
                                batch, job.duration, cost.multiply(BigInteger.valueOf(batch)),
                                (long) HarmonyMachine.GAS * batch, nanos / 1_000_000);
                        helper.succeed();
                    }
                });
            }
        }
        new Benchmark().run(1);
    }
}
