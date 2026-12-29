// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.chemistry.machine.LargeReactorMachine;
import cc.aoii.chemistry.machine.ReactorLogic;
import cc.aoii.chemistry.material.OrganicCompounds;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/** Feed actual products back through the machine and require a distinct, paid order in each direction. */
final class ReactorCyclesTest {
    private ReactorCyclesTest() {}

    static void check(GameTestHelper h) {
        var ester = new BlockPos(1, 2, 1);
        var peroxide = new BlockPos(1, 2, 4);
        var gas = new BlockPos(4, 2, 2);
        h.setBlock(ester, GTMachines.CHEMICAL_REACTOR[GTValues.MV].get().getBlock());
        h.setBlock(peroxide, GTMachines.CHEMICAL_REACTOR[GTValues.HV].get().getBlock());
        h.setBlock(gas, GTMultiMachines.LARGE_CHEMICAL_REACTOR.get().getBlock());
        h.runAfterDelay(2, () -> {
            ester(h, (SimpleTieredMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(ester)));
            peroxide(h, (SimpleTieredMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(peroxide)));
            gas(h, (LargeReactorMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(gas)));
            h.succeed();
        });
    }

    private static void ester(GameTestHelper h, SimpleTieredMachine machine) {
        var logic = (ReactorLogic) machine.getRecipeLogic();
        var alcohol = GTMaterials.Methanol.getFluid(1000);
        var acid = GTMaterials.AceticAcid.getFluid(1000);
        machine.importFluids.setFluidInTank(0, alcohol.copy());
        machine.importFluids.setFluidInTank(1, acid.copy());
        machine.importItems.setStackInSlot(0, IntCircuitBehaviour.stack(1));
        logic.setRecipeLocked(true);
        run(h, machine, "methyl_acetate");
        h.assertTrue(machine.importFluids.isEmpty() &&
                        ItemStack.matches(machine.importItems.getStackInSlot(0), IntCircuitBehaviour.stack(1)),
                "Esterification must pay both feeds and keep the selector");
        machine.importFluids.setFluidInTank(0, take(h, machine, 0, GTMaterials.MethylAcetate.getFluid(1000)));
        machine.importFluids.setFluidInTank(1, take(h, machine, 1, GTMaterials.Water.getFluid(1000)));
        var base = ChemicalHelper.get(TagPrefix.dust, GTMaterials.SodiumHydroxide, 1);
        machine.importItems.setStackInSlot(0, IntCircuitBehaviour.stack(2));
        machine.importItems.setStackInSlot(1, base.copy());
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isIdle() && !machine.importFluids.isEmpty(), "A new selector cannot reverse a lock");
        logic.setRecipeLocked(false);
        machine.importItems.setStackInSlot(1, ItemStack.EMPTY);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isIdle(), "The reverse charge needs the caustic aid");
        machine.importItems.setStackInSlot(1, base.copy());
        run(h, machine, "acetic_acid_from_methyl_acetate");
        take(h, machine, 0, alcohol);
        take(h, machine, 1, acid);
        h.assertTrue(machine.importFluids.isEmpty() && ItemStack.matches(machine.importItems.getStackInSlot(1), base)
                        && ItemStack.matches(machine.importItems.getStackInSlot(0), IntCircuitBehaviour.stack(2)),
                "Hydrolysis must keep one aid and its selector");
    }

    private static void peroxide(GameTestHelper h, SimpleTieredMachine machine) {
        var bath = OrganicCompounds.Anthracene.getFluid(1000);
        var quinone = OrganicCompounds.Ethylanthraquinone.getFluid(1000);
        var carrier = quinone.copy();
        for (int cycle = 0; cycle < 2; cycle++) {
            machine.importFluids.setFluidInTank(0, carrier);
            machine.importFluids.setFluidInTank(1, GTMaterials.Hydrogen.getFluid(2000));
            run(h, machine, "ethylanthrahydroquinone");
            var reduced = take(h, machine, 0, OrganicCompounds.Ethylanthrahydroquinone.getFluid(1000));
            h.assertTrue(machine.exportFluids.isEmpty() && machine.importFluids.getFluidInTank(0).isEmpty()
                            && machine.importFluids.getFluidInTank(1).isEmpty(),
                    "Hydrogenation transfers the entire carrier into one tank");
            machine.importFluids.setFluidInTank(0, reduced);
            machine.importFluids.setFluidInTank(1, GTMaterials.Oxygen.getFluid(2000));
            if (cycle == 0) {
                machine.importFluids.setFluidInTank(2, OrganicCompounds.Anthracene.getFluid(999));
                machine.getRecipeLogic().findAndHandleRecipe();
                h.assertTrue(machine.getRecipeLogic().isIdle() && machine.importFluids.getFluidInTank(2).getAmount() == 999,
                        "A 999 mB charge cannot prime the bath");
                machine.importFluids.setFluidInTank(2, bath.copy());
            }
            run(h, machine, "hydrogen_peroxide");
            take(h, machine, 0, GTMaterials.HydrogenPeroxide.getFluid(1000));
            carrier = take(h, machine, 1, quinone);
            h.assertTrue(FluidStack.matches(machine.importFluids.getFluidInTank(2), bath)
                            && machine.importFluids.getFluidInTank(0).isEmpty() && machine.importFluids.getFluidInTank(1).isEmpty(),
                    "The same bath must remain available for the next cycle");
        }
    }

    private static FluidStack take(GameTestHelper h, SimpleTieredMachine machine, int slot, FluidStack expected) {
        var stack = machine.exportFluids.getFluidInTank(slot).copy();
        h.assertTrue(FluidStack.matches(stack, expected), "Tank " + slot + " expected " + expected + ", got " + stack);
        machine.exportFluids.setFluidInTank(slot, FluidStack.EMPTY);
        return stack;
    }

    private static void run(GameTestHelper h, SimpleTieredMachine machine, String path) {
        run(h, machine.getRecipeLogic(), machine.energyContainer, "chemical_reactor/" + path);
    }

    private static void run(GameTestHelper h, RecipeLogic logic, IEnergyContainer energy, String path) {
        energy.changeEnergy(energy.getEnergyCapacity());
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking() && logic.getLastOriginRecipe().id.getPath().equals(path),
                "Expected " + path + " to start, got " + logic.getBestFailureReason());
        int ticks = logic.getMaxProgress();
        long demand = logic.getLastRecipe().getInputEUt().getTotalEU();
        for (int i = 0; i < ticks; i++) {
            energy.changeEnergy(energy.getEnergyCapacity());
            logic.serverTick();
            h.assertTrue(energy.getEnergyCapacity() - energy.getEnergyStored() == demand && demand > 0,
                    "Pay the indicated EU on each tick of " + path);
        }
        h.assertTrue(ticks > 0 && logic.isIdle(), "Deliver one " + path + " charge");
    }

    private static void gas(GameTestHelper h, LargeReactorMachine reactor) {
        LargeReactorTest.assemble(h, reactor, GTValues.HV, true);
        var logic = (ReactorLogic) reactor.getRecipeLogic();
        var items = LargeReactorTest.bus(reactor, IO.IN).getInventory().storage;
        var in = ports(reactor, IO.IN);
        var out = ports(reactor, IO.OUT);
        h.assertTrue(in.size() == 2 && out.size() == 2, "Each gas must use a separate port");
        var methane = GTMaterials.Methane.getFluid(1000);
        var water = GTMaterials.Water.getFluid(1000);
        in.getFirst().tank.setFluidInTank(0, methane.copy());
        in.getLast().tank.setFluidInTank(0, water.copy());
        items.setStackInSlot(0, IntCircuitBehaviour.stack(23));
        logic.setTargets(760, 600);
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isIdle() && in.stream().noneMatch(port -> port.tank.isEmpty()),
                "Methanation settings must not admit steam reforming");
        logic.setTargets(1250, 100);
        run(h, logic, reactor.getEnergyContainer(), "large_chemical_reactor/steam_reforming");
        in.getFirst().tank.setFluidInTank(0, collect(h, out, GTMaterials.Hydrogen.getFluid(6000)));
        in.getLast().tank.setFluidInTank(0, collect(h, out, GTMaterials.CarbonMonoxide.getFluid(1000)));
        items.setStackInSlot(0, IntCircuitBehaviour.stack(24));
        logic.setTargets(760, 600);
        run(h, logic, reactor.getEnergyContainer(), "large_chemical_reactor/methane_shortcut");
        collect(h, out, methane);
        collect(h, out, water);
        h.assertTrue(in.stream().allMatch(port -> port.tank.isEmpty()) && out.stream().allMatch(port -> port.tank.isEmpty()),
                "No residual gas or water after the two paid directions");
    }

    private static List<FluidHatchPartMachine> ports(LargeReactorMachine reactor, IO side) {
        return reactor.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(port -> port.tank.getHandlerIO() == side).toList();
    }

    private static FluidStack collect(GameTestHelper h, List<FluidHatchPartMachine> ports, FluidStack expected) {
        for (var port : ports) {
            var stack = port.tank.getFluidInTank(0).copy();
            if (!FluidStack.matches(stack, expected)) continue;
            port.tank.setFluidInTank(0, FluidStack.EMPTY);
            return stack;
        }
        h.fail("Missing gas cycle product " + expected);
        return FluidStack.EMPTY;
    }
}
