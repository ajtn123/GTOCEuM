// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/water/ResidualDecontaminantDegasserPurificationUnitMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's purification unit. The requested fluid line is
//   left out; the degassing control hatch's signal names it. The signal is drawn when the cycle starts, and goes off
//   when it is broken off.
package dev.gtoceum.core.common.machine.multiblock.water;

import cc.aoii.chemistry.machine.water.Purification;
import cc.aoii.chemistry.machine.water.TreatmentSupplies;
import dev.gtoceum.core.common.machine.multiblock.part.IndicatorHatchPartMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Grade 7, Residual Decontaminant Degasser: each cycle the degassing control hatch gives a random signal from 0 to 14
 * that names one fluid (or none, for 12 and 14). Every second the unit takes all the fluids in its input hatches but
 * the grade 6 water; the run succeeds if it got at least the named fluid's amount and nothing else.
 */
public final class ResidualDecontaminantDegasserPurificationUnitMachine extends WaterPurificationUnitMachine {

    @SaveField
    private long inputCount;
    @SaveField
    private boolean successful;
    @SaveField
    private boolean failed;
    @SaveField
    private FluidStack fluidStack = FluidStack.EMPTY;

    public ResidualDecontaminantDegasserPurificationUnitMachine(BlockEntityCreationInfo info) {
        super(info, Purification.Stage.DEGASSING.powerFactor());
    }

    /** The fluid a signal names; empty for 12 and 14. */
    public static FluidStack requested(int signal) {
        return TreatmentSupplies.degassingFluid(signal);
    }

    public FluidStack getRequested() {
        return fluidStack;
    }

    public void setRequested(FluidStack fluidStack) {
        this.fluidStack = fluidStack;
    }

    @Override
    protected void addReadouts(List<Component> lines) {
        lines.add(Component.translatable("gtoceum_core.machine.water_purification_unit.fluid", fluidStack.isEmpty() ?
                Component.translatable("gtoceum_core.machine.water_purification_unit.no_fluid") :
                Component.translatable("gtoceum_core.machine.water_purification_unit.amount",
                        fluidStack.getHoverName(), fluidStack.getAmount())));
    }

    @Override
    public double getSuccessChance() {
        return successful && !failed ? 100 : 0;
    }

    private void signal(int signal) {
        for (var part : getParts()) {
            if (part instanceof IndicatorHatchPartMachine indicator) {
                indicator.setRedstoneSignalOutput(signal);
                return;
            }
        }
    }

    @Override
    void onLogicReset() {
        signal(0);
    }

    @Override
    public boolean beforeWorking(@Nullable GTRecipe recipe) {
        if (!super.beforeWorking(recipe)) return false;
        int signal = (int) (Math.random() * 15);
        signal(signal);
        fluidStack = requested(signal);
        return true;
    }

    @Override
    void onCycleTick() {
        if (!failed && getOffsetTimer() % 20 == 0) degas();
    }

    /** A second of the cycle: takes every fluid but the grade 6 water and checks it against the request. */
    public void degas() {
        var water = WaterPurificationPlantMachine.grade(6);
        Map<Fluid, Long> held = new LinkedHashMap<>();
        for (var handler : getCapabilitiesFlat(IO.IN, FluidRecipeCapability.CAP)) {
            for (Object content : handler.getContents()) {
                if (content instanceof FluidStack stack && !stack.isEmpty() && stack.getFluid() != water) {
                    held.merge(stack.getFluid(), (long) stack.getAmount(), Long::sum);
                }
            }
        }
        long supplied = fluidStack.isEmpty() ? 0 : held.getOrDefault(fluidStack.getFluid(), 0L);
        var check = Purification.degas(fluidStack.getAmount(), supplied, held.size());
        if (check == Purification.GasCheck.CLEAN) successful = true;
        if (check == Purification.GasCheck.CONTAMINATED) failed = true;
        held.forEach(this::inputFluid);
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        signal(0);
        if (successful && !failed) {
            outputFluid(WaterPurificationPlantMachine.grade(7), Purification.output(inputCount));
        }
    }

    @Override
    long prepareRecipe() {
        eut = 0;
        successful = false;
        failed = false;
        inputCount = Math.min(parallel(), fluidAmount(WaterPurificationPlantMachine.grade(6)));
        if (inputCount > 0) {
            recipe = cycle().inputFluids(stack(WaterPurificationPlantMachine.grade(6), inputCount)).build();
            if (matchRecipe(recipe)) calculateVoltage(inputCount);
        }
        return eut;
    }
}
