// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/research/AnalysisAndResearchCenterMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the sample station's team-bound settlement and native computation input.
package dev.gtoceum.core.common.machine.multiblock.electric.research;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;

public final class AnalysisAndResearchCenterMachine extends ScanningStationMachine {
    public AnalysisAndResearchCenterMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override public com.gregtechceu.gtceu.api.recipe.GTRecipe doModifyRecipe(
            com.gregtechceu.gtceu.api.recipe.GTRecipe recipe) {
        var modified = super.doModifyRecipe(recipe);
        if (modified == null) return null;
        var result = modified.copy();
        result.duration = Math.max(1, Math.ceilDiv(result.duration, 2));
        return result;
    }
}
