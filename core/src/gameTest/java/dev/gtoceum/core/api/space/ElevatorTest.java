// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.neoforged.neoforge.fluids.FluidStack;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.UUID;

public final class ElevatorTest {
    public static void check(GameTestHelper helper) {
        var controller = new BlockPos(8, 3, 8);
        var lift = (SpaceElevatorMachine) MachinePortTest.form(helper, ElevatorMachines.ELEVATOR.get(), controller);
        var assembler = (ElevatorModuleMachine) MachinePortTest.form(helper, ElevatorMachines.ASSEMBLER.get(),
                controller.relative(lift.getFrontFacing().getClockWise(), 3));
        var collector = (OrbitalMachine) MachinePortTest.form(helper, SpaceInfrastructure.COLLECTOR.get(),
                new BlockPos(16, 3, 16));
        var resources = (ElevatorModuleMachine) MachinePortTest.form(helper, ElevatorMachines.RESOURCES.get(),
                controller.relative(lift.getFrontFacing().getCounterClockWise(), 3));
        helper.assertTrue(lift.isFormed() && lift.moduleTier() > 0, "Space elevator power tier");
        helper.assertTrue(assembler.isFormed() && collector.isFormed(), "Assembler and gas collector must form");
        var owner = UUID.randomUUID();
        lift.setOwnerUUID(owner);
        resources.setOwnerUUID(owner);
        helper.assertTrue(resources.parent() == lift, "Resource module requires the same lift");
        assembler.setOwnerUUID(UUID.randomUUID());
        helper.assertTrue(assembler.parent() == null && !StationNode.workspace(collector), "No foreign or ground workspace");
        assembler.setOwnerUUID(owner);
        helper.assertTrue(assembler.parent() == lift && !lift.equipped(), "Local elevator requires cable");
        helper.runAfterDelay(3, () -> {
            var inventory = SatelliteCenterTest.bus(lift, IO.IN).getInventory().storage;
            for (int i = 0; i < 4; i++) inventory.insertItem(i, GTOItems.NANOTUBE_SPOOL.asStack(64), false);
            if (SpaceBody.EARTH.installed()) {
                helper.assertTrue(lift.equipped(), "UV elevator needs 256 spools and a surface with an orbit");
                var energy = lift.getEnergyContainer();
                energy.changeEnergy(energy.getEnergyCapacity());
                lift.getRecipeLogic().findAndHandleRecipe();
                helper.assertTrue(lift.running(), "Powered elevator must run " + lift.getRecipeLogic().getBestFailureReason());
                collect(helper, resources);
                var drive = helper.getLevel().recipeAccess().recipeMap().byType(GTORecipeTypes.ASSEMBLER_MODULE_RECIPES.get())
                        .stream().map(h -> h.value()).filter(r -> r.id.getPath().endsWith("rocket_drive_8"))
                        .findFirst().orElseThrow();
                var inputs = SatelliteCenterTest.bus(assembler, IO.IN).getInventory().storage;
                int slot = 0;
                for (var ingredient : RecipeHelper.getInputContents(drive, ItemRecipeCapability.CAP)) {
                    var stack = SizedIngredientExtensions.getItems(ingredient)[0];
                    helper.assertTrue(ingredient.ingredient().test(stack), "Invalid drive ingredient " + ingredient + " " + stack);
                    while (!stack.isEmpty()) {
                        var portion = stack.split(Math.min(stack.getCount(), stack.getMaxStackSize()));
                        helper.assertTrue(inputs.insertItem(slot++, portion, false).isEmpty(), "Bus refused " + portion);
                    }
                }
                SatelliteCenterTest.fill(assembler, new FluidStack(GTOMaterials.GlacioAir.getFluid(FluidStorageKeys.GAS), 16000));
                var work = assembler.getRecipeLogic();
                var matched = RecipeHelper.matchContents(assembler, drive);
                helper.assertTrue(matched.isSuccess(), "Input mismatch " + matched.reason() + " " + inputs);
                work.findAndHandleRecipe();
                helper.assertTrue(work.isWorking(), "Tier 8 drive must start " + work.getBestFailureReason());
                inventory.extractItem(0, 1, false);
                helper.assertFalse(lift.running(), "Cable removal must stop the elevator");
                work.handleRecipeWorking();
                helper.assertTrue(work.isWaiting(), "Assembler must wait for the cable");
                inventory.insertItem(0, GTOItems.NANOTUBE_SPOOL.asStack(), false);
                work.handleRecipeWorking();
                helper.assertTrue(work.isWorking(), "Restoring the link resumes the drive");
                work.onRecipeFinish();
                helper.assertTrue(SatelliteCenterTest.bus(assembler, IO.OUT).getInventory().storage.getStackInSlot(0)
                        .is(SpaceTravel.drive(8)), "Only a working lift produces the interstellar drive");
            }
            helper.succeed();
        });
    }

    private static void collect(GameTestHelper helper, ElevatorModuleMachine machine) {
        var input = SatelliteCenterTest.bus(machine, IO.IN).getInventory().storage;
        input.insertItem(0, GTOItems.SPACE_DRONE_MK1.asStack(16), false);
        input.insertItem(1, IntCircuitBehaviour.stack(1), false);
        SatelliteCenterTest.fill(machine, GTMaterials.RocketFuel.getFluid(10000));
        var logic = machine.getRecipeLogic();
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isWorking(), "Mining failed " + logic.getBestFailureReason());
        logic.onRecipeFinish();
        var output = SatelliteCenterTest.bus(machine, IO.OUT).getInventory().storage;
        helper.assertTrue(!output.getStackInSlot(0).isEmpty(), "Mining produced no ore");
        machine.cycleActiveRecipeType();
        SatelliteCenterTest.fill(machine, GTMaterials.RocketFuel.getFluid(10000));
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isWorking(), "Drilling failed " + logic.getBestFailureReason());
        logic.onRecipeFinish();
        var tank = machine.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(h -> h.tank.getHandlerIO() == IO.OUT)
                .findFirst().orElseThrow().tank;
        helper.assertTrue(tank.getFluidInTank(0).getAmount() == 1000000 &&
                tank.getFluidInTank(0).getFluid() == GTMaterials.Hydrogen.getFluid(1000000).getFluid() &&
                input.getStackInSlot(0).getCount() == 16, "Unexpected drilling output " + tank.getFluidInTank(0) +
                " and drones " + input.getStackInSlot(0));
    }
}
