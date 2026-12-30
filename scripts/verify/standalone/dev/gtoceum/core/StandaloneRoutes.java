// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.addon.ChemistryProvider;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.data.RecyclingMaterials;
import com.gregtechceu.gtceu.gametest.framework.GameTest;
import com.gregtechceu.gtceu.gametest.framework.GameTestHolder;
import com.gregtechceu.gtceu.gametest.framework.PrefixGameTestTemplate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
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
                    if (Boolean.getBoolean("gtoceum.smoke.chemistry")) {
                        for (var name : List.of("process_plant", "heated_reactor", "electrochemical_cell",
                                "catalyst_hatch", "advanced_catalyst_hatch", "semipermeable_membrane_hatch",
                                "advanced_semipermeable_membrane_hatch")) {
                            var block = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("gregtech_chemistry", name));
                            helper.assertTrue(block.defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE),
                                    "Missing mining tool for " + name);
                        }
                        heatedReactor(helper);
                        processPlant(helper);
                        cell(helper);
                    }
                }).thenSucceed();
    }

    /** Replace the previous build in the same 3x3x3 footprint, retaining no controller or inventory. */
    private static WorkableElectricMultiblockMachine lined(GameTestHelper test, BlockPos pos, boolean cell) {
        var level = test.getLevel();
        for (var at : BlockPos.betweenClosed(pos.offset(-1, -1, 0), pos.offset(1, 1, 2))) {
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        }
        String id = cell ? "electrochemical_cell" : "process_plant";
        var block = BuiltInRegistries.BLOCK.getValue(Identifier.parse("gregtech_chemistry:" + id));
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        var host = (WorkableElectricMultiblockMachine) MetaMachine.getMachine(level, pos);
        host.setFrontFacing(Direction.NORTH);
        var ports = new ArrayList<>(List.of(GTMachines.FLUID_IMPORT_HATCH[GTValues.HV].get().getBlock(),
                GTMachines.FLUID_EXPORT_HATCH[GTValues.HV].get().getBlock(),
                GTMachines.ITEM_EXPORT_BUS[GTValues.HV].get().getBlock(),
                GTMachines.ITEM_IMPORT_BUS[GTValues.HV].get().getBlock(),
                GTMachines.ENERGY_INPUT_HATCH[GTValues.LV].get().getBlock(),
                GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock()));
        if (cell) ports.add(GTMachines.ENERGY_OUTPUT_HATCH[GTValues.UV].get().getBlock());
        for (int z = 0; z < 3; z++) {
            for (int x = -1; x <= 1; x++) {
                var mid = pos.offset(x, 0, z);
                level.setBlockAndUpdate(mid.below(), GTBlocks.CASING_PTFE_INERT.get().defaultBlockState());
                if (!mid.equals(pos)) {
                    var part = GTBlocks.CASING_PTFE_INERT.get().defaultBlockState();
                    if (x == 0 && z == 1) part = GTBlocks.CASING_POLYTETRAFLUOROETHYLENE_PIPE.get().defaultBlockState();
                    if (x == 0 && z == 2 && cell) part = BuiltInRegistries.BLOCK.getValue(
                            Identifier.parse("gregtech_chemistry:semipermeable_membrane_hatch")).defaultBlockState();
                    level.setBlockAndUpdate(mid, part);
                }
                int index = z * 3 + x + 1;
                var top = index < ports.size() ? ports.get(index) : GTBlocks.CASING_PTFE_INERT.get();
                level.setBlockAndUpdate(mid.above(), top.defaultBlockState());
            }
        }
        host.checkAndFormStructure();
        test.assertTrue(host.isFormed(), "Failed to form standalone " + id + " " + host.getDefaultPatternState().getErrors());
        host.setOverclockCountLimit(0);
        host.setBatchEnabled(false);
        return host;
    }

    private static void processPlant(GameTestHelper test) {
        var pos = test.absolutePos(new BlockPos(2, 2, 1));
        var plant = lined(test, pos, false);
        for (int i = 0; i < 6; i++) plant.cycleActiveRecipeType();
        var input = ((FluidHatchPartMachine) MetaMachine.getMachine(test.getLevel(), pos.above().west())).tank;
        var output = ((FluidHatchPartMachine) MetaMachine.getMachine(test.getLevel(), pos.above())).tank;
        var solids = ((ItemBusPartMachine) MetaMachine.getMachine(test.getLevel(), pos.above().east())).getInventory();
        var logic = plant.getRecipeLogic();
        var power = plant.getEnergyContainer();
        power.changeEnergy(power.getEnergyCapacity());
        input.setFluidInTank(0, GTMaterials.SulfuricNaphtha.getFluid(11999));
        logic.findAndHandleRecipe();
        test.assertTrue(logic.isIdle() && input.getFluidInTank(0).getAmount() == 11999,
                "A short feed cannot pay for a desulfurizer batch");
        input.setFluidInTank(0, GTMaterials.SulfuricNaphtha.getFluid(12000));
        logic.findAndHandleRecipe();
        test.assertTrue(logic.isWorking() && logic.getDuration() == 120 && input.isEmpty(),
                "The Process Plant must admit a full charge without hydrogen");
        long consumed = 0;
        for (int i = 0; i < 120; i++) {
            if (i == 60) {
                plant.invalidateStructure();
                test.getLevel().setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
                test.assertTrue(!plant.isFormed() && logic.getProgress() == i && input.isEmpty(),
                        "Removing an outlet cannot clear a paid separation");
                test.getLevel().setBlockAndUpdate(pos.above(),
                        GTMachines.FLUID_EXPORT_HATCH[GTValues.HV].get().getBlock().defaultBlockState());
                plant.checkAndFormStructure();
                test.assertTrue(plant.isFormed(), "Re-form the plant with a replacement outlet");
                output = ((FluidHatchPartMachine) MetaMachine.getMachine(test.getLevel(), pos.above())).tank;
                output.setFluidInTank(0, GTMaterials.Water.getFluid(1));
            }
            power.changeEnergy(power.getEnergyCapacity());
            long before = power.getEnergyStored();
            logic.serverTick();
            consumed += before - power.getEnergyStored();
        }
        test.assertTrue(logic.isWaiting() && logic.getProgress() == 120 && solids.getStackInSlot(0).isEmpty(),
                "The replacement outlet must fit the entire charge before the plant can release even the sulfur");
        output.setFluidInTank(0, FluidStack.EMPTY);
        long beforeDelivery = power.getEnergyStored();
        logic.serverTick();
        test.assertTrue(power.getEnergyStored() == beforeDelivery, "Unblocking a paid charge must not repeat its last tick");
        var sulfur = solids.getStackInSlot(0);
        test.assertTrue(logic.isIdle() && consumed == 3600 &&
                        sulfur.is(ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Sulfur)) && sulfur.getCount() == 1 &&
                        output.getFluidInTank(0).is(GTMaterials.Naphtha.getFluid()) && output.getFluidInTank(0).getAmount() == 12000,
                "Recover one sulfur dust and 12,000 mB of clean naphtha for 3,600 EU");
    }

    private static void cell(GameTestHelper test) {
        var pos = test.absolutePos(new BlockPos(2, 2, 1));
        var cell = lined(test, pos, true);
        cell.cycleActiveRecipeType();
        cell.cycleActiveRecipeType();
        var input = ((FluidHatchPartMachine) MetaMachine.getMachine(test.getLevel(), pos.above().west())).tank;
        var output = ((FluidHatchPartMachine) MetaMachine.getMachine(test.getLevel(), pos.above())).tank;
        var tray = MetaMachine.getMachine(test.getLevel(), pos.south(2)).getTrait(NotifiableItemStackHandler.class);
        var logic = cell.getRecipeLogic();
        var dynamo = cell.getEnergyContainer();
        var charged = BuiltInRegistries.FLUID.getValue(Identifier.parse("gregtech_chemistry:iron_chromium_energy_storage"));
        input.setFluidInTank(0, new FluidStack(charged, 200));
        logic.findAndHandleRecipe();
        test.assertTrue(logic.isIdle() && input.getFluidInTank(0).getAmount() == 200, "Require a membrane before discharge");
        tray.setStackInSlot(0, BuiltInRegistries.ITEM.getValue(Identifier.parse("gtceu:graphene_ion_membrane")).getDefaultInstance());
        logic.findAndHandleRecipe();
        test.assertTrue(logic.isWorking() && logic.getDuration() == 200 && input.isEmpty(),
                "A charged electrolyte must start one standalone discharge");
        long rate = GTValues.V[GTValues.UEV] / 50;
        long generated = 0;
        for (int i = 0; i < 200; i++) {
            if (i == 100) {
                dynamo.changeEnergy(dynamo.getEnergyCapacity());
                for (int stalled = 0; stalled < 3; stalled++) logic.serverTick();
                test.assertTrue(logic.isWaiting() && logic.getProgress() == i && generated == rate * i,
                        "A full dynamo must hold the unpaid half of the discharge");
                dynamo.changeEnergy(-dynamo.getEnergyStored());
                var socket = pos.above().west().south(2);
                cell.invalidateStructure();
                cell.cycleActiveRecipeType();
                test.assertTrue(cell.isGenerator() && logic.isActive() && logic.getProgress() == i,
                        "An interrupted discharge keeps its mode and the number of ticks already delivered");
                test.getLevel().setBlockAndUpdate(socket,
                        GTMachines.ENERGY_OUTPUT_HATCH[GTValues.HV].get().getBlock().defaultBlockState());
                cell.checkAndFormStructure();
                test.assertTrue(cell.isFormed() && cell.getMaxVoltage() < rate, "Refit with an undersized dynamo");
                logic.serverTick();
                test.assertTrue(logic.isWaiting() && logic.getProgress() == i && cell.getEnergyContainer().getEnergyStored() == 0,
                        "An undersized dynamo cannot take a partial energy tick");
                cell.invalidateStructure();
                test.getLevel().setBlockAndUpdate(socket,
                        GTMachines.ENERGY_OUTPUT_HATCH[GTValues.UV].get().getBlock().defaultBlockState());
                cell.checkAndFormStructure();
                test.assertTrue(cell.isFormed() && cell.getMaxVoltage() >= rate, "Restore the discharge rating");
                dynamo = cell.getEnergyContainer();
            }
            logic.serverTick();
            generated += dynamo.getEnergyStored();
            dynamo.changeEnergy(-dynamo.getEnergyStored());
        }
        var spent = BuiltInRegistries.FLUID.getValue(Identifier.parse("gregtech_chemistry:iron_chromium_energy_release"));
        test.assertTrue(logic.isIdle() && generated == rate * 200 && tray.getStackInSlot(0).getDamageValue() == 1 &&
                        output.getFluidInTank(0).is(spent) && output.getFluidInTank(0).getAmount() == 190,
                "Discharge must return 190 mB, wear the membrane once and generate exactly " + rate * 200 + " EU");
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
                if (total == 1630 && tick == 80) {
                    host.invalidateStructure();
                    level.setBlockAndUpdate(pos.above().east(), Blocks.AIR.defaultBlockState());
                    test.assertTrue(!host.isFormed() && logic.getProgress() == 80 && input.isEmpty(),
                            "Removing a coil cannot clear the cold restart charge");
                    level.setBlockAndUpdate(pos.above().east(), GTBlocks.COIL_CUPRONICKEL.get().defaultBlockState());
                    host.checkAndFormStructure();
                    test.assertTrue(host.isFormed(), "The Heated Reactor must resume after a coil repair");
                }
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
