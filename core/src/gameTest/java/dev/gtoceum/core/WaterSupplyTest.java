// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.utils.GTUtil;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.machines.WaterMachines;
import dev.gtoceum.core.common.machine.water.AtmosphericCondenser;
import dev.gtoceum.core.common.machine.water.WaterIntakeStation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;

final class WaterSupplyTest {
    static void check(GameTestHelper h) {
        var level = h.getLevel();
        var recipes = level.getServer().getRecipeManager();
        var upgrade = Identifier.parse("functionalstorage:water_generator_upgrade");
        h.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, upgrade)).isEmpty(), "Free water upgrade");
        if (ModList.get().isLoaded("functionalstorage")) {
            h.assertTrue(BuiltInRegistries.ITEM.containsKey(upgrade), "Upgrade item must stay registered");
            h.assertTrue(level.getServer().getAdvancements().get(upgrade.withPrefix("recipes/misc/")) == null,
                    "The disabled recipe should have no unlock advancement");
            h.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, Identifier.parse("functionalstorage:fluid_1")))
                    .isPresent(), "Fluid drawer should remain craftable");
        }
        for (var id : new String[]{"mv_atmospheric_condenser", "large_water_intake_station"}) {
            h.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id("shaped/" + id)))
                    .isPresent(), "Missing machine recipe " + id);
        }

        var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
        var plains = biomes.getOrThrow(Biomes.PLAINS);
        var ocean = biomes.getOrThrow(Biomes.OCEAN);
        h.assertTrue(GTUtil.getPumpWaterProduction(plains, false, 128) == 32000
                && GTUtil.getPumpWaterProduction(plains, true, 128) == 48000, "Plains EV output");
        h.assertTrue(GTUtil.getPumpWaterProduction(ocean, false, 4) == 4000
                && GTUtil.getPumpWaterProduction(ocean, true, 4) == 6000, "Coastal condensation");
        h.assertTrue(GTUtil.getPumpWaterProduction(ocean, true, 131072) == 196608000, "MAX rain output");
        h.assertTrue(GTUtil.getPumpWaterProduction(biomes.getOrThrow(Biomes.NETHER_WASTES), true, 256) == 0,
                "No water from Nether biomes");

        BlockPos pos = new BlockPos(1, 2, 1);
        h.setBlock(pos, WaterMachines.CONDENSER.get().getBlock());
        h.runAfterDelay(2, () -> run(h, pos));
    }

    private static void run(GameTestHelper h, BlockPos pos) {
        var level = h.getLevel();
        var condenser = (AtmosphericCondenser) MetaMachine.getMachine(level, h.absolutePos(pos));
        int flow = GTUtil.getPumpWaterProduction(level, condenser.getBlockPos(), 4);
        condenser.energyContainer.setEnergyStored(2000);
        var logic = condenser.getRecipeLogic();
        logic.findAndHandleRecipe();
        for (int tick = 0; tick < 40; tick++) logic.serverTick();
        h.assertTrue(condenser.exportFluids.getFluidInTank(0).getAmount() == 2 * flow
                && condenser.energyContainer.getEnergyStored() == 1360, "Two seconds of condensation at 16 EU/t");
        condenser.exportFluids.setFluidInTank(0, new FluidStack(Fluids.WATER, 16000));
        h.assertTrue(condenser.createCustomRecipe() == null, "Full condenser must stop");

        var station = (WaterIntakeStation) MachinePortTest.form(h, WaterMachines.STATION.get(), new BlockPos(6, 4, 4));
        h.assertTrue(station.isFormed(), "Water intake station structure");
        h.assertTrue(station.createCustomRecipe() == null && !station.pump.storage.isItemValid(0,
                GTItems.ELECTRIC_PUMP_HV.asStack()), "No pump or undersized pump");
        var output = station.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).findFirst().orElseThrow().tank;
        var power = station.getParts().stream().filter(EnergyHatchPartMachine.class::isInstance)
                .map(EnergyHatchPartMachine.class::cast).findFirst().orElseThrow().energyContainer;
        station.pump.storage.setStackInSlot(0, GTItems.ELECTRIC_PUMP_EV.asStack());
        int rated = GTUtil.getPumpWaterProduction(level, station.getBlockPos(), 128);
        int amount = rated / 4;
        var recipe = station.createCustomRecipe();
        h.assertTrue(recipe != null && RecipeHelper.getOutputFluids(recipe).getFirst().getAmount() == amount
                && recipe.duration == 5 && recipe.getInputEUt().voltage() == Math.ceilDiv(amount, 500), "EV batch");
        power.setEnergyStored(10000);
        station.getRecipeLogic().findAndHandleRecipe();
        for (int tick = 0; tick < 10; tick++) station.getRecipeLogic().serverTick();
        h.assertTrue(output.getFluidInTank(0).getAmount() == 2 * amount
                && power.getEnergyStored() == 10000 - 10 * Math.ceilDiv(amount, 500), "EV flow and energy");
        station.pump.storage.setStackInSlot(0, GTItems.ELECTRIC_PUMP_IV.asStack());
        var higher = station.createCustomRecipe();
        h.assertTrue(higher != null && RecipeHelper.getOutputFluids(higher).getFirst().getAmount() == 2 * amount,
                "IV pump doubles the EV rate");
        station.pump.storage.setStackInSlot(0, GTOItems.MAX_ELECTRIC_PUMP.asStack());
        output.setFluidInTank(0, new FluidStack(Fluids.WATER, 127000));
        var partial = station.createCustomRecipe();
        h.assertTrue(partial != null && RecipeHelper.getOutputFluids(partial).getFirst().getAmount() == 1000
                && partial.getInputEUt().voltage() == 2, "MAX pump charges only for available space");
        output.setFluidInTank(0, new FluidStack(Fluids.WATER, 128000));
        h.assertTrue(station.createCustomRecipe() == null, "Full output must stop intake");
        h.succeed();
    }
}
