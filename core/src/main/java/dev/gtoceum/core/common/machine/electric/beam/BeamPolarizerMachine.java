// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/electric/beam/BeamPolarizerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Read rotation from the running recipe. Pass unmodified light while idle.
package dev.gtoceum.core.common.machine.electric.beam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;

public final class BeamPolarizerMachine extends SimpleTieredMachine {
    public BeamPolarizerMachine(BlockEntityCreationInfo info) { super(info, GTValues.UV, tier -> 16000); }

    public double rotation() {
        var job = getRecipeLogic().getLastRecipe();
        return job != null && getRecipeLogic().isWorking() ? job.data.getFloatOr(GTORecipeDataKeys.RAY_POLARIZATION, 0) : 0;
    }
}
