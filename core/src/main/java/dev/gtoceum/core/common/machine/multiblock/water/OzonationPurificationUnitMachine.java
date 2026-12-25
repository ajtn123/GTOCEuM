// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/water/OzonationPurificationUnitMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's purification unit.
// - The boosting water is an input of the cycle's recipe. A cycle that cannot start leaves it in the hatches.
package dev.gtoceum.core.common.machine.multiblock.water;

import dev.gtoceum.core.common.data.GTOMaterials;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;

import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Grade 2, Ozonation: it treats grade 1 water with 1 mB of ozone per 10,000 mB. The more ozone it holds, the likelier
 * the run succeeds, up to 80% at about 1,020,000 mB, plus 15% or 20% for spending grade 2 or 3 water; above
 * 1,024,000 mB of ozone it explodes.
 */
public final class OzonationPurificationUnitMachine extends WaterPurificationUnitMachine {

    public static final long OZONE_LIMIT = 1024000;

    @SaveField
    private int chance;

    public OzonationPurificationUnitMachine(BlockEntityCreationInfo info) {
        super(info, 2);
    }

    @Override
    public double getSuccessChance() {
        return chance;
    }

    @Override
    long prepareRecipe() {
        eut = 0;
        var ozone = GTOMaterials.Ozone.getFluid();
        long ozoneCount = fluidAmount(ozone);
        if (ozoneCount > OZONE_LIMIT) {
            inputFluid(ozone, ozoneCount);
            doExplosion(10);
            return 0;
        }
        long inputCount = Math.min(parallel(), Math.min(fluidAmount(WaterPurificationPlantMachine.grade(1)),
                ozoneCount * 10000));
        long outputCount = inputCount * 9 / 10;
        if (outputCount > 0) {
            var inputs = new ArrayList<>(List.of(stack(WaterPurificationPlantMachine.grade(1), inputCount)));
            if (inputCount >= 10000) inputs.add(stack(ozone, inputCount / 10000));
            chance = getChance(inputs, outputCount / 10, ozoneCount);
            var builder = cycle().inputFluids(inputs.toArray(FluidStack[]::new));
            if (Math.random() * 100 <= chance) {
                builder.outputFluids(stack(WaterPurificationPlantMachine.grade(2), outputCount));
            } else {
                builder.outputFluids(stack(WaterPurificationPlantMachine.grade(1), outputCount));
            }
            recipe = builder.build();
            if (matchRecipe(recipe)) calculateVoltage(inputCount);
        }
        return eut;
    }

    /** The success chance the ozone held gives, before higher grades: 80% at about 1,020,000 mB. */
    public static int ozoneChance(long ozoneCount) {
        return (int) (80 * Math.log(1 + ozoneCount / 10000.0) / Math.log(103.0));
    }

    /** The success chance for the ozone held and for the grade 2 or 3 water that it adds to the cycle's fluids. */
    private int getChance(List<FluidStack> inputs, long count, long ozoneCount) {
        int a = ozoneChance(ozoneCount);
        if (addBoost(inputs, WaterPurificationPlantMachine.grade(3), count / 4)) {
            return a + 20;
        } else if (addBoost(inputs, WaterPurificationPlantMachine.grade(2), count)) {
            return a + 15;
        }
        return a;
    }
}
