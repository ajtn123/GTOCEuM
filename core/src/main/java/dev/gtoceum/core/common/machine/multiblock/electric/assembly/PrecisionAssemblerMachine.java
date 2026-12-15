// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/assembly/PrecisionAssemblerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's tier-casing multiblock for GregTech Modern 8.
package dev.gtoceum.core.common.machine.multiblock.electric.assembly;

import dev.gtoceum.core.api.machine.multiblock.TierCasingParallelMultiblockMachine;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;

/**
 * The Precision Assembler. Its glass tier sets its parallel limit (4 to the power of the tier), and its machine
 * casings cap its voltage tier.
 */
public final class PrecisionAssemblerMachine extends TierCasingParallelMultiblockMachine {

    public PrecisionAssemblerMachine(BlockEntityCreationInfo info) {
        super(info, m -> 1L << (2 * m.getCasingTier(GTORecipeDataKeys.GLASS_TIER)), GTORecipeDataKeys.GLASS_TIER,
                GTORecipeDataKeys.MACHINE_CASING_TIER);
    }

    @Override
    public void formStructure(String substructureName) {
        super.formStructure(substructureName);
        tier = Math.min(getCasingTier(GTORecipeDataKeys.MACHINE_CASING_TIER), tier);
    }
}
