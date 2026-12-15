// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/research/computer/ComputationalDataHolderMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: GregTech HPCA component trait and item part. Sample active capacity without the legacy cached load bonus.
package dev.gtoceum.core.common.machine.multiblock.part.research.computer;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.research.HPCAMachine;
import com.gregtechceu.gtceu.common.machine.trait.hpca.HPCAComponentTrait;
import dev.gtoceum.core.common.machine.multiblock.part.research.SimpleResearchTagPartMachine;
import dev.gtoceum.core.api.research.ResearchTag;

public final class ComputationalDataHolderMachine extends SimpleResearchTagPartMachine {
    private static final int UPKEEP = 2 * GTValues.VA[GTValues.EV];
    @SaveField
    private final HPCAComponentTrait component = attachTrait(new HPCAComponentTrait(UPKEEP, UPKEEP, true, false));

    public ComputationalDataHolderMachine(BlockEntityCreationInfo info) {
        super(info, ResearchTag.COMPUTATION, 1024);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(this::sample);
    }

    private void sample() {
        if (getOffsetTimer() % 100 != 0 || component.isDamaged() || !isFormed()) return;
        for (var controller : getControllers()) {
            if (!(controller instanceof HPCAMachine array)) continue;
            addData(array, (int) Math.sqrt(array.getMaxCWUt()));
            return;
        }
    }
}
