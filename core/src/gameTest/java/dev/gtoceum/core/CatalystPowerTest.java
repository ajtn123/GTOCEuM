// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.common.data.GCYMBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.machines.GCYMMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;

/** The first two catalysts and the singularity needed for Eternity. Amps alone cannot raise the recipe tier. */
final class CatalystPowerTest {
    private CatalystPowerTest() {}

    static void run(GameTestHelper h) {
        var hatch = GTMachines.ENERGY_INPUT_HATCH_16A[GTValues.OpV].getBlock();
        check(h, GCYMMachines.LARGE_AUTOCLAVE.get(), new BlockPos(12, 5, 12), GTRecipeTypes.AUTOCLAVE_RECIPES,
                "spacetime_catalyst", hatch, 8_053_063_680L, 1200, GTOItems.SPACETIME_CATALYST.get());
        check(h, MultiBlockA.QUANTUM_FORCE_TRANSFORMER.get(), new BlockPos(35, 32, 22),
                GTORecipeTypes.QUANTUM_FORCE_TRANSFORMER_RECIPES, "eternal_singularity",
                GTOMachines.WIRELESS_INPUT_HATCH_64[GTValues.OpV].getBlock(), 32_212_254_720L, 200,
                GTOItems.INFINITY_SINGULARITY.get());
        check(h, GCYMMachines.LARGE_CHEMICAL_BATH.get(), new BlockPos(32, 5, 12), GTRecipeTypes.CHEMICAL_BATH_RECIPES,
                "eternity_catalyst", hatch, 8_053_063_680L, 1600, GTOItems.ETERNITY_CATALYST.get());
        h.succeed();
    }

    private static void check(GameTestHelper h, MultiblockMachineDefinition definition, BlockPos pos,
                              GTRecipeTypeEntry type, String path, Block hatch, long rate, int ticks, Item expected) {
        var job = ChemistryCatalogTest.recipe(h, type, GtoceumCore.id(type.get().id.getPath() + "/" + path));
        var level = h.getLevel();
        var origin = h.absolutePos(pos);
        h.setBlock(pos, definition.getBlock());
        MetaMachine.getMachine(level, origin).setFrontFacing(Direction.NORTH);
        var machine = (WorkableElectricMultiblockMachine) MachinePortTest.formPlaced(level, definition, origin, false);
        h.assertTrue(machine.isFormed(), path + " preview " + machine.getDefaultPatternState().getErrors());

        boolean transformer = definition == MultiBlockA.QUANTUM_FORCE_TRANSFORMER.get();
        var casing = transformer ? GTOBlocks.MANIPULATOR.get() : GCYMBlocks.CASING_WATERTIGHT.get();
        var slots = machine.getParts().stream().map(MetaMachine::getBlockPos).toList();
        // The transformer's sockets are in the 5 by 3 panel around the controller. Its body uses the same casing.
        var extra = machine.getDefaultPatternState().getCache().long2ObjectEntrySet().stream()
                .filter(e -> e.getValue().getBlockState().is(casing))
                .map(e -> BlockPos.of(e.getLongKey()))
                .filter(p -> !transformer || p.getZ() == origin.getZ() &&
                        Math.abs(p.getX() - origin.getX()) <= 2 && Math.abs(p.getY() - origin.getY()) <= 1)
                .findFirst().orElseThrow();
        var parts = new ArrayList<>(List.of(GTMachines.ITEM_IMPORT_BUS[GTValues.IV].getBlock(),
                GTMachines.ITEM_EXPORT_BUS[GTValues.HV].getBlock(), GTMachines.FLUID_IMPORT_HATCH_4X[GTValues.IV].getBlock(),
                hatch));
        if (!transformer) parts.add(GTMachines.AUTO_MAINTENANCE_HATCH.getBlock());
        h.assertTrue(slots.size() >= parts.size(), path + " preview ports " + slots);
        machine.invalidateStructure();
        for (int i = 0; i < slots.size(); i++) {
            var block = i < parts.size() ? parts.get(i) : casing;
            level.setBlockAndUpdate(slots.get(i), block.defaultBlockState());
        }
        machine.checkAndFormStructure();
        h.assertTrue(machine.isFormed() && machine.getTier() == GTValues.OpV && machine.getOverclockVoltage() >= rate,
                path + " needs a single high-current OpV hatch " + machine.getDefaultPatternState().getErrors());

        var input = ((ItemBusPartMachine) MetaMachine.getMachine(level, slots.get(0))).getInventory().storage;
        var output = ((ItemBusPartMachine) MetaMachine.getMachine(level, slots.get(1))).getInventory().storage;
        var tank = ((FluidHatchPartMachine) MetaMachine.getMachine(level, slots.get(2))).tank;
        var items = RecipeHelper.getInputItems(job);
        var fluids = RecipeHelper.getInputFluids(job);
        for (int i = 0; i < items.size(); i++) input.setStackInSlot(i, items.get(i).copy());
        for (int i = 0; i < fluids.size(); i++) tank.setFluidInTank(i, fluids.get(i).copy());
        var logic = machine.getRecipeLogic();
        machine.getEnergyContainer().changeEnergy(rate);
        h.assertTrue(RecipeHelper.matchRecipe(machine, job).isSuccess() && machine.fullModifyRecipe(job) == null &&
                        Component.translatable("gtceu.recipe_modifier.insufficient_voltage").equals(logic.getBestFailureReason()),
                path + " must reject a single OpV hatch even at full current");

        machine.invalidateStructure();
        level.setBlockAndUpdate(extra, GTMachines.ENERGY_INPUT_HATCH[GTValues.OpV].getBlock().defaultBlockState());
        machine.checkAndFormStructure();
        h.assertTrue(machine.isFormed() && machine.getTier() == GTValues.MAX && machine.fullModifyRecipe(job) != null,
                path + " needs two matching OpV hatches " + machine.getDefaultPatternState().getErrors());
        var power = machine.getEnergyContainer();
        long before = power.getEnergyStored();
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking() && logic.getLastRecipe().id.equals(job.id), path + " must start");
        long paid = before - power.getEnergyStored();
        for (int t = 0; t <= ticks && logic.isWorking(); t++) {
            power.changeEnergy(rate);
            before = power.getEnergyStored();
            logic.serverTick();
            paid += before - power.getEnergyStored();
        }
        var result = output.getStackInSlot(0);
        h.assertTrue(logic.isIdle() && result.is(expected) && result.getCount() == 1 && paid == rate * ticks,
                path + " produced " + result + " for " + paid + " EU, expected " + rate * ticks);
        if (transformer) h.assertTrue(input.getStackInSlot(0).is(GTOItems.INFINITY_CATALYST.get()),
                "The Quantum Force Transformer must return the Infinity Catalyst");
    }
}
