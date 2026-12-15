// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/water/FlocculationPurificationUnitMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's purification unit.
package dev.gtoceum.core.common.machine.multiblock.water;

import dev.gtoceum.core.common.data.GTOMaterials;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;

/**
 * Grade 3, Flocculation: every second of the cycle it takes all the polyaluminium chloride in its hatches. Each full
 * 100,000 mB taken over the cycle adds 10% to the success chance, up to 100%, and any remainder halves the chance for
 * every tenth of 100,000 mB. It gives back as much flocculation waste solution as it took.
 */
public final class FlocculationPurificationUnitMachine extends WaterPurificationUnitMachine {

    public static final long CHEMICAL_PER_LEVEL = 100000;

    @SaveField
    private long inputCount;
    /** The polyaluminium chloride taken this cycle, which is also the waste solution it gives back. */
    @SaveField
    private long outputCount;

    public FlocculationPurificationUnitMachine(BlockEntityCreationInfo info) {
        super(info, 4);
    }

    @Override
    void onCycleTick() {
        if (getOffsetTimer() % 20 == 0) {
            var chloride = GTOMaterials.PolyAluminiumChloride.getFluid();
            long amount = fluidAmount(chloride);
            if (inputFluid(chloride, amount)) outputCount += amount;
        }
    }

    /** The chloride taken this cycle. */
    public long getChlorideTaken() {
        return outputCount;
    }

    public void setChlorideTaken(long amount) {
        outputCount = amount;
    }

    @Override
    public double getSuccessChance() {
        double chance = Math.min(100, outputCount / CHEMICAL_PER_LEVEL * 10);
        long overflow = outputCount % CHEMICAL_PER_LEVEL;
        if (overflow > 0) chance *= Math.pow(2, -10.0 * overflow / CHEMICAL_PER_LEVEL);
        return chance;
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        outputFluid(GTOMaterials.FlocculationWasteSolution.getFluid(), outputCount);
        long output = inputCount * 9 / 10;
        if (Math.random() * 100 < getSuccessChance()) {
            outputFluid(WaterPurificationPlantMachine.grade(3), output);
        } else {
            outputFluid(WaterPurificationPlantMachine.grade(2), output);
        }
    }

    @Override
    long prepareRecipe() {
        eut = 0;
        outputCount = 0;
        inputCount = Math.min(parallel(), fluidAmount(WaterPurificationPlantMachine.grade(2)));
        if (inputCount > 0) {
            recipe = cycle().inputFluids(stack(WaterPurificationPlantMachine.grade(2), inputCount)).build();
            if (matchRecipe(recipe)) calculateVoltage(inputCount);
        }
        return eut;
    }
}
