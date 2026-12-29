// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.chemistry.machine.LargeReactorMachine;
import cc.aoii.chemistry.machine.ReactorLogic;
import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/** Run the same locked recipe in both shells with real MV ports. */
final class LargeReactorTest {
    private LargeReactorTest() {}

    /** A second pair of fluid ports lets the lined vessel return both synthesis gas components. */
    static List<BlockPos> assemble(GameTestHelper h, LargeReactorMachine reactor, int tier, boolean lined) {
        var level = h.getLevel();
        reactor.setFrontFacing(Direction.NORTH);
        var front = reactor.getBlockPos();
        var pipe = front.south();
        var ports = new ArrayList<>(List.of(GTMachines.ITEM_IMPORT_BUS[tier], GTMachines.ITEM_EXPORT_BUS[tier],
                GTMachines.FLUID_IMPORT_HATCH[tier], GTMachines.FLUID_EXPORT_HATCH[tier],
                GTMachines.ENERGY_INPUT_HATCH[tier], GTMachines.AUTO_MAINTENANCE_HATCH));
        if (lined) {
            ports.add(GTMachines.FLUID_IMPORT_HATCH[tier]);
            ports.add(GTMachines.FLUID_EXPORT_HATCH[tier]);
        }
        var walls = new ArrayList<BlockPos>();
        int next = 0;
        for (var mutable : BlockPos.betweenClosed(front.offset(-1, -1, 0), front.offset(1, 1, 2))) {
            var pos = mutable.immutable();
            if (pos.equals(front)) continue;
            if (pos.equals(pipe)) {
                var material = lined ? GTBlocks.CASING_POLYTETRAFLUOROETHYLENE_PIPE : GTBlocks.CASING_STEEL_PIPE;
                level.setBlockAndUpdate(pos, material.get().defaultBlockState());
            } else if (pos.equals(pipe.above())) {
                level.setBlockAndUpdate(pos, GTBlocks.COIL_CUPRONICKEL.get().defaultBlockState());
            } else if (next < ports.size()) {
                level.setBlockAndUpdate(pos, ports.get(next++).get().getBlock().defaultBlockState());
            } else {
                var material = lined ? GTBlocks.CASING_PTFE_INERT : GTBlocks.CASING_STEEL_SOLID;
                level.setBlockAndUpdate(pos, material.get().defaultBlockState());
                walls.add(pos);
            }
        }
        form(h, reactor, lined ? 0 : walls.size(), !lined);
        return walls;
    }

    static void check(GameTestHelper h, LargeReactorMachine reactor) {
        var level = h.getLevel();
        var pipe = reactor.getBlockPos().south();
        var walls = assemble(h, reactor, GTValues.MV, false);
        var logic = (ReactorLogic) reactor.getRecipeLogic();
        var poly = ChemistryCatalogTest.recipe(h, GTRecipeTypes.LARGE_CHEMICAL_RECIPES,
                GtoceumCore.id("large_chemical_reactor/polyethylene_from_oxygen"));
        logic.setTargets(600, 300);
        var prepared = logic.prepareRecipe(poly);
        h.assertTrue(prepared != null && RecipeHelper.checkConditions(prepared, logic).isSuccess(),
                "The fitted coil supplies 600 K to the steel polyethylene route without an external heater");
        var bulk = ChemistryCatalogTest.recipe(h, GTRecipeTypes.LARGE_CHEMICAL_RECIPES,
                GTCEu.id("large_chemical_reactor/polyethylene_from_tetrachloride_oxygen"));
        logic.setTargets(0, 0);
        h.assertTrue(logic.prepareRecipe(bulk) == null, "The dedicated bulk route still needs PTFE");
        var feed = bus(reactor, IO.IN).getInventory().storage;
        var products = bus(reactor, IO.OUT).getInventory().storage;
        var gas = reactor.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(p -> p.tank.getHandlerIO() == IO.OUT)
                .findFirst().orElseThrow().tank;
        var magnesite = ChemicalHelper.get(TagPrefix.dust, GTMaterials.Magnesite, 20);
        feed.setStackInSlot(0, magnesite.copy());
        logic.setRecipeLocked(true);
        logic.setTargets(1600, 100);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isIdle() && feed.getStackInSlot(0).getCount() == 20, "Exposed steel caps heat");
        logic.setTargets(0, 0);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking() && logic.getLockedRecipe() != null && logic.getLastRecipe().parallels == 4
                        && logic.getLastRecipe().data.getIntOr("vessel_kelvin", 0) == 1400
                        && feed.getStackInSlot(0).isEmpty(), "Pay once for four steel charges");
        gas.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
        for (int i = 0; i < 500 && !logic.isWaiting(); i++) tick(reactor);
        h.assertTrue(logic.isWaiting() && logic.getProgress() == logic.getMaxProgress()
                        && products.getStackInSlot(0).isEmpty(), "A newly blocked gas outlet must also hold the solids");
        gas.setFluidInTank(0, FluidStack.EMPTY);
        tick(reactor);
        h.assertTrue(logic.isIdle() && products.getStackInSlot(0).getCount() == 8
                        && gas.getFluidInTank(0).is(GTMaterials.CarbonDioxide.getFluid())
                        && gas.getFluidInTank(0).getAmount() == 4000, "Deliver the four batches once");

        reactor.invalidateStructure();
        for (var wall : walls) level.setBlockAndUpdate(wall, GTBlocks.CASING_PTFE_INERT.get().defaultBlockState());
        form(h, reactor, 0, true);
        reactor.invalidateStructure();
        level.setBlockAndUpdate(pipe, GTBlocks.CASING_POLYTETRAFLUOROETHYLENE_PIPE.get().defaultBlockState());
        form(h, reactor, 0, false);
        h.assertTrue(logic.prepareRecipe(bulk) != null, "The same bulk route must unlock when lined");
        feed.setStackInSlot(0, magnesite.copyWithCount(5));
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking() && logic.getLastRecipe().data.getIntOr("vessel_kelvin", 0) == 1600
                        && feed.getStackInSlot(0).isEmpty(), "A relined vessel must requote the locked recipe");
        tick(reactor);
        int progress = logic.getProgress();
        var registry = level.registryAccess();
        var saved = logic.getSyncDataHolder().serializeNBT(registry);
        reactor.invalidateStructure();
        logic.resetRecipeLogic();
        logic.getSyncDataHolder().deserializeNBT(registry, saved);
        level.setBlockAndUpdate(walls.getFirst(), GTBlocks.CASING_STEEL_SOLID.get().defaultBlockState());
        form(h, reactor, 1, false);
        tick(reactor);
        h.assertTrue(progress > 0 && logic.isWaiting() && logic.getProgress() == progress,
                "One exposed wall must suspend the saved lined batch");
        reactor.invalidateStructure();
        level.setBlockAndUpdate(walls.getFirst(), GTBlocks.CASING_PTFE_INERT.get().defaultBlockState());
        form(h, reactor, 0, false);
        for (int i = 0; i < 500 && !logic.isIdle(); i++) tick(reactor);
        h.assertTrue(logic.isIdle() && logic.getLockedRecipe() != null && products.getStackInSlot(0).getCount() == 10
                        && gas.getFluidInTank(0).getAmount() == 5000, "Relining must resume without new inputs");
    }

    private static void form(GameTestHelper h, LargeReactorMachine reactor, int steelWalls, boolean steelPipe) {
        reactor.checkAndFormStructure();
        h.assertTrue(reactor.isFormed() && reactor.shell().steelWalls() == steelWalls
                        && reactor.shell().steelPipe() == steelPipe,
                "Unexpected reactor hardware " + reactor.getDefaultPatternState().getErrors());
        reactor.getEnergyContainer().changeEnergy(reactor.getEnergyContainer().getEnergyCapacity());
    }

    static ItemBusPartMachine bus(LargeReactorMachine reactor, IO io) {
        return reactor.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast).filter(bus -> bus.getInventory().getHandlerIO() == io)
                .findFirst().orElseThrow();
    }

    private static void tick(LargeReactorMachine reactor) {
        reactor.getEnergyContainer().changeEnergy(reactor.getEnergyContainer().getEnergyCapacity());
        reactor.getRecipeLogic().serverTick();
    }
}
