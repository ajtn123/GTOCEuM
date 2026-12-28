// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/noenergy/HeatExchangerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Select one steam output per cycle, recheck warm-up on restart and match water and output space together.
package dev.gtoceum.core.common.machine.multiblock.noenergy;

import cc.aoii.chemistry.machine.HeatExchangeLogic;
import cc.aoii.chemistry.machine.ProcessLimits;
import cc.aoii.chemistry.machine.Refinery;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;
import dev.gtoceum.core.api.machine.multiblock.NoEnergyMultiblockMachine;

public final class HeatExchangerMachine extends NoEnergyMultiblockMachine {
    public HeatExchangerMachine(BlockEntityCreationInfo info) { super(info, new HeatExchangeLogic()); }

    public static GTRecipe cycle(GTRecipe source, long continuousTicks) {
        return Refinery.exchange(source, continuousTicks);
    }

    @Override public GTRecipe doModifyRecipe(GTRecipe recipe) {
        var job = cycle(recipe, getRecipeLogic().getTotalContinuousRunningTime());
        if (job == null) return null;
        job = super.doModifyRecipe(job);
        if (job == null) return null;
        return IParallelMachine.accurateParallel(ProcessLimits.MAX_EXCHANGE_BATCHES).getModifier(this, job).apply(job);
    }
}
