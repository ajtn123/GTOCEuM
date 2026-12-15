// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/research/ThermodynamicAnalysisPlatformMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the hotter and colder of two fluid contacts, and award points only at completion.
package dev.gtoceum.core.common.machine.multiblock.electric.research;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.common.machine.multiblock.part.HeatHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.research.SimpleResearchTagPartMachine;

public final class ThermodynamicAnalysisPlatformMachine extends ElectricMultiblockMachine implements CustomRecipeLogic.Holder {
    public ThermodynamicAnalysisPlatformMachine(BlockEntityCreationInfo info) {
        super(info, new Analysis(), machine -> 1);
        getRecipeLogic().setKeepSubscribing(true);
    }

    private int[] temperatures() {
        return getParts().stream().filter(HeatHatchPartMachine.class::isInstance)
                .mapToInt(p -> ((HeatHatchPartMachine) p).temperature()).filter(t -> t >= 0).sorted().toArray();
    }

    @Override
    public GTRecipe createCustomRecipe() {
        var t = temperatures();
        if (t.length != 2 || t[1] - t[0] > 10) return null;
        return GTRecipeBuilder.ofRaw().duration(600).EUt(GTValues.VA[GTValues.ZPM]).build();
    }

    private static final class Analysis extends CustomRecipeLogic {
        @Override
        public void onRecipeFinish() {
            var plant = (ThermodynamicAnalysisPlatformMachine) getMachine();
            var t = plant.temperatures();
            if (t.length == 2 && t[1] - t[0] > 10) {
                double factor = 1 + (t[0] < 50 ? 0.5 : 0) + (t[1] > 3500 ? 0.5 : 0);
                SimpleResearchTagPartMachine.collect(plant, ResearchTag.THERMODYNAMICS,
                        Math.ceil((t[1] - t[0]) * factor / 250));
            }
            super.onRecipeFinish();
        }
    }
}
