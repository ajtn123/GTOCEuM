// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/research/LaserComputationTestingPlatformMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Check the powered optical path and credit the holder on a completed Modern cycle.
package dev.gtoceum.core.common.machine.multiblock.electric.research;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.common.machine.electric.beam.BeamAccessPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.research.SimpleResearchTagPartMachine;

public final class LaserComputationTestingPlatformMachine extends ElectricMultiblockMachine {
    public LaserComputationTestingPlatformMachine(BlockEntityCreationInfo info) {
        super(info, new Analysis(), machine -> 1);
    }

    public long intensity(int min, int max) {
        if (!isFormed()) return 0;
        long total = 0;
        for (var part : getParts()) if (part instanceof BeamAccessPartMachine beam) total += beam.intensity(min, max);
        return total;
    }

    public static double points(long intensity) {
        return intensity < 64 ? 0 : Math.log(intensity) / Math.log(4) - 1;
    }

    private static final class Analysis extends RecipeLogic {
        @Override
        public void onRecipeFinish() {
            if (lastRecipe != null && getMachine() instanceof LaserComputationTestingPlatformMachine host) {
                double amount = points(host.intensity(749, 751));
                if (amount > 0) SimpleResearchTagPartMachine.collect(host, ResearchTag.OPTICS, amount);
            }
            super.onRecipeFinish();
        }
    }
}
