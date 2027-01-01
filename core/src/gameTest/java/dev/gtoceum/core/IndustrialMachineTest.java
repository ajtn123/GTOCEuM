// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.transfer.resource.FluidHandlerResourceHandler;
import com.gregtechceu.gtceu.api.recipe.RecipeCondition;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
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
import dev.gtoceum.core.common.machine.multiblock.part.HeatHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.HugeBusPartMachine;
import dev.gtoceum.core.common.machine.multiblock.steam.LargeSteamCircuitAssemblerMachine;
import dev.gtoceum.core.common.machine.multiblock.steam.LargeSteamCracker;
import dev.gtoceum.core.common.machine.multiblock.steam.LargeSteamSolarBoilerMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

import java.util.Comparator;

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
        var mixed = RecipeHelper.getOutputFluids(LargeSteamCracker.split(feed, 835, 0));
        helper.assertTrue(mixed.size() == 2 && mixed.getFirst().is(severe.getFirst().getFluid()) &&
                mixed.getFirst().getAmount() == 205 && mixed.getLast().is(mild.getFirst().getFluid()) &&
                mixed.getLast().getAmount() == 195, "An 835 K split must preserve all 205 severe and 195 light mB");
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
        var tower = (PrimitiveDistillationTowerMachine) MachinePortTest.form(helper,
                MultiBlockC.PRIMITIVE_DISTILLATION_TOWER.get(), new BlockPos(5, 2, 13));
        helper.assertTrue(tower.isFormed(), "Primitive tower forms with separate heat hatches");
        var cracker = (LargeSteamCracker) MachinePortTest.form(helper, MultiBlockC.STEAM_CRACKER.get(),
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
        helper.runAfterDelay(3, () -> {
            SteamCrackerTest.check(helper, cracker);
            checkThermalBaths(helper, tower);
        });
    }

    private static void checkThermalBaths(GameTestHelper helper, PrimitiveDistillationTowerMachine tower) {
        var contacts = tower.getParts().stream().filter(HeatHatchPartMachine.class::isInstance)
                .map(HeatHatchPartMachine.class::cast).sorted(Comparator.comparingInt(p -> p.getBlockPos().getY())).toList();
        var feed = tower.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(p -> p.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().tank;
        var outlet = FluidHandlerResourceHandler.of(tower.getFirstValid());
        helper.assertTrue(contacts.size() == 2 && outlet != null, "Thermal tower needs two baths and a usable outlet");
        var hot = contacts.getFirst().tank;
        var cold = contacts.getLast().tank;
        var logic = tower.getRecipeLogic();
        feed.setFluidInTank(0, GTMaterials.Water.getFluid(576));
        cold.setFluidInTank(0, GTMaterials.Nitrogen.getFluid(1000));
        hot.setFluidInTank(0, GTMaterials.Lava.getFluid(999));
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isIdle() && feed.getFluidInTank(0).getAmount() == 576 &&
                        Component.translatable("gregtech_chemistry.thermal_tower.baths").equals(logic.getBestFailureReason()),
                "An underfilled reboiler must preserve the feed and show bath limits, got " + logic.getBestFailureReason());
        hot.setFluidInTank(0, GTMaterials.Lava.getFluid(1000));
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isWorking() && feed.getFluidInTank(0).isEmpty() && logic.getMaxProgress() > 5 &&
                logic.getLastRecipe().id.getPath().endsWith("distill_water_large") &&
                logic.getLastRecipe().getInputEUt().getTotalEU() == 0, "Distill one water charge with heat alone");
        var paid = logic.getLastRecipe();
        var registry = helper.getLevel().registryAccess();
        var condition = RecipeCondition.deserialize(registry, paid.conditions.getLast().serialize(registry));
        int duration = logic.getMaxProgress();
        for (int i = 0; i < 4; i++) logic.serverTick();
        for (var bath : contacts) {
            var full = bath.tank.getFluidInTank(0).copy();
            bath.tank.setFluidInTank(0, full.copyWithAmount(999));
            for (int i = 0; i < 3; i++) logic.serverTick();
            helper.assertTrue(logic.isWaiting() && logic.getProgress() == 4 && logic.getLastRecipe() == paid &&
                    !condition.check(paid, logic) && outlet.getAmountAsLong(0) == 0,
                    "Losing either contact must hold the same paid batch without early output");
            bath.tank.setFluidInTank(0, full);
        }
        var pos = contacts.getFirst().getBlockPos();
        var state = helper.getLevel().getBlockState(pos);
        tower.invalidateStructure();
        helper.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        helper.assertTrue(!tower.isFormed() && logic.isWaiting() && logic.getProgress() == 4,
                "Retain the 576 mB charge while replacing the reboiler");
        helper.getLevel().setBlockAndUpdate(pos, state);
        tower.checkAndFormStructure();
        helper.assertTrue(tower.isFormed(), "Restore the reboiler");
        hot = ((HeatHatchPartMachine) MetaMachine.getMachine(helper.getLevel(), pos)).tank;
        hot.setFluidInTank(0, GTMaterials.Nitrogen.getFluid(1000));
        logic.serverTick();
        helper.assertTrue(logic.isWaiting() && logic.getProgress() == 4, "A full but cold reboiler cannot resume");
        hot.setFluidInTank(0, GTMaterials.Lava.getFluid(1000));
        helper.assertTrue(condition.check(paid, logic), "A saved thermal condition must see restored heat");
        for (int i = 4; i < duration - 1; i++) logic.serverTick();
        helper.assertTrue(logic.isWorking() && logic.getProgress() == duration - 1 && outlet.getAmountAsLong(0) == 0,
                "The original batch must complete every remaining tick");
        logic.serverTick();
        logic.serverTick();
        var product = FluidUtil.getStack(outlet, 0);
        helper.assertTrue(logic.isIdle() && product.is(GTMaterials.DistilledWater.getFluid()) && product.getAmount() == 520,
                "Restored heat delivers one 520 mB distillate from the original 576 mB charge");
        checkDistillationCuts(helper, tower, feed);
        helper.succeed();
    }

    /** Blocking or removing a single outlet must hold every other cut at its own floor. */
    private static void checkDistillationCuts(GameTestHelper helper, PrimitiveDistillationTowerMachine tower,
                                               NotifiableFluidTank feed) {
        var level = helper.getLevel();
        var logic = tower.getRecipeLogic();
        var bottom = tower.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(p -> p.tank == tower.getFirstValid())
                .findFirst().orElseThrow();
        var first = bottom.tank;
        first.setFluidInTank(0, FluidStack.EMPTY);
        var second = tower.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(p -> p.tank.getHandlerIO() == IO.OUT)
                .map(FluidHatchPartMachine::getBlockPos).filter(p -> p.getY() == bottom.getBlockPos().getY() + 1)
                .findFirst().orElse(bottom.getBlockPos().above());
        var hatch = bottom.getBlockState();
        tower.invalidateStructure();
        level.setBlockAndUpdate(second, GTBlocks.STEEL_HULL.get().defaultBlockState());
        tower.checkAndFormStructure();
        helper.assertTrue(tower.isFormed(), "A short collection column still accepts single-cut recipes");
        feed.setFluidInTank(0, GTMaterials.Acetone.getFluid(1000));
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isIdle() && feed.getFluidInTank(0).getAmount() == 1000,
                "Do not take acetone without an outlet for methane");
        tower.invalidateStructure();
        level.setBlockAndUpdate(second, hatch);
        tower.checkAndFormStructure();
        logic.findAndHandleRecipe();
        helper.assertTrue(tower.isFormed() && logic.isWorking() && feed.getFluidInTank(0).isEmpty() &&
                        logic.getLastRecipe().id.getPath().endsWith("distill_acetone"), "Admit both cuts together");
        int duration = logic.getMaxProgress();
        for (int tick = 0; tick < duration - 1; tick++) logic.serverTick();
        tower.invalidateStructure();
        level.setBlockAndUpdate(second, GTBlocks.STEEL_HULL.get().defaultBlockState());
        tower.checkAndFormStructure();
        logic.serverTick();
        helper.assertTrue(tower.isFormed() && logic.isWaiting() && logic.getProgress() == duration &&
                        first.getFluidInTank(0).isEmpty(), "A missing methane outlet cannot silently discard the second cut");
        tower.invalidateStructure();
        level.setBlockAndUpdate(second, hatch);
        tower.checkAndFormStructure();
        var upper = ((FluidHatchPartMachine) MetaMachine.getMachine(level, second)).tank;
        upper.setFluidInTank(0, GTMaterials.Water.getFluid(1));
        var saved = logic.getSyncDataHolder().serializeNBT(level.registryAccess());
        logic.resetRecipeLogic();
        logic.getSyncDataHolder().deserializeNBT(level.registryAccess(), saved);
        logic.serverTick();
        helper.assertTrue(logic.isWaiting() && logic.getProgress() == duration && first.getFluidInTank(0).isEmpty() &&
                        upper.getFluidInTank(0).is(GTMaterials.Water.getFluid()),
                "A blocked upper hatch must hold both saved fractions");
        upper.setFluidInTank(0, FluidStack.EMPTY);
        logic.serverTick();
        logic.serverTick();
        helper.assertTrue(logic.isIdle() && first.getFluidInTank(0).is(GTMaterials.Ethenone.getFluid()) &&
                        first.getFluidInTank(0).getAmount() == 1000 && upper.getFluidInTank(0).is(GTMaterials.Methane.getFluid()) &&
                        upper.getFluidInTank(0).getAmount() == 1000,
                "Release exactly 1,000 mB each of ethenone and methane on the right floors");
    }
}
