// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import dev.gtoceum.core.common.data.GTOMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.cover.filter.SimpleItemFilter;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.item.GTDataComponents;
import dev.gtoceum.core.common.machine.multiblock.electric.miner.SingleDigitalMiner;

@EventBusSubscriber(modid = GtoceumCore.ID)
public final class DigitalBatchTest {
    @SubscribeEvent public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests ->
                tests.register(GtoceumCore.id("gto_digital_batch"), DigitalBatchTest::check));
    }

    private static void check(GameTestHelper helper) {
        var pos = new BlockPos(8, 8, 8);
        helper.setBlock(pos, GTOMachines.DIGITAL_MINER[GTValues.HV].get().getBlock());
        var miner = (SingleDigitalMiner) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        var first = pos.offset(-3, -1, -3);
        helper.setBlock(first, Blocks.IRON_ORE);
        for (int i = 1; i < 7; i++) helper.setBlock(first.east(i), Blocks.COAL_ORE);
        var filter = GTItems.ITEM_FILTER.asStack();
        filter.set(GTDataComponents.SIMPLE_ITEM_FILTER.value(), SimpleItemFilter.forItems(true,
                Blocks.COAL_ORE.asItem().getDefaultInstance()));
        var logic = miner.getRecipeLogic();
        logic.setCurrentRadius(3);
        miner.miningFilter(filter);
        helper.assertTrue(!miner.acceptsOre(Blocks.IRON_ORE.asItem().getDefaultInstance()) &&
                miner.acceptsOre(Blocks.COAL_ORE.asItem().getDefaultInstance()), "Configured ore filter");
        helper.assertTrue(miner.batchSize() == 4 && logic.getActiveSpeed() == 20, "HV rate");
        miner.energyContainer.changeEnergy(8192);
        logic.resetArea(true);
        // The scanner throttles its queue under server load. Count the accepted positions in its first scan.
        var origin = helper.absolutePos(first);
        int scanned = logic.getY() == origin.getY() && logic.getZ() == origin.getZ()
                ? Math.min(6, logic.getX() - origin.getX() - 1) : 6;
        helper.assertTrue(scanned > 0, "Miner scanned at least one matching ore");
        miner.setWorkingEnabled(true);
        var pumpPos = pos.east(6);
        helper.setBlock(pumpPos, GTOMachines.DIGITAL_MINER[GTValues.HV].get().getBlock());
        var pump = (SingleDigitalMiner) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pumpPos));
        var source = pumpPos.offset(-1, -1, -1);
        helper.setBlock(source, Blocks.WATER);
        helper.assertTrue(!pump.acceptsFluid(Blocks.WATER.defaultBlockState()), "Ignore sources by default");
        var water = new com.gregtechceu.gtceu.api.cover.filter.SimpleFluidFilter();
        water.getMatches()[0] = new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000);
        var fluidFilter = GTItems.FLUID_FILTER.asStack();
        fluidFilter.set(GTDataComponents.SIMPLE_FLUID_FILTER.value(), water);
        pump.configureFluid(SingleDigitalMiner.HARVEST, fluidFilter);
        helper.assertTrue(pump.acceptsFluid(Blocks.WATER.defaultBlockState()) &&
                !pump.acceptsFluid(Blocks.LAVA.defaultBlockState()), "Select water without draining lava");
        pump.getRecipeLogic().setCurrentRadius(1);
        pump.getRecipeLogic().resetArea(true);
        pump.energyContainer.changeEnergy(8192);
        pump.setWorkingEnabled(true);
        // The pump and miner have independent tick offsets. Observe the first batch before waiting for the pump.
        helper.startSequence().thenWaitUntil(() ->
                helper.assertTrue(!helper.getBlockState(first.east()).is(Blocks.COAL_ORE), "First mining cycle"))
                .thenExecute(() -> {
                    int expected = Math.min(4, scanned);
                    for (int i = 1; i <= 6; i++) {
                        helper.assertTrue(helper.getBlockState(first.east(i)).is(Blocks.COAL_ORE) == (i > expected),
                                "HV cycle should mine " + expected + " of " + scanned + " queued positions, index " + i);
                    }
                }).thenWaitUntil(() -> {
            helper.assertTrue(pump.harvested().getFluidInTank(0).getAmount() == 1000 &&
                    !helper.getBlockState(source).getFluidState().isSource(), "Collect exactly one fluid source");
            helper.assertTrue(helper.getBlockState(first).is(Blocks.IRON_ORE), "Filtered ore untouched");
        }).thenSucceed();
    }
}
