// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/noenergy/HeatExchangerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Select one steam output per cycle. Native parallel matching checks water and free output space together.
package dev.gtoceum.core.common.machine.multiblock.noenergy;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;
import dev.gtoceum.core.api.machine.multiblock.NoEnergyMultiblockMachine;
import java.util.ArrayList;

public final class HeatExchangerMachine extends NoEnergyMultiblockMachine {
    public HeatExchangerMachine(BlockEntityCreationInfo info) { super(info); }

    public static GTRecipe cycle(GTRecipe source, long continuousTicks) {
        var outputs = new ArrayList<>(source.getOutputContents(FluidRecipeCapability.CAP));
        if (outputs.size() != 3 || source.getInputContents(FluidRecipeCapability.CAP).size() != 2) return null;
        var job = source.copy();
        outputs.remove(continuousTicks + 200 > 800 ? 1 : 2);
        job.outputs.put(FluidRecipeCapability.CAP, outputs);
        job.duration = 200;
        return job;
    }

    @Override public GTRecipe doModifyRecipe(GTRecipe recipe) {
        var job = cycle(recipe, getRecipeLogic().getTotalContinuousRunningTime());
        if (job == null) return null;
        job = super.doModifyRecipe(job);
        if (job == null) return null;
        // The largest steam output is 25,600 mB per operation.
        return IParallelMachine.accurateParallel(Integer.MAX_VALUE / 25600).getModifier(this, job).apply(job);
    }
}
