// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.api.research.DataCrystal;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.ExResearchMachines;
import dev.gtoceum.core.common.machine.multiblock.electric.research.ThermodynamicAnalysisPlatformMachine;
import dev.gtoceum.core.common.machine.multiblock.part.HeatHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.research.SimpleResearchTagPartMachine;
import dev.gtoceum.core.common.recipe.condition.HeatCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.UUID;

final class ThermalResearchTest {
    static void check(GameTestHelper helper) {
        var plant = (ThermodynamicAnalysisPlatformMachine) MachinePortTest.form(helper,
                ExResearchMachines.THERMODYNAMIC_ANALYSIS_PLATFORM.get(), new BlockPos(12, 5, 10));
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(plant.isFormed(), "Form the two-zone thermal platform");
            var contacts = plant.getParts().stream().filter(HeatHatchPartMachine.class::isInstance)
                    .map(HeatHatchPartMachine.class::cast).toList();
            helper.assertTrue(contacts.size() == 2, "Exactly one contact in each thermal zone");
            var holder = plant.getParts().stream().filter(SimpleResearchTagPartMachine.class::isInstance)
                    .map(SimpleResearchTagPartMachine.class::cast).findFirst().orElseThrow();
            var owner = UUID.randomUUID();
            plant.setOwnerUUID(owner);
            holder.setOwnerUUID(owner);
            holder.getInventory().setStackInSlot(0, GTOItems.DATA_CRYSTAL_MK1.asStack());
            var logic = plant.getRecipeLogic();
            var recipes = helper.getLevel().recipeAccess().recipeMap();
            var fuel = recipes.byType(GTORecipeTypes.CANNER_RECIPES.get()).stream().map(h -> h.value())
                    .filter(r -> r.id.getPath().endsWith("/hydrogen_saturated_nickel_tetracarbonyl")).findFirst().orElseThrow();
            var freezing = recipes.byType(GTORecipeTypes.VACUUM_RECIPES.get()).stream().map(h -> h.value())
                    .filter(r -> r.id.getPath().endsWith("/hydrogen_saturated_nickel_tetracarbonyl_dust"))
                    .findFirst().orElseThrow();
            var liquid = com.gregtechceu.gtceu.api.recipe.RecipeHelper.getInputFluids(freezing).getFirst();
            var dust = com.gregtechceu.gtceu.api.recipe.RecipeHelper.getOutputItems(freezing).getFirst();
            helper.assertTrue(liquid.getAmount() == 144 && dust.getCount() == 1 &&
                            com.gregtechceu.gtceu.api.recipe.RecipeHelper.getOutputFluids(fuel).stream()
                                    .anyMatch(output -> output.getFluid() == liquid.getFluid()),
                    "Freeze one material unit of the canner output for the metallic hydrogen chain");
            var cold = fuel.conditions.stream().filter(HeatCondition.class::isInstance).findFirst().orElseThrow();
            helper.assertFalse(cold.check(fuel, logic), "Missing heat contacts cannot satisfy a maximum");
            for (var hatch : contacts) hatch.tank.setFluidInTank(0, GTMaterials.Helium.getFluid(FluidStorageKeys.LIQUID, 1000));
            helper.assertTrue(cold.check(fuel, logic) && !new HeatCondition(true, 4).check(fuel, logic) &&
                    new HeatCondition(false, 4).check(fuel, logic), "Cold bound is exclusive and hot bound inclusive");
            var power = plant.getEnergyContainer();
            power.changeEnergy(power.getEnergyCapacity());
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking(), "Begin at thermal equilibrium");
            contacts.getFirst().tank.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
            helper.assertFalse(cold.check(fuel, logic), "A warm contact prevents cryogenic processing");
            for (int i = 0; i < 600; i++) {
                power.changeEnergy(power.getEnergyCapacity());
                logic.serverTick();
            }
            var sample = DataCrystal.read(holder.getInventory().getStackInSlot(0));
            helper.assertTrue(sample != null && sample.points().get(ResearchTag.THERMODYNAMICS) == 2 &&
                    plant.createCustomRecipe() == null, "Score the temperature change once and require equilibrium again");
            helper.succeed();
        });
    }
}
