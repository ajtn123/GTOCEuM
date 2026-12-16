// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/MolecularAssemblyFactoryMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern integral framework tiers and native AE delivery, rotating across ready hatches.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import dev.gtoceum.core.ae.CraftPatternHatch;
import dev.gtoceum.core.api.machine.multiblock.ITierCasingMachine;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;

/** One hatch per operation. Rotate after a delivery so a blocked or busy grid cannot starve another hatch. */
public final class MolecularAssemblyFactoryMachine extends SuperMolecularAssemblerMachine implements ITierCasingMachine {
    private final TierCasings casings = new TierCasings(GTORecipeDataKeys.INTEGRAL_FRAMEWORK_TIER);
    private int nextHatch;

    public MolecularAssemblyFactoryMachine(BlockEntityCreationInfo info) { super(info); }

    @Override public TierCasings getTierCasings() { return casings; }

    @Override public void formStructure(String name) {
        super.formStructure(name);
        casings.read(getPatternState(name));
    }

    public int getThreads() {
        return Math.max(1, 4 * getCasingTier(GTORecipeDataKeys.INTEGRAL_FRAMEWORK_TIER));
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(this::deliver);
    }

    private void deliver() {
        if (!isFormed() || !isWorkingEnabled()) return;
        var parts = getParts();
        for (int i = 0; i < parts.size(); i++) {
            int index = (nextHatch + i) % parts.size();
            if (parts.get(index) instanceof CraftPatternHatch hatch && hatch.deliver(getThreads())) {
                nextHatch = index + 1;
                return;
            }
        }
    }
}
