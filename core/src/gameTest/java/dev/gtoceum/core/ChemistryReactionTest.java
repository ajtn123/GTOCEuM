// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.chemistry.Chemistry;
import cc.aoii.chemistry.machine.LargeReactorMachine;
import cc.aoii.chemistry.machine.ProcessMachines;
import cc.aoii.chemistry.machine.ReactorLogic;
import cc.aoii.chemistry.machine.VesselMachine;
import cc.aoii.chemistry.material.IndustrialGases;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import dev.gtoceum.core.common.data.GTOMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** Check the final recipe map, reversible reaction, recovery loop and single-block compression. */
final class ChemistryReactionTest {
    private ChemistryReactionTest() {}

    static void check(GameTestHelper h) {
        ChemistryCatalogTest.check(h);
        var low = new BlockPos(2, 2, 2);
        var medium = new BlockPos(5, 2, 2);
        h.setBlock(low, ProcessMachines.RETORTS[GTValues.LV].get().getBlock());
        h.setBlock(medium, ProcessMachines.RETORTS[GTValues.MV].get().getBlock());
        var boiler = new BlockPos(2, 2, 5);
        var filter = new BlockPos(5, 2, 5);
        var centrifuge = new BlockPos(3, 4, 4);
        var electrolyzer = new BlockPos(1, 4, 4);
        h.setBlock(boiler, ProcessMachines.EVAPORATORS[GTValues.LV].get().getBlock());
        h.setBlock(filter, ProcessMachines.FILTER_PRESSES[GTValues.LV].get().getBlock());
        h.setBlock(centrifuge, GTMachines.CENTRIFUGE[GTValues.MV].get().getBlock());
        h.setBlock(electrolyzer, GTMachines.ELECTROLYZER[GTValues.LV].get().getBlock());
        var nitrogen = new BlockPos(1, 4, 2);
        var oxygen = new BlockPos(5, 4, 2);
        var hydrogen = new BlockPos(2, 4, 5);
        h.setBlock(nitrogen, ProcessMachines.COMPACT_GAS_COMPRESSORS[GTValues.LV].get().getBlock());
        h.setBlock(oxygen, ProcessMachines.COMPACT_GAS_COMPRESSORS[GTValues.MV].get().getBlock());
        h.setBlock(hydrogen, ProcessMachines.COMPACT_GAS_COMPRESSORS[GTValues.HV].get().getBlock());
        var ordinary = new BlockPos(5, 4, 5);
        var primitive = new BlockPos(3, 2, 3);
        var large = new BlockPos(3, 4, 1);
        h.setBlock(ordinary, GTMachines.CHEMICAL_REACTOR[GTValues.LV].get().getBlock());
        h.setBlock(primitive, GTOMachines.ULV_CHEMICAL_REACTOR[0].get().getBlock());
        h.setBlock(large, GTMultiMachines.LARGE_CHEMICAL_REACTOR.get().getBlock());
        var cancelled = ChemistryOrderTest.place(h, new BlockPos(1, 2, 3));
        var missing = ChemistryOrderTest.place(h, new BlockPos(4, 2, 3));
        h.runAfterDelay(2, () -> {
            ChemistryOrderTest.cancel(h, cancelled);
            ChemistryOrderTest.missing(h, missing);
            var small = (SimpleTieredMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(primitive));
            var multi = (WorkableElectricMultiblockMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(large));
            h.assertTrue(small.getRecipeLogic() instanceof ReactorLogic && multi instanceof LargeReactorMachine
                            && multi.getRecipeLogic() instanceof ReactorLogic,
                    "Both Core's ULV and GT's large reactor must install Chemistry controls");
            reactor(h, (SimpleTieredMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(ordinary)), small);
            var lv = (VesselMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(low));
            var mv = (VesselMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(medium));
            roundTrip(h, lv);
            bicarbonate(h, lv, mv);
            crystals(h, (VesselMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(boiler)),
                    (SimpleTieredMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(filter)));
            sludge(h, (SimpleTieredMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(centrifuge)));
            decomposeSalt(h, (SimpleTieredMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(electrolyzer)));
            compress(h, nitrogen, GTMaterials.Nitrogen.getFluid(250), IndustrialGases.HighPressureNitrogen.getFluid(250),
                    GTMaterials.Oxygen.getFluid(250));
            compress(h, oxygen, GTMaterials.Oxygen.getFluid(250), IndustrialGases.HighPressureOxygen.getFluid(250),
                    GTMaterials.Hydrogen.getFluid(250));
            compress(h, hydrogen, GTMaterials.Hydrogen.getFluid(250), IndustrialGases.HighPressureHydrogen.getFluid(250),
                    GTMaterials.Steam.getFluid(1000));
            LargeReactorTest.check(h, (LargeReactorMachine) multi);
            h.succeed();
        });
    }

    private static void reactor(GameTestHelper h, SimpleTieredMachine machine, SimpleTieredMachine primitive) {
        var control = (ReactorLogic) machine.getRecipeLogic();
        machine.importItems.setStackInSlot(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Calcite, 10));
        machine.importItems.setStackInSlot(1, IntCircuitBehaviour.stack(1));
        charge(machine);
        control.setTargets(500, 100);
        control.findAndHandleRecipe();
        h.assertTrue(control.isIdle() && control.getBestFailureReason() != null
                        && machine.importItems.getStackInSlot(0).getCount() == 10,
                "An ordinary reactor must leave an invalid charge untouched");

        control.setRecipeLocked(true);
        control.setTargets(1050, 200);
        control.findAndHandleRecipe();
        var lock = control.getLockedRecipe();
        h.assertTrue(control.isWorking() && lock != null && !lock.data.contains("vessel_kelvin")
                        && control.preview(lock).cost().ticks() == 300 && control.preview(lock).cost().euPerTick() == 15,
                "Lock the original recipe and prepare a slower, lower-power charge");
        var ulv = (ReactorLogic) primitive.getRecipeLogic();
        ulv.setTargets(1050, 200);
        h.assertTrue(ulv.prepareRecipe(lock) == null, "Tuning must still require the nominal voltage tier");

        control.serverTick();
        control.setTargets(500, 600);
        var lookup = h.getLevel().registryAccess();
        var saved = control.getSyncDataHolder().serializeNBT(lookup);
        control.resetRecipeLogic();
        control.setTargets(0, 0);
        control.getSyncDataHolder().deserializeNBT(lookup, saved);
        h.assertTrue(control.kelvin() == 500 && control.kpa() == 600 && control.getProgress() == 1
                        && control.getLastRecipe().data.getIntOr("vessel_kelvin", 0) == 1050
                        && control.getLastRecipe().data.getIntOr("vessel_kpa", 0) == 200,
                "The next targets and paid conditions survive separately");
        finish(h, machine);
        control.findAndHandleRecipe();
        h.assertTrue(control.isIdle() && machine.importItems.getStackInSlot(0).getCount() == 5
                        && machine.exportFluids.getFluidInTank(0).getAmount() == 1000,
                "Changing the next settings must only hold the second charge");
        control.setTargets(0, 0);
        charge(machine);
        control.findAndHandleRecipe();
        h.assertTrue(control.isWorking() && control.getLastRecipe().data.getIntOr("vessel_kelvin", 0) == 1600
                        && control.getLastRecipe().data.getIntOr("vessel_kpa", 0) == 100
                        && control.getLockedRecipe().id.equals(lock.id),
                "Automatic setup must restore nominal conditions without changing the lock");
        finish(h, machine);
        h.assertTrue(machine.importItems.getStackInSlot(0).isEmpty()
                        && machine.exportItems.getStackInSlot(0).getCount() == 4
                        && machine.exportFluids.getFluidInTank(0).getAmount() == 2000,
                "Both charges must yield the same amounts at different settings");
    }

    private static void roundTrip(GameTestHelper h, VesselMachine machine) {
        var logic = machine.getRecipeLogic();
        machine.setKelvin(500);
        machine.importItems.setStackInSlot(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Calcite, 10));
        charge(machine);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isIdle() && logic.lastFailedMatches == null && logic.getBestFailureReason() != null
                        && machine.importItems.getStackInSlot(0).getCount() == 10,
                "Cold calcite must wait for a control change without consuming dust or polling");

        logic.setRecipeLocked(true);
        machine.setKelvin(1300);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking() && logic.getLockedRecipe() != null, "Start and lock calcination");
        h.assertTrue(!logic.getLockedRecipe().data.contains("vessel_kelvin"), "Keep the shared template clean");
        machine.setKelvin(500);
        machine.setKpa(250);
        pauseAndRestore(h, machine);
        finish(h, machine);
        var oxide = machine.exportItems.getStackInSlot(0).copy();
        var gas = machine.exportFluids.getFluidInTank(0).copy();
        h.assertTrue(oxide.is(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Quicklime).getItem())
                        && oxide.getCount() == 2 && gas.getFluid() == GTMaterials.CarbonDioxide.getFluid(1000).getFluid()
                        && gas.getAmount() == 1000 && machine.importItems.getStackInSlot(0).getCount() == 5,
                "Finish just the paid batch at its original settings");
        machine.exportItems.setStackInSlot(0, ItemStack.EMPTY);
        machine.exportFluids.setFluidInTank(0, FluidStack.EMPTY);
        machine.importItems.setStackInSlot(0, oxide);
        machine.importFluids.setFluidInTank(0, gas);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isIdle(), "A forward lock must never select carbonation");
        logic.setRecipeLocked(false);
        charge(machine);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking(), "Carbonate using the captured oxide and CO2");
        finish(h, machine);
        var product = machine.exportItems.getStackInSlot(0);
        h.assertTrue(product.is(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Calcite).getItem())
                        && product.getCount() == 5 && machine.importItems.getStackInSlot(0).isEmpty()
                        && machine.importFluids.getFluidInTank(0).isEmpty()
                        && machine.exportFluids.getFluidInTank(0).isEmpty(),
                "Recover exactly the original five dust and consume all gas");
        machine.exportItems.setStackInSlot(0, ItemStack.EMPTY);
    }

    private static void pauseAndRestore(GameTestHelper h, VesselMachine machine) {
        var logic = machine.getRecipeLogic();
        for (int i = 0; i < 4; i++) logic.serverTick();
        int paidTicks = logic.getProgress();
        machine.energyContainer.setEnergyStored(0);
        logic.serverTick();
        h.assertTrue(paidTicks > 1 && logic.isWaiting() && logic.getProgress() == paidTicks,
                "A power loss must preserve all completed ticks");
        var lookup = h.getLevel().registryAccess();
        var saved = logic.getSyncDataHolder().serializeNBT(lookup);
        logic.resetRecipeLogic();
        logic.getSyncDataHolder().deserializeNBT(lookup, saved);
        h.assertTrue(logic.isWaiting() && logic.getProgress() == paidTicks && logic.getLastRecipe() != null
                        && logic.getLastRecipe().data.getIntOr("vessel_kelvin", 0) == 1300
                        && logic.getLastRecipe().data.getIntOr("vessel_kpa", 0) == 100
                        && machine.kelvin() == 500 && machine.kpa() == 250,
                "Restore the admitted conditions separately from the next batch");
    }

    private static void bicarbonate(GameTestHelper h, VesselMachine lv, VesselMachine mv) {
        for (var machine : new VesselMachine[] { lv, mv }) {
            machine.setKelvin(400);
            machine.setKpa(200);
            machine.importItems.setStackInSlot(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.SodiumBicarbonate, 12));
            charge(machine);
            machine.getRecipeLogic().findAndHandleRecipe();
        }
        h.assertTrue(lv.getRecipeLogic().isIdle() && lv.importItems.getStackInSlot(0).getCount() == 12,
                "The slowest setting must preserve the MV gate");
        h.assertTrue(mv.getRecipeLogic().isWorking(), "Start bicarbonate decomposition on MV");
        finish(h, mv);
        var soda = mv.exportItems.getStackInSlot(0);
        var first = mv.exportFluids.getFluidInTank(0);
        var second = mv.exportFluids.getFluidInTank(1);
        var water = GTMaterials.Water.getFluid(1000).getFluid();
        var gas = GTMaterials.CarbonDioxide.getFluid(1000).getFluid();
        h.assertTrue(soda.is(ChemicalHelper.get(TagPrefix.dust, GTMaterials.SodaAsh).getItem()) && soda.getCount() == 6
                        && first.getAmount() == 1000 && second.getAmount() == 1000
                        && ((first.getFluid() == water && second.getFluid() == gas)
                        || (first.getFluid() == gas && second.getFluid() == water)),
                "Collect the soda ash, CO2 and water in separate outputs");
    }

    private static void crystals(GameTestHelper h, VesselMachine evaporator, SimpleTieredMachine press) {
        var logic = evaporator.getRecipeLogic();
        var inlet = evaporator.importFluids;
        var outlet = evaporator.exportFluids;
        var brine = GTMaterials.SaltWater.getFluid(2000);
        var water = GTMaterials.DistilledWater.getFluid(1000);
        var slurry = GTRegistries.MATERIALS.getValue(Chemistry.id("salt_crystal_slurry")).getFluid(1000);
        inlet.setFluidInTank(0, brine.copy());
        evaporator.setKelvin(350);
        evaporator.setKpa(1);
        charge(evaporator);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isIdle() && logic.lastFailedMatches == null && evaporator.kpa() == 60
                        && inlet.getFluidInTank(0).getAmount() == 2000,
                "A cold evaporator must wait and clamp pressure to its LV rating");
        evaporator.setKelvin(390);
        evaporator.setKpa(100);
        outlet.setFluidInTank(1, GTMaterials.Water.getFluid(1000));
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isIdle() && inlet.getFluidInTank(0).getAmount() == 2000,
                "Evaporation needs room for both the slurry and the condensate");
        outlet.setFluidInTank(1, FluidStack.EMPTY);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking(), "Start evaporation at 390 K and 100 kPa");
        evaporator.setKelvin(350);
        outlet.setFluidInTank(1, GTMaterials.Water.getFluid(1000));
        waitForOutlet(h, evaporator);
        h.assertTrue(outlet.getFluidInTank(0).isEmpty() && inlet.getFluidInTank(0).isEmpty(),
                "Do not spill the first fraction or refund the brine while the second tank is blocked");
        releaseOutlet(h, evaporator, 1, GTMaterials.Water.getFluid(1000));
        int tank = outlet.getFluidInTank(0).getFluid() == slurry.getFluid() ? 0 : 1;
        var suspended = outlet.getFluidInTank(tank).copy();
        var condensate = outlet.getFluidInTank(1 - tank);
        h.assertTrue(suspended.getFluid() == slurry.getFluid() && suspended.getAmount() == 1000
                        && condensate.getFluid() == water.getFluid() && condensate.getAmount() == 1000
                        && inlet.getFluidInTank(0).isEmpty(),
                "Keep one bucket of crystals in suspension and collect one bucket of clean water");
        outlet.setFluidInTank(tank, FluidStack.EMPTY);
        press.importFluids.setFluidInTank(0, suspended);
        charge(press);
        press.getRecipeLogic().findAndHandleRecipe();
        h.assertTrue(press.getRecipeLogic().isWorking(), "Press the actual evaporator output");
        press.exportFluids.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
        waitForOutlet(h, press);
        h.assertTrue(press.exportItems.getStackInSlot(0).isEmpty() && press.importFluids.getFluidInTank(0).isEmpty(),
                "Hold the salt with the filtrate after consumption of the slurry");
        releaseOutlet(h, press, 0, GTMaterials.Water.getFluid(1000));
        var salt = press.exportItems.getStackInSlot(0);
        var returned = press.exportFluids.getFluidInTank(0);
        h.assertTrue(salt.is(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Salt).getItem()) && salt.getCount() == 2
                        && returned.getFluid() == brine.getFluid() && returned.getAmount() == 1000
                        && press.importFluids.getFluidInTank(0).isEmpty(),
                "Recover two salt dust and exactly one reusable bucket of salt water");
    }

    private static void sludge(GameTestHelper h, SimpleTieredMachine centrifuge) {
        var logic = centrifuge.getRecipeLogic();
        centrifuge.importFluids.setFluidInTank(0, GTMaterials.DecalcifiedBauxiteSludge.getFluid(250));
        charge(centrifuge);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking() && centrifuge.importFluids.getFluidInTank(0).isEmpty(),
                "Consume one MV bauxite sludge charge");
        var blocker = GTMaterials.DistilledWater.getFluid(1000);
        blockFluidOutlets(h, centrifuge, blocker);
        h.assertTrue(logic.getChanceCaches().values().stream().allMatch(cache -> cache == null || cache.isEmpty()),
                "Waiting for water storage must not advance the byproduct rolls");
        releaseOutlet(h, centrifuge, 0, blocker);
        var water = centrifuge.exportFluids.getFluidInTank(0);
        var slots = centrifuge.exportItems;
        int rutile = 0;
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            var stack = slots.getStackInSlot(slot);
            if (stack.is(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Rutile).getItem())) rutile += stack.getCount();
        }
        h.assertTrue(rutile == 2 && water.getFluid() == GTMaterials.Water.getFluid(250).getFluid()
                        && water.getAmount() == 250 && centrifuge.importFluids.getFluidInTank(0).isEmpty(),
                "Deliver a single charge of rutile and water after restoring the secondary outlet");
    }

    private static void decomposeSalt(GameTestHelper h, SimpleTieredMachine electrolyzer) {
        var logic = electrolyzer.getRecipeLogic();
        electrolyzer.importItems.setStackInSlot(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Salt, 2));
        charge(electrolyzer);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking() && electrolyzer.importItems.getStackInSlot(0).isEmpty()
                        && logic.getLastRecipe().id.toString().equals("gtceu:electrolyzer/decomposition_electrolyzing_salt"),
                "Consume two salt dust in the generated LV electrolysis recipe");
        var blocker = GTMaterials.Water.getFluid(1000);
        blockFluidOutlets(h, electrolyzer, blocker);
        releaseOutlet(h, electrolyzer, 0, blocker);
        var sodium = electrolyzer.exportItems.getStackInSlot(0);
        var chlorine = electrolyzer.exportFluids.getFluidInTank(0);
        h.assertTrue(sodium.is(ChemicalHelper.get(TagPrefix.dust, GTMaterials.Sodium).getItem()) && sodium.getCount() == 1
                        && chlorine.is(GTMaterials.Chlorine.getFluid(1000).getFluid()) && chlorine.getAmount() == 1000
                        && electrolyzer.importItems.getStackInSlot(0).isEmpty(),
                "Deliver one sodium dust and one bucket of chlorine exactly once after reloading");
    }

    private static void compress(GameTestHelper h, BlockPos pos, FluidStack feed, FluidStack product,
                                 FluidStack unavailable) {
        var machine = (SimpleTieredMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(pos));
        var logic = machine.getRecipeLogic();
        charge(machine);
        machine.importFluids.setFluidInTank(0, unavailable.copy());
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isIdle() && machine.importFluids.getFluidInTank(0).getAmount() == unavailable.getAmount(),
                "Reject an unavailable gas program without spending the feed");
        machine.importFluids.setFluidInTank(0, feed.copy());
        machine.exportFluids.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isIdle() && machine.importFluids.getFluidInTank(0).getAmount() == feed.getAmount(),
                "Wait for room for the compressed gas");
        machine.exportFluids.setFluidInTank(0, FluidStack.EMPTY);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking() && machine.importFluids.getFluidInTank(0).isEmpty(), "Start a small gas batch");
        finish(h, machine);
        var delivered = machine.exportFluids.getFluidInTank(0);
        h.assertTrue(delivered.is(product.getFluid()) && delivered.getAmount() == product.getAmount(),
                "Keep the gas grade and amount through compression");
    }

    private static void blockFluidOutlets(GameTestHelper h, SimpleTieredMachine machine, FluidStack blocker) {
        var tanks = machine.exportFluids;
        for (int tank = 0; tank < tanks.getTanks(); tank++) tanks.setFluidInTank(tank, blocker.copy());
        waitForOutlet(h, machine);
        var slots = machine.exportItems;
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            h.assertTrue(slots.getStackInSlot(slot).isEmpty(), "Hold all solids until the fluid products fit");
        }
    }

    private static void waitForOutlet(GameTestHelper h, SimpleTieredMachine machine) {
        var logic = machine.getRecipeLogic();
        int duration = logic.getMaxProgress();
        for (int tick = 0; tick < duration; tick++) {
            charge(machine);
            logic.serverTick();
        }
        h.assertTrue(logic.isWaiting() && logic.getProgress() == duration && duration > 0,
                "A blocked outlet must preserve the whole paid batch at full progress");
        var lookup = h.getLevel().registryAccess();
        var saved = logic.getSyncDataHolder().serializeNBT(lookup);
        logic.resetRecipeLogic();
        logic.getSyncDataHolder().deserializeNBT(lookup, saved);
        long energy = machine.energyContainer.getEnergyStored();
        for (int tick = 0; tick < 3; tick++) logic.serverTick();
        h.assertTrue(logic.isWaiting() && logic.getProgress() == duration && logic.getLastRecipe() != null
                        && machine.energyContainer.getEnergyStored() == energy,
                "Reload and repeated attempts to deliver must not restart work");
    }

    private static void releaseOutlet(GameTestHelper h, SimpleTieredMachine machine, int tank, FluidStack blocker) {
        var blocked = machine.exportFluids.getFluidInTank(tank);
        h.assertTrue(blocked.getFluid() == blocker.getFluid() && blocked.getAmount() == blocker.getAmount(),
                "The blocking fluid must be untouched");
        machine.energyContainer.setEnergyStored(0);
        machine.exportFluids.setFluidInTank(tank, FluidStack.EMPTY);
        var logic = machine.getRecipeLogic();
        logic.serverTick();
        h.assertTrue(logic.isIdle(), "A paid batch must deliver immediately even without power");
        logic.serverTick();
    }

    private static void charge(SimpleTieredMachine machine) {
        machine.energyContainer.changeEnergy(machine.energyContainer.getEnergyCapacity());
    }

    private static void finish(GameTestHelper h, SimpleTieredMachine machine) {
        var logic = machine.getRecipeLogic();
        for (int tick = 0; tick < 500 && !logic.isIdle(); tick++) {
            charge(machine);
            logic.serverTick();
        }
        h.assertTrue(logic.isIdle(), "Machine must complete once and stop. " + logic.getBestFailureReason());
    }
}
