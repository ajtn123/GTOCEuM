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
        var inventory = bus(center, IO.IN).getInventory().storage;
        inventory.insertItem(0, GTOItems.PLANET_SCAN_SATELLITE.asStack(), false);
        inventory.insertItem(1, SpaceTravel.BLANK.get().getDefaultInstance(), false);
        inventory.insertItem(2, SpaceTravel.drive(1).getDefaultInstance(), false);
        inventory.insertItem(3, IntCircuitBehaviour.stack(1), false);
        fill(center, new FluidStack(SpaceTravel.fuelFluid(1), 16000));
        var logic = center.getRecipeLogic();
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isWorking(), "Moon survey must start " + logic.getBestFailureReason());
        logic.onRecipeFinish();
        helper.assertTrue(bus(center, IO.OUT).getInventory().storage.getStackInSlot(0).is(SpaceTravel.chip(SpaceBody.MOON)) &&
                inventory.getStackInSlot(2).is(SpaceTravel.drive(1)) && inventory.getStackInSlot(0).isEmpty(),
                "A survey consumes the satellite, writes the chip and keeps the drive");
        helper.succeed();
    }
}
