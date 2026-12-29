// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.chemistry.machine.SemipermeableMembraneHatch;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.machine.multiblock.electric.ElectrochemicalMachine;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Comparator;

/** The two electrode banks are deliberately absent from the combined recipe's ordinary inputs. */
final class SplitBathTest {
    private final GameTestHelper test;
    private final ElectrochemicalMachine bath;
    private final SemipermeableMembraneHatch hatch;
    private final NotifiableFluidTank left, right, extra, outlet;

    static void check(GameTestHelper test, ElectrochemicalMachine bath) {
        var socket = bath.getParts().stream().filter(p -> p.getDefinition() == GTMachines.ENERGY_INPUT_HATCH[GTValues.HV].get())
                .findFirst().orElseThrow().getBlockPos();
        bath.invalidateStructure();
        test.getLevel().setBlockAndUpdate(socket, GTMachines.ENERGY_INPUT_HATCH[GTValues.UEV].get().getBlock().defaultBlockState());
        bath.checkAndFormStructure();
        test.assertTrue(bath.isFormed() && bath.getMaxVoltage() == GTValues.V[GTValues.UEV], "Fit the bath with a UEV supply");
        new SplitBathTest(test, bath).run();
    }

    private SplitBathTest(GameTestHelper test, ElectrochemicalMachine bath) {
        this.test = test;
        this.bath = bath;
        hatch = bath.getParts().stream().filter(SemipermeableMembraneHatch.class::isInstance)
                .map(SemipermeableMembraneHatch.class::cast).findFirst().orElseThrow();
        var tanks = bath.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).sorted(Comparator.comparingInt(p -> p.getBlockPos().getX())).toList();
        left = tanks.get(0).tank;
        outlet = tanks.get(1).tank;
        right = tanks.get(2).tank;
        extra = tanks.get(3).tank;
    }

    private void run() {
        // Two parallel pairs cost 60 EU/t for 400 ticks. Three overclocks leave room for two serial batches.
        var parallel = bath.getParallelHatch().orElseThrow();
        parallel.setCurrentParallel(2);
        bath.setOverclockCountLimit(3);
        bath.setBatchEnabled(true);
        feed(5, 8);
        expect(2, 1, 2, 100, 3840);
        // Three pairs cannot fund a second batch of two, even with spare oxygen on the hydrogen side.
        feed(3, 8);
        extra.setFluidInTank(0, GTMaterials.Oxygen.getFluid(1000));
        expect(2, 1, 1, 50, 3840);
        feed(4, 8);
        outlet.setFluidInTank(0, GTMaterials.Water.getFluid(outlet.getTankCapacity(0) - 3000));
        expect(2, 1, 1, 50, 3840);

        // The ninth overclock can double a one-tick job only when both banks and the membrane can pay.
        parallel.setCurrentParallel(1);
        bath.setOverclockCountLimit(9);
        bath.setBatchEnabled(false);
        feed(2, 2);
        expect(1, 1, 1, 1, 1_966_080);
        feed(2, 4);
        var last = hatch.getInventory().getStackInSlot(0).copy();
        last.setDamageValue(last.getMaxDamage() - 1);
        hatch.getInventory().setStackInSlot(0, last);
        expect(1, 1, 1, 1, 1_966_080);
        feed(2, 4);
        expect(1, 2, 1, 1, 7_864_320);
    }

    private void feed(int oxygen, int hydrogen) {
        hatch.getInventory().setStackInSlot(0, ChemicalHelper.get(GTOTagPrefix.ION_MEMBRANE.get(),
                GTOMaterials.PolousPolyolefinSulfonate.get()));
        left.setFluidInTank(0, GTMaterials.Oxygen.getFluid(1000 * oxygen));
        right.setFluidInTank(0, GTMaterials.Hydrogen.getFluid(1000 * hydrogen));
        extra.setFluidInTank(0, FluidStack.EMPTY);
        outlet.setFluidInTank(0, FluidStack.EMPTY);
    }

    private void expect(int parallel, int subtick, int batch, int ticks, long eut) {
        var power = bath.getEnergyContainer();
        power.changeEnergy(power.getEnergyCapacity());
        long stored = power.getEnergyStored();
        int pairs = parallel * subtick * batch;
        int oxygen = left.getFluidInTank(0).getAmount() - pairs * 1000;
        int hydrogen = right.getFluidInTank(0).getAmount() - pairs * 2000;
        int spare = extra.getFluidInTank(0).getAmount();
        int water = outlet.getFluidInTank(0).getAmount() + pairs * 1000;
        var membrane = hatch.getInventory().getStackInSlot(0);
        int damage = membrane.getDamageValue() + (pairs == 1 ? 1 : 2);
        boolean breaks = damage == membrane.getMaxDamage();
        var logic = bath.getRecipeLogic();
        logic.findAndHandleRecipe();
        var job = logic.getLastRecipe();
        test.assertTrue(logic.isWorking() && job != null && job.parallels == parallel && job.subtickParallels == subtick
                        && job.batchParallels == batch && job.duration == ticks && job.getInputEUt().getTotalEU() == eut,
                "Expected " + parallel + " parallel × " + subtick + " subtick × " + batch + " serial pairs at "
                        + eut + " EU/t for " + ticks + " ticks, got " + (job == null ? logic.getBestFailureReason() :
                        job.getTotalRuns() + " pairs at " + job.getInputEUt().getTotalEU() + " EU/t for " + job.duration));
        for (int i = 0; i < ticks; i++) logic.serverTick();
        var after = hatch.getInventory().getStackInSlot(0);
        test.assertTrue(logic.isIdle() && stored - power.getEnergyStored() == ticks * eut
                        && left.getFluidInTank(0).getAmount() == oxygen && right.getFluidInTank(0).getAmount() == hydrogen
                        && extra.getFluidInTank(0).getAmount() == spare && outlet.getFluidInTank(0).is(GTMaterials.Water.getFluid())
                        && outlet.getFluidInTank(0).getAmount() == water && (breaks ? after.isEmpty() : after.getDamageValue() == damage),
                "Each of " + pairs + " pairs must pay both banks, wear and energy once and return exactly one bucket");
    }
}
