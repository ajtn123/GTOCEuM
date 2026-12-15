// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;

public final class SatelliteCenterTest {
    public static void check(GameTestHelper helper) {
        var center = (ElectricMultiblockMachine) MachinePortTest.form(helper, SatelliteCenter.CONTROLLER.get(),
                new BlockPos(12, 5, 10));
        helper.assertTrue(center.isFormed(), "Satellite Control Center must form");
        if (!SpaceBody.MOON.installed()) {
            helper.succeed();
            return;
        }
        helper.runAfterDelay(3, () -> launch(helper, center));
    }

    static ItemBusPartMachine bus(ElectricMultiblockMachine machine, IO io) {
        return machine.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast).filter(b -> b.getInventory().getHandlerIO() == io)
                .findFirst().orElseThrow();
    }

    static void fill(ElectricMultiblockMachine machine, FluidStack fuel) {
        var hatch = machine.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(h -> h.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow();
        hatch.tank.fill(fuel, IFluidHandler.FluidAction.EXECUTE);
        var energy = machine.getEnergyContainer();
        energy.changeEnergy(energy.getEnergyCapacity());
    }

    private static void launch(GameTestHelper helper, ElectricMultiblockMachine center) {
        loadSurvey(center);
        var inventory = bus(center, IO.IN).getInventory().storage;
        var logic = center.getRecipeLogic();
        helper.assertTrue(logic.isWorking(), "Moon survey must start " + logic.getBestFailureReason());
        logic.onRecipeFinish();
        helper.assertTrue(bus(center, IO.OUT).getInventory().storage.getStackInSlot(0).is(SpaceTravel.chip(SpaceBody.MOON)) &&
                inventory.getStackInSlot(2).is(SpaceTravel.drive(1)) && inventory.getStackInSlot(0).isEmpty(),
                "A survey consumes the satellite, writes the chip and keeps the drive");
        helper.succeed();
    }

    private static void loadSurvey(ElectricMultiblockMachine center) {
        var inventory = bus(center, IO.IN).getInventory().storage;
        inventory.insertItem(0, GTOItems.PLANET_SCAN_SATELLITE.asStack(), false);
        inventory.insertItem(1, SpaceTravel.BLANK.get().getDefaultInstance(), false);
        inventory.insertItem(2, SpaceTravel.drive(1).getDefaultInstance(), false);
        inventory.insertItem(3, IntCircuitBehaviour.stack(1), false);
        fill(center, new FluidStack(SpaceTravel.fuelFluid(1), 16000));
        var logic = center.getRecipeLogic();
        logic.findAndHandleRecipe();
    }

    private static final BlockPos SCANNER = new BlockPos(8, 260, 8);

    static void prepareScanner(net.minecraft.server.level.ServerLevel level) {
        level.setChunkForced(0, 0, true);
        level.setBlockAndUpdate(SCANNER, com.gregtechceu.gtceu.common.data.GTMachines.SCANNER[
                com.gregtechceu.gtceu.api.GTValues.HV].get().getBlock().defaultBlockState());
    }

    static void survey(net.minecraft.server.level.ServerPlayer pilot) {
        var level = pilot.level();
        var base = new BlockPos(64, 240, 64);
        var def = SatelliteCenter.CONTROLLER.get();
        level.setBlockAndUpdate(base, def.getBlock().defaultBlockState());
        var center = (ElectricMultiblockMachine) MachinePortTest.formPlaced(level, def, base, false);
        center.setOwnerUUID(pilot.getUUID());
        if (!center.isFormed()) throw new IllegalStateException("Survey center formation");
        loadSurvey(center);
        var result = bus(center, IO.OUT).getInventory().storage;
        for (int i = 0; i <= 6001 && result.getStackInSlot(0).isEmpty(); i++) {
            center.getEnergyContainer().changeEnergy(center.getEnergyContainer().getEnergyCapacity());
            center.getRecipeLogic().serverTick();
        }
        var chip = result.extractItem(0, 1, false);
        if (!chip.is(SpaceTravel.chip(SpaceBody.MOON))) throw new IllegalStateException("Survey failed " +
                center.getRecipeLogic().getBestFailureReason());
        var scanner = (com.gregtechceu.gtceu.api.machine.SimpleTieredMachine)
                com.gregtechceu.gtceu.api.machine.MetaMachine.getMachine(level, SCANNER);
        scanner.setOwnerUUID(pilot.getUUID());
        scanner.importItems.setStackInSlot(0, chip);
        scanner.energyContainer.changeEnergy(scanner.energyContainer.getEnergyCapacity());
        scanner.getRecipeLogic().findAndHandleRecipe();
        for (int i = 0; i <= 601 && scanner.exportItems.getStackInSlot(0).isEmpty(); i++) {
            scanner.energyContainer.changeEnergy(scanner.energyContainer.getEnergyCapacity());
            scanner.getRecipeLogic().serverTick();
        }
        if (!scanner.exportItems.getStackInSlot(0).is(SpaceTravel.BLANK.get()) ||
                !PlanetDiscovery.unlocked(pilot, SpaceBody.MOON)) throw new IllegalStateException("Moon survey scan failed " +
                scanner.getRecipeLogic().getStatus() + " " + scanner.getRecipeLogic().getBestFailureReason() +
                " input=" + scanner.importItems.getStackInSlot(0) + " output=" + scanner.exportItems.getStackInSlot(0));
        level.setChunkForced(0, 0, false);
        dev.gtoceum.core.GtoceumCore.LOGGER.info("Satellite survey and powered scan passed");
    }
}
