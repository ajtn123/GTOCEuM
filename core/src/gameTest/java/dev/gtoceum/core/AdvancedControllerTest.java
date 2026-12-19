// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTItems;
import dev.gtoceum.core.common.data.machines.MultiBlockC;
import dev.gtoceum.core.common.data.machines.MultiBlockD;
import dev.gtoceum.core.common.data.machines.MultiBlockI;
import dev.gtoceum.core.common.data.machines.MultiBlockG;
import dev.gtoceum.core.common.machine.multiblock.electric.AdvancedFusionReactorMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.voidseries.VoidTransporterMachine;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.common.machine.multiblock.electric.EnergyInjectorMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.SolarStormAggregationReactor;
import dev.gtoceum.core.common.machine.multiblock.noenergy.GodForgeMachine;
import dev.gtoceum.core.common.machine.multiblock.noenergy.NeutronVortexMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;

final class AdvancedControllerTest {
    static void transport(GameTestHelper helper) {
        for (var definition : java.util.List.of(MultiBlockG.VOID_TRANSPORTER, MultiBlockG.NETHER_REACTOR_CORE)) {
            var pos = new BlockPos(definition == MultiBlockG.VOID_TRANSPORTER ? 5 : 14, 3, 6);
            var transporter = (VoidTransporterMachine) MachinePortTest.form(helper, definition.get(), pos);
            helper.assertTrue(transporter.isFormed(), "Transporter forms " + definition.get().getId());
            var source = transporter.getEnergyContainer();
            long consumed = 0;
            for (int tick = 0; tick < 900 && transporter.stored() < VoidTransporterMachine.COST; tick++) {
                source.addEnergy(2048);
                long before = source.getEnergyStored();
                transporter.chargeTick();
                consumed += before - source.getEnergyStored();
            }
            helper.assertTrue(transporter.stored() == VoidTransporterMachine.COST && consumed == transporter.stored(),
                    "Charge once without excess draw " + transporter.stored());
            transporter.invalidateStructure();
            helper.assertTrue(transporter.stored() == 0, "Invalidate the transport buffer");
        }
        var fusion = (AdvancedFusionReactorMachine) MachinePortTest.form(helper,
                MultiBlockD.KUANGBIAO_ONE_GIANT_NUCLEAR_FUSION_REACTOR.get(), new BlockPos(35, 16, 33));
        helper.assertTrue(fusion.isFormed() && fusion.getTier() == GTValues.LuV && fusion.startupCapacity() > 0,
                "Advanced fusion base ring with input ports");
        helper.assertTrue(fusion.highEnergyModules() == 0, "The base ring has no module to show");
        var job = GTRecipeBuilder.ofRaw().duration(20).EUt(32).build();
        job.data.putLong("eu_to_start", 50000L);
        helper.assertTrue(!fusion.beforeWorking(job), "Cold fusion requires startup energy");
        fusion.getEnergyContainer().addEnergy(50000);
        fusion.updateHeat();
        helper.assertTrue(fusion.beforeWorking(job) && fusion.heat() == 50000L, "Fusion draws startup charge once");
        fusion.updateHeat();
        helper.assertTrue(fusion.heat() == 40000L, "Idle fusion cools by 10,000 EU per tick");
        helper.succeed();
    }

    static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var vortex = (NeutronVortexMachine) MachinePortTest.form(helper, MultiBlockC.NEUTRON_VORTEX.get(),
                new BlockPos(32, 40, 32));
        helper.assertTrue(vortex.isFormed() && vortex.getHeight() == 100, "Vortex and optional receiver form");
        var recipe = (GTRecipe) level.getServer().getRecipeManager().byKey(ResourceKey.create(
                Registries.RECIPE, GtoceumCore.id("neutron_activator/oganesson"))).orElseThrow().value();
        helper.assertTrue(vortex.getOwnModifier(recipe).apply(recipe) == null, "Cold vortex needs kinetic energy");
        vortex.setEV(750000000);
        var kinetic = vortex.getOwnModifier(recipe).apply(recipe);
        helper.assertTrue(kinetic != null && kinetic.duration < recipe.duration && vortex.kineticEnergyPerTick(kinetic) == 0,
                "Kinetic mode uses the full-height efficiency");
        helper.assertTrue(vortex.toggleEnergy() && vortex.energyMode(), "Switch on the optional energy receiver");
        var job = vortex.getOwnModifier(recipe).apply(recipe);
        helper.assertTrue(job != null && job.getInputEUt().getTotalEU() == 7600 && job.duration == recipe.duration / 5 &&
                recipe.getInputEUt().getTotalEU() == 0, "Electric operation consumes 7,600 EU/t without editing the recipe");

        var cell = GTItems.BATTERY_HV_LITHIUM.asStack();
        var target = GTCapabilityHelper.getElectricItem(cell);
        helper.assertTrue(EnergyInjectorMachine.charge(cell, GTValues.MV, 128) == null, "Reject over-tier batteries");
        var charge = EnergyInjectorMachine.charge(cell, GTValues.HV, 512);
        helper.assertTrue(charge != null && target.getCharge() == 0, "Charging quote leaves the input untouched");
        var filled = RecipeHelper.getOutputItems(charge).getFirst();
        helper.assertTrue(GTCapabilityHelper.getElectricItem(filled).getCharge() == target.getMaxCharge() &&
                charge.getInputEUt().getTotalEU() * charge.duration >= target.getMaxCharge() &&
                EnergyInjectorMachine.charge(filled, GTValues.HV, 512) == null, "Full charge and no repeated billing");
        var injector = MachinePortTest.form(helper, MultiBlockC.ENERGY_INJECTOR.get(), new BlockPos(8, 3, 8));
        helper.assertTrue(injector.isFormed(), "Energy injector forms");

        var pos = new BlockPos(3, 4, 28);
        helper.setBlock(pos, MultiBlockD.GOD_FORGE.get().getBlock());
        var forge = (GodForgeMachine) MetaMachine.getMachine(level, helper.absolutePos(pos));
        var cycle = forge.createCustomRecipe();
        helper.assertTrue(cycle.duration == 20 && RecipeHelper.getInputFluids(cycle).getFirst().getAmount() == 100,
                "God Forge reference water cycle");
        pos = new BlockPos(3, 4, 32);
        helper.setBlock(pos, MultiBlockI.SOLAR_STORM_AGGREGATION_REACTOR.get().getBlock());
        var storm = (SolarStormAggregationReactor) MetaMachine.getMachine(level, helper.absolutePos(pos));
        helper.assertTrue(!storm.stormActive(), "Overworld weather cannot power the solar reactor");
        helper.succeed();
    }
}
