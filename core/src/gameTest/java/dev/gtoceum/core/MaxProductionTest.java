// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.DataAccessHatchMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.api.machine.multiblock.CoilCrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.ResearchTemplate;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.api.research.scanning.DataScanningManager;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.machines.MultiBlockD;
import dev.gtoceum.core.common.machine.multiblock.part.WirelessOpticalDataHatchMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;

import java.util.UUID;

final class MaxProductionTest {
    static Block port(int index) {
        return switch (index) {
            case 0 -> GTMachines.ENERGY_INPUT_HATCH[GTValues.MAX].get().getBlock();
            case 1 -> GTMachines.ITEM_IMPORT_BUS[GTValues.UV].get().getBlock();
            case 2 -> GTMachines.ITEM_EXPORT_BUS[GTValues.UV].get().getBlock();
            case 3, 4, 5, 6 -> GTMachines.FLUID_IMPORT_HATCH[GTValues.UV].get().getBlock();
            case 7 -> GTOMachines.WIRELESS_DATA_HATCH_RECEIVER.get().getBlock();
            default -> GTOBlocks.MOLECULAR_CASING.get();
        };
    }

    static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var owner = UUID.randomUUID();
        var team = TeamResearch.team(owner);
        var line = (CoilCrossRecipeMultiblockMachine) MachinePortTest.form(helper,
                MultiBlockD.NYARLATHOTEPS_TENTACLE.get(), new BlockPos(90, 27, 10));
        helper.assertTrue(line.isFormed(), "Form the full suprachronal assembly controller");
        var bank = OpticalTemplateTest.buildBank(helper, helper.absolutePos(new BlockPos(6, 5, 5)), true);
        var power = bank.getParts().stream().filter(EnergyHatchPartMachine.class::isInstance)
                .map(p -> ((EnergyHatchPartMachine) p).energyContainer).findFirst().orElseThrow();
        var slots = bank.getParts().stream().filter(DataAccessHatchMachine.class::isInstance)
                .map(p -> ((DataAccessHatchMachine) p).importItems).findFirst().orElseThrow();
        for (var machine : java.util.List.of(line, bank)) {
            machine.setOwnerUUID(owner);
            for (var part : machine.getParts()) if (part instanceof WirelessOpticalDataHatchMachine)
                part.setOwnerUUID(owner);
        }
        var history = TeamResearch.get(level);
        var scan = DataScanningManager.sample(GTItems.FIELD_GENERATOR_IV.asItem());
        history.recordScan(team, scan.key(), scan.group());
        for (int tier = GTValues.ZPM; tier <= GTValues.MAX; tier++)
            history.contribute(team, ResearchNode.component(tier), Long.MAX_VALUE);
        var recipe = ResearchTemplate.templates(level.recipeAccess().recipeMap()).filter(r ->
                ResearchTemplate.exportName(r).equals("suprachronal_assembly_line/max_electric_motor"))
                .findFirst().orElseThrow();
        var template = ResearchTemplate.write(level, team, recipe, GTOItems.CLOSED_TIMELIKE_CURVE_GUIDANCE_UNIT.asStack());
        helper.assertFalse(template.isEmpty(), "Record a MAX motor template");
        power.changeEnergy(power.getEnergyCapacity());
        helper.runAfterDelay(10, () -> {
            var buses = line.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                    .map(ItemBusPartMachine.class::cast).map(ItemBusPartMachine::getInventory).toList();
            var input = buses.stream().filter(b -> b.getHandlerIO() == IO.IN).findFirst().orElseThrow().storage;
            var output = buses.stream().filter(b -> b.getHandlerIO() == IO.OUT).findFirst().orElseThrow().storage;
            var fluids = line.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                    .map(p -> ((FluidHatchPartMachine) p).tank).toList();
            int i = 0;
            for (var content : recipe.getInputContents(ItemRecipeCapability.CAP)) {
                var stack = SizedIngredientExtensions.getItems(ItemRecipeCapability.CAP.of(content.content()))[0];
                helper.assertTrue(input.insertItem(i++, stack, false).isEmpty(), "Load " + stack);
            }
            i = 0;
            for (var content : recipe.getInputContents(FluidRecipeCapability.CAP)) {
                var fluid = SizedIngredientExtensions.getFluids(FluidRecipeCapability.CAP.of(content.content()))[0];
                fluids.get(i++).setFluidInTank(0, fluid);
            }
            var energy = line.getEnergyContainer();
            energy.changeEnergy(energy.getEnergyCapacity());
            var logic = line.getRecipeLogic();
            logic.findAndHandleRecipe();
            helper.assertTrue(!logic.isWorking() && !input.getStackInSlot(0).isEmpty(), "No work without a template");
            helper.assertTrue(slots.insertItem(0, template, false).isEmpty(), "Store the template in a powered bank");
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking(), "The powered bank authorizes a MAX motor " + logic.getStatus());
            long spent = 0;
            for (int t = 0; t <= recipe.duration + 2 && output.getStackInSlot(0).isEmpty(); t++) {
                energy.changeEnergy(energy.getEnergyCapacity());
                long before = energy.getEnergyStored();
                logic.serverTick();
                spent += before - energy.getEnergyStored();
            }
            var result = output.getStackInSlot(0);
            helper.assertTrue(result.is(GTOItems.MAX_ELECTRIC_MOTOR.get()) && result.getCount() == 1 &&
                    spent == recipe.getInputEUt().getTotalEU() * recipe.duration,
                    "One MAX motor must consume exactly one cycle of power, got " + result + " and " + spent);
            for (int slot = 0; slot < input.getSlots(); slot++) helper.assertTrue(input.getStackInSlot(slot).isEmpty(),
                    "No unconsumed item inputs");
            helper.assertTrue(fluids.stream().allMatch(tank -> tank.getFluidInTank(0).isEmpty()), "All four fluids consumed");
            helper.succeed();
        });
    }
}
