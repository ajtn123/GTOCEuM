// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.chemistry.item.ChemicalForms;
import cc.aoii.chemistry.machine.LargeReactorMachine;
import cc.aoii.chemistry.machine.ReactorLogic;
import cc.aoii.chemistry.material.InorganicCompounds;
import cc.aoii.chemistry.material.OrganicCompounds;
import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.MaintenanceHatchPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/** Run the factory's MV Solvay line, then keep a locked recipe across the HV retrofit. */
final class LargeReactorTest {
    private LargeReactorTest() {}

    /** The gas cycle uses two inlets and two outlets. The MV workshop needs a third inlet for water. */
    static List<BlockPos> assemble(LargeReactorMachine reactor, int tier, boolean lined) {
        var level = reactor.getLevel();
        reactor.setFrontFacing(Direction.NORTH);
        var front = reactor.getBlockPos();
        var pipe = front.south();
        var ports = new ArrayList<>(List.of(GTMachines.ITEM_IMPORT_BUS[tier], GTMachines.ITEM_EXPORT_BUS[tier],
                GTMachines.FLUID_IMPORT_HATCH[tier], GTMachines.FLUID_EXPORT_HATCH[tier],
                GTMachines.ENERGY_INPUT_HATCH[tier], GTMachines.MAINTENANCE_HATCH,
                GTMachines.FLUID_IMPORT_HATCH[tier], GTMachines.FLUID_EXPORT_HATCH[tier]));
        if (!lined) ports.add(GTMachines.FLUID_IMPORT_HATCH[tier]);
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
        form(reactor, lined ? 0 : walls.size(), !lined);
        for (var part : reactor.getParts()) {
            if (part instanceof MaintenanceHatchPartMachine hatch) hatch.setMaintenanceProblems((byte) 63);
        }
        return walls;
    }

    static void check(GameTestHelper h, LargeReactorMachine reactor) {
        var level = h.getLevel();
        var pipe = reactor.getBlockPos().south();
        var walls = assemble(reactor, GTValues.MV, false);
        h.assertTrue(walls.size() == 15, "The MV factory reserves 15 steel walls and nine ports");
        var logic = (ReactorLogic) reactor.getRecipeLogic();
        bicarbonate(h, reactor, logic);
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
        var outlets = ports(reactor, IO.OUT);
        h.assertTrue(outlets.size() == 2, "Both MV outlets must be available");
        var gas = outlets.getFirst().tank;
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
        for (var out : outlets) out.tank.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
        for (int i = 0; i < 500 && !logic.isWaiting(); i++) tick(reactor);
        h.assertTrue(logic.isWaiting() && logic.getProgress() == logic.getMaxProgress()
                        && products.getStackInSlot(0).isEmpty(), "A newly blocked gas outlet must also hold the solids");
        gas.setFluidInTank(0, FluidStack.EMPTY);
        tick(reactor);
        h.assertTrue(logic.isIdle() && products.getStackInSlot(0).getCount() == 8
                        && gas.getFluidInTank(0).is(GTMaterials.CarbonDioxide.getFluid())
                        && gas.getFluidInTank(0).getAmount() == 4000, "Deliver the four batches once");

        var powerPos = reactor.getParts().stream().filter(part ->
                PartAbility.INPUT_ENERGY.isApplicable(part.getDefinition().getBlock())).findFirst().orElseThrow().getBlockPos();
        reactor.invalidateStructure();
        level.setBlockAndUpdate(powerPos, GTMachines.ENERGY_INPUT_HATCH[GTValues.HV].get().getBlock().defaultBlockState());
        for (int i = 0; i < walls.size(); i++) {
            var block = switch (i) {
                case 11 -> GTMachines.FLUID_EXPORT_HATCH[GTValues.MV].get().getBlock();
                case 12 -> GTMachines.FLUID_EXPORT_HATCH[GTValues.HV].get().getBlock();
                case 13, 14 -> GTMachines.FLUID_IMPORT_HATCH[GTValues.HV].get().getBlock();
                default -> GTBlocks.CASING_PTFE_INERT.get();
            };
            level.setBlockAndUpdate(walls.get(i), block.defaultBlockState());
        }
        form(reactor, 0, true);
        h.assertTrue(tanks(reactor, IO.IN).equals(List.of(32000, 32000, 32000, 64000, 64000))
                        && tanks(reactor, IO.OUT).equals(List.of(32000, 32000, 32000, 64000)),
                "The HV factory needs five separate feed tanks and four product tanks");
        reactor.invalidateStructure();
        level.setBlockAndUpdate(pipe, GTBlocks.CASING_POLYTETRAFLUOROETHYLENE_PIPE.get().defaultBlockState());
        form(reactor, 0, false);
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
        form(reactor, 1, false);
        tick(reactor);
        h.assertTrue(progress > 0 && logic.isWaiting() && logic.getProgress() == progress,
                "One exposed wall must suspend the saved lined batch");
        reactor.invalidateStructure();
        level.setBlockAndUpdate(walls.getFirst(), GTBlocks.CASING_PTFE_INERT.get().defaultBlockState());
        form(reactor, 0, false);
        for (int i = 0; i < 500 && !logic.isIdle(); i++) tick(reactor);
        int delivered = ports(reactor, IO.OUT).stream().map(port -> port.tank.getFluidInTank(0))
                .filter(stack -> stack.is(GTMaterials.CarbonDioxide.getFluid())).mapToInt(FluidStack::getAmount).sum();
        h.assertTrue(logic.isIdle() && logic.getLockedRecipe() != null && products.getStackInSlot(0).getCount() == 10
                        && delivered == 5000, "Relining must resume without new inputs");

        logic.setRecipeLocked(false);
        logic.setTargets(0, 0);
        products.setStackInSlot(0, ItemStack.EMPTY);
        feed.setStackInSlot(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Platinum));
        fourProducts(h, reactor, logic, "chloroplatinic_acid", List.of(GTMaterials.AquaRegia.getFluid(9000)),
                InorganicCompounds.ChloroplatinicAcid.getFluid(1000), GTMaterials.NitrogenDioxide.getFluid(3000),
                GTMaterials.Water.getFluid(3000), GTMaterials.Hydrogen.getFluid(1000));
        feed.setStackInSlot(0, ChemicalHelper.get(ChemicalForms.CATALYST, GTMaterials.Zinc));
        feed.setStackInSlot(1, ChemicalHelper.get(TagPrefix.dust, OrganicCompounds.SodiumEthylate, 18));
        fourProducts(h, reactor, logic, "dietoxythiophene", List.of(OrganicCompounds.Perbromothiophene.getFluid(1000),
                        GTMaterials.AceticAcid.getFluid(1000), GTMaterials.Water.getFluid(1000), GTMaterials.Oxygen.getFluid(1000)),
                OrganicCompounds.Dietoxythiophene.getFluid(1000), InorganicCompounds.HydrobromicAcid.getFluid(2000),
                GTMaterials.CarbonDioxide.getFluid(2000), GTMaterials.Hydrogen.getFluid(2000));
        h.assertTrue(ItemStack.matches(products.getStackInSlot(0),
                ChemicalHelper.get(TagPrefix.dust, InorganicCompounds.SodiumBromide, 4)), "Recover the solid coproduct");
    }

    private static List<Integer> tanks(LargeReactorMachine reactor, IO side) {
        return ports(reactor, side).stream().map(hatch -> hatch.tank.getTankCapacity(0)).sorted().toList();
    }

    private static void fourProducts(GameTestHelper h, LargeReactorMachine reactor, ReactorLogic logic, String name,
                                     List<FluidStack> feeds, FluidStack... products) {
        logic.resetRecipeLogic();
        var in = ports(reactor, IO.IN);
        var out = ports(reactor, IO.OUT);
        for (var outlet : out) outlet.tank.setFluidInTank(0, FluidStack.EMPTY);
        for (int i = 0; i < feeds.size(); i++) in.get(i).tank.setFluidInTank(0, feeds.get(i));
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking() && logic.getLastRecipe().id.equals(GtoceumCore.id("large_chemical_reactor/" + name))
                        && in.stream().allMatch(port -> port.tank.isEmpty()), "Pay for one lined batch of " + name);
        for (int i = 0; i < 600 && !logic.isIdle(); i++) tick(reactor);
        h.assertTrue(logic.isIdle(), "The four outlets must accept " + name);
        for (var product : products) {
            h.assertTrue(out.stream().anyMatch(port -> FluidStack.matches(product, port.tank.getFluidInTank(0))),
                    "Missing " + product + " after " + name);
        }
    }

    static List<FluidHatchPartMachine> ports(LargeReactorMachine reactor, IO side) {
        return reactor.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(port -> port.tank.getHandlerIO() == side).toList();
    }

    private static void bicarbonate(GameTestHelper h, LargeReactorMachine reactor, ReactorLogic logic) {
        var in = ports(reactor, IO.IN);
        var items = bus(reactor, IO.IN).getInventory().storage;
        var out = bus(reactor, IO.OUT).getInventory().storage;
        h.assertTrue(in.size() == 3, "The MV workshop needs three distinct reagents");
        items.setStackInSlot(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Salt, 2));
        in.get(0).tank.setFluidInTank(0, GTMaterials.CarbonDioxide.getFluid(1000));
        in.get(1).tank.setFluidInTank(0, GTMaterials.Ammonia.getFluid(1000));
        in.get(2).tank.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
        logic.setTargets(350, 300);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking() && logic.getLastRecipe().id.equals(
                        GTCEu.id("large_chemical_reactor/sodium_bicarbonate_from_salt")) && logic.getMaxProgress() == 475
                        && items.getStackInSlot(0).isEmpty() && in.stream().allMatch(port -> port.tank.isEmpty()),
                "Pay for one bicarbonate batch at the steel pressure limit");
        var power = reactor.getEnergyContainer();
        for (int i = 0; i < 475; i++) {
            tick(reactor);
            h.assertTrue(power.getEnergyCapacity() - power.getEnergyStored() == 98,
                    "The steel bicarbonate charge must draw 98 EU on every tick");
        }
        h.assertTrue(logic.isIdle() && ItemStack.matches(out.getStackInSlot(0),
                        ChemicalHelper.get(TagPrefix.dust, GTMaterials.AmmoniumChloride, 2))
                        && ItemStack.matches(out.getStackInSlot(1),
                        ChemicalHelper.get(TagPrefix.dust, GTMaterials.SodiumBicarbonate, 6)),
                "Recover both Solvay intermediates in order");
        out.setStackInSlot(0, ItemStack.EMPTY);
        out.setStackInSlot(1, ItemStack.EMPTY);
        logic.resetRecipeLogic();
    }

    private static void form(LargeReactorMachine reactor, int steelWalls, boolean steelPipe) {
        reactor.checkAndFormStructure();
        if (!reactor.isFormed() || reactor.shell().steelWalls() != steelWalls || reactor.shell().steelPipe() != steelPipe) {
            throw new IllegalStateException("Unexpected reactor hardware " + reactor.shell() +
                    " at " + reactor.getBlockPos() + " " + reactor.getDefaultPatternState().getErrors());
        }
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
