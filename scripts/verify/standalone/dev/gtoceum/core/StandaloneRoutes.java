// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.addon.ChemistryProvider;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.data.RecyclingMaterials;
import com.gregtechceu.gtceu.gametest.framework.GameTest;
import com.gregtechceu.gtceu.gametest.framework.GameTestHolder;
import com.gregtechceu.gtceu.gametest.framework.PrefixGameTestTemplate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;

import java.util.List;
import java.util.Map;

/** Loaded in GT's test source set, with no compile-time dependency on either addon. */
@PrefixGameTestTemplate(false)
@GameTestHolder(GTCEu.MOD_ID)
public final class StandaloneRoutes {
    @GameTest(template = "empty_5x5", timeoutTicks = 2400)
    public static void reload(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        export(helper, "before");
        var reload = server.reloadResources(server.getPackRepository().getSelectedIds());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(reload.isDone(), "Still reloading GT recipes"))
                .thenExecute(() -> {
                    reload.join();
                    export(helper, "after");
                    if (Boolean.getBoolean("gtoceum.smoke.chemistry")) heatedReactor(helper);
                }).thenSucceed();
    }

    /** The standalone steam cracker uses electric power and the eight coils of a Heated Reactor. */
    private static void heatedReactor(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 1, 1));
        var block = BuiltInRegistries.BLOCK.getValue(Identifier.parse("gregtech_chemistry:heated_reactor"));
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        var host = (CoilWorkableElectricMultiblockMachine) MetaMachine.getMachine(level, pos);
        host.setFrontFacing(Direction.NORTH);
        var ports = List.of(GTMachines.FLUID_IMPORT_HATCH[GTValues.LV].get().getBlock(),
                GTMachines.FLUID_EXPORT_HATCH[GTValues.LV].get().getBlock(),
                GTMachines.ENERGY_INPUT_HATCH[GTValues.LV].get().getBlock(),
                GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock());
        for (int z = 0; z < 3; z++) {
            for (int x = -1; x <= 1; x++) {
                var base = pos.offset(x, 0, z);
                if (!base.equals(pos)) level.setBlockAndUpdate(base, GTBlocks.CASING_INVAR_HEATPROOF.get().defaultBlockState());
                var middle = z == 1 && x == 0 ? Blocks.AIR : GTBlocks.COIL_CUPRONICKEL.get();
                level.setBlockAndUpdate(base.above(), middle.defaultBlockState());
                int index = z * 3 + x + 1;
                var top = index < ports.size() ? ports.get(index) : GTBlocks.CASING_INVAR_HEATPROOF.get();
                level.setBlockAndUpdate(base.above(2), top.defaultBlockState());
            }
        }
        host.checkAndFormStructure();
        test.assertTrue(host.isFormed(), "The standalone Heated Reactor should form with cupronickel coils");
        host.setOverclockCountLimit(0);
        host.setBatchEnabled(false);
        for (int i = 0; i < 3; i++) host.cycleActiveRecipeType();
        var input = ((FluidHatchPartMachine) MetaMachine.getMachine(level, pos.above(2).west())).tank;
        var output = ((FluidHatchPartMachine) MetaMachine.getMachine(level, pos.above(2))).tank;
        var logic = host.getRecipeLogic();
        var power = host.getEnergyContainer();
        input.setFluidInTank(0, GTMaterials.Naphtha.getFluid(3000));
        logic.findAndHandleRecipe();
        test.assertTrue(power.getEnergyStored() == 0 && logic.isIdle() && input.getFluidInTank(0).getAmount() == 3000,
                "The standalone cracker needs power before taking feed");
        power.changeEnergy(power.getEnergyCapacity());
        logic.findAndHandleRecipe();
        for (int total : new int[]{400, 810, 1230, 1630}) {
            test.assertTrue(logic.isWorking() && logic.getDuration() == 200,
                    "The reactor must admit a 200 tick steam cracking job");
            for (int tick = 0; tick < 200; tick++) {
                power.changeEnergy(power.getEnergyCapacity());
                long before = power.getEnergyStored();
                logic.serverTick();
                test.assertTrue(before - power.getEnergyStored() == 30,
                        "The Heated Reactor must spend 30 EU per tick with overclocking off");
            }
            var product = output.getFluidInTank(0);
            test.assertTrue(product.is(GTMaterials.SeverelySteamCrackedNaphtha.getFluid()) && product.getAmount() == total,
                    "Expected " + total + " mB of severely steam-cracked naphtha, got " + product);
            if (total == 1230) {
                test.assertTrue(logic.isIdle() && input.isEmpty(), "Three exact charges must exhaust the feed");
                input.setFluidInTank(0, GTMaterials.Naphtha.getFluid(1000));
                logic.findAndHandleRecipe();
            }
        }
        test.assertTrue(logic.isIdle() && input.isEmpty(), "The next charge must start cold and finish once");
    }

    private static void export(GameTestHelper helper, String phase) {
        var mods = ModList.get();
        boolean chemistry = Boolean.getBoolean("gtoceum.smoke.chemistry");
        helper.assertTrue(!mods.isLoaded("gtoceum_core") && !mods.isLoaded("gregtech_mineralogy")
                        && mods.isLoaded("gregtech_chemistry") == chemistry,
                "Wrong standalone installation");
        helper.assertTrue((ChemistryProvider.find() != null) == chemistry, "Incorrect base chemistry owner");
        var level = helper.getLevel();
        var routes = new RouteExport<Void>(level.registryAccess());
        for (var holder : level.getServer().getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof GTRecipe gt)) continue;
            var id = holder.id().identifier();
            if (id.getPath().endsWith("/soda_ash_from_bicarbonate") || id.getPath().endsWith("/calcite_from_quicklime")) {
                var found = gt.getType().db().find(Map.of(
                        ItemRecipeCapability.CAP, List.copyOf(RecipeHelper.getInputItems(gt)),
                        FluidRecipeCapability.CAP, List.copyOf(RecipeHelper.getInputFluids(gt))),
                        candidate -> id.equals(candidate.id));
                helper.assertTrue(found != null && gt.getType().getRecipesInCategory(gt.recipeCategory).contains(gt),
                        "Missing machine lookup or viewer category for " + id);
            }
            var recipe = RouteExport.requirements(gt, RouteExport::item, c -> c.getClass().getSimpleName());
            int heat = gt.data.getIntOr("ebf_temp", 0);
            var gates = new RouteExport.Gates(RouteExport.selector(gt), heat > 0 ? heat : null, null);
            routes.add(id.toString(), gt, recipe, gates, null);
        }
        routes.write(phase);
        RecyclingMaterials.check(helper);
    }
}
