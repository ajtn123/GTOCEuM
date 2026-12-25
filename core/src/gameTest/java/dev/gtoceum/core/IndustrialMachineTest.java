// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import dev.gtoceum.core.common.data.machines.MultiBlockC;
import dev.gtoceum.core.common.data.machines.MultiBlockH;
import dev.gtoceum.core.common.data.machines.MultiBlockI;
import dev.gtoceum.core.common.machine.multiblock.electric.processing.IntegratedOreProcessor;
import dev.gtoceum.core.common.machine.generator.WindMillTurbineMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.LargeAlgaeFarm;
import dev.gtoceum.core.common.machine.multiblock.noenergy.AdvancedPrimitiveBlastFurnaceMachine;
import dev.gtoceum.core.common.machine.multiblock.noenergy.PrimitiveDistillationTowerMachine;
import dev.gtoceum.core.common.machine.multiblock.part.HugeBusPartMachine;
import dev.gtoceum.core.common.machine.multiblock.steam.LargeSteamCircuitAssemblerMachine;
import dev.gtoceum.core.common.machine.multiblock.steam.LargeSteamCracker;
import dev.gtoceum.core.common.machine.multiblock.steam.LargeSteamSolarBoilerMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

final class IndustrialMachineTest {
    static void check(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager().recipeMap();
        var ores = recipes.byType(GTORecipeTypes.INTEGRATED_ORE_PROCESSOR.get());
        for (int circuit = 1; circuit <= 8; circuit++) {
            String marker = "processor_" + circuit + "_";
            for (var prefix : new String[]{"/", "/raw_"})
                helper.assertTrue(ores.stream().anyMatch(r -> r.value().id.getPath().contains(prefix + marker)),
                        "Missing ore route " + prefix + marker);
        }
        var crackers = recipes.byType(GTORecipeTypes.STEAM_CRACKING_RECIPES.get());
        helper.assertTrue(crackers.size() >= 4, "Steam cracking feeds");
        var feed = crackers.iterator().next().value();
        helper.assertTrue(LargeSteamCracker.split(feed, 449, 0) == null, "Cold cracker must stop");
        var mild = RecipeHelper.getOutputFluids(LargeSteamCracker.split(feed, 450, 0));
        var severe = RecipeHelper.getOutputFluids(LargeSteamCracker.split(feed, 1200, 40));
        helper.assertTrue(mild.size() == 1 && mild.getFirst().getAmount() == 400 && severe.size() == 1 &&
                severe.getFirst().getAmount() == 950 && mild.getFirst().getFluid() != severe.getFirst().getFluid(),
                "Heat changes cracking severity and continuous operation raises yield");
        var circuit = GTRecipeBuilder.ofRaw().duration(20).outputItems(new ItemStack(Items.REDSTONE)).build();
        var pattern = new ItemStack(Items.REDSTONE, 16);
        var doubled = LargeSteamCircuitAssemblerMachine.prepare(circuit, pattern, true);
        helper.assertTrue(LargeSteamCircuitAssemblerMachine.prepare(circuit, pattern.copyWithCount(15), true) == null &&
                RecipeHelper.getOutputItems(doubled).getFirst().getCount() == 2 &&
                RecipeHelper.getOutputItems(circuit).getFirst().getCount() == 1, "Engraving and recipe isolation");
        helper.assertTrue(AdvancedPrimitiveBlastFurnaceMachine.durationFactor(2000) == 0.2 &&
                AdvancedPrimitiveBlastFurnaceMachine.parallelFactor(298) == 1 &&
                AdvancedPrimitiveBlastFurnaceMachine.parallelFactor(999) == 1 &&
                AdvancedPrimitiveBlastFurnaceMachine.parallelFactor(1000) == 2 &&
                AdvancedPrimitiveBlastFurnaceMachine.parallelFactor(2000) == 4 &&
                PrimitiveDistillationTowerMachine.durationFactor(298, 399, 0) == 0 &&
                PrimitiveDistillationTowerMachine.durationFactor(298, 800, 2000) == 0.5, "Thermal thresholds");
        helper.assertTrue(LargeAlgaeFarm.growth(0, 32, new int[3], 5, 5) == 0 &&
                LargeAlgaeFarm.growth(0, 32, new int[]{16, 0, 0}, 5, 5) > 0, "Light-dependent algae growth");

        var pos = new BlockPos(4, 4, 4);
        helper.setBlock(pos, GTOMachines.HUGE_ITEM_IMPORT_BUS.get().getBlock());
        var bus = (HugeBusPartMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        var inventory = bus.getInventory().storage;
        for (int slot = 0; slot < 9; slot++) inventory.insertItem(slot, new ItemStack(Items.STONE, 64), false);
        bus.balance();
        helper.assertTrue(bus.reserve() == 64 && !inventory.insertItem(8, new ItemStack(Items.DIRT), false).isEmpty(),
                "Reserve accepts one item identity");
        inventory.extractItem(0, 40, false);
        bus.balance();
        helper.assertTrue(bus.reserve() == 24 && inventory.getStackInSlot(0).getCount() == 64, "Refill conserves stock");

        var wind = new BlockPos(9, 5, 5);
        helper.setBlock(wind, GTOMachines.WIND_MILL_TURBINE[0].get().getBlock());
        var mill = (WindMillTurbineMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(wind));
        helper.assertTrue(mill.exchange(new ItemStack(GTOItems.WOOD_ROTOR.get())) && mill.clear(), "Install rotor");
        helper.assertTrue(mill.blades() == 0 && mill.turn() == 0, "Show a still wooden rotor");
        mill.spin(8);
        helper.assertTrue(mill.turn() > 0, "Show the wind turning it");
        helper.getLevel().setBlockAndUpdate(mill.getBlockPos().relative(mill.getFrontFacing().getOpposite()),
                Blocks.STONE.defaultBlockState());
        helper.assertTrue(!mill.clear(), "Blocked blades stop generation");

        var solar = MachinePortTest.form(helper, MultiBlockH.LARGE_STEAM_SOLAR_BOILER.get(), new BlockPos(16, 3, 8));
        helper.assertTrue(solar.isFormed(), "Solar boiler preview failed " + solar.getDefaultPatternState().getCache().size());
        helper.assertTrue(LargeSteamSolarBoilerMachine.cycle(0) == null &&
                RecipeHelper.getOutputFluids(LargeSteamSolarBoilerMachine.cycle(9)).getFirst().getAmount() == 2700,
                "Minimum solar collector and steam yield");
        helper.assertTrue(((LargeSteamSolarBoilerMachine) solar).getRecipeLogic().isKeepSubscribing(),
                "The solar boiler looks for the sun without a change in its hatches");
        var tower = MachinePortTest.form(helper, MultiBlockC.PRIMITIVE_DISTILLATION_TOWER.get(),
                new BlockPos(5, 2, 13));
        helper.assertTrue(tower.isFormed(), "Primitive tower forms with separate heat hatches");
        var cracker = MachinePortTest.form(helper, MultiBlockC.STEAM_CRACKER.get(),
                new BlockPos(14, 5, 17));
        helper.assertTrue(cracker.isFormed(), "Steam cracker forms with a thermal bath");
        var assembler = MachinePortTest.form(helper, MultiBlockA.LARGE_STEAM_CIRCUIT_ASSEMBLER.get(), new BlockPos(26, 3, 10));
        helper.assertTrue(assembler.isFormed(), "Circuit assembler preview");
        var furnace = (AdvancedPrimitiveBlastFurnaceMachine) MachinePortTest.form(helper,
                MultiBlockA.LEAP_FORWARD_ONE_BLAST_FURNACE.get(), new BlockPos(47, 3, 17));
        helper.assertTrue(furnace.isFormed() && furnace.getParallelLimit() == 4, "Two-layer primitive blast furnace");
        var processor = (IntegratedOreProcessor) MachinePortTest.form(helper,
                MultiBlockA.INTEGRATED_ORE_PROCESSOR.get(), new BlockPos(14, 4, 42));
        helper.assertTrue(processor.isFormed() && processor.threadLimit() == 1, "Base integrated processor");
        var farm = MachinePortTest.form(helper, MultiBlockI.LARGE_ALGAE_FARM.get(), new BlockPos(45, 5, 45));
        helper.assertTrue(farm.isFormed(), "Algae farm preview");
        helper.succeed();
    }
}
