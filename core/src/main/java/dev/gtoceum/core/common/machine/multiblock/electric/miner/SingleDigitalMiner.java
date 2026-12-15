// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/miner/SingleDigitalMiner.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Run the tiered area through native mining, inventory and tool handling.
package dev.gtoceum.core.common.machine.multiblock.electric.miner;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.common.machine.electric.MinerMachine;

public final class SingleDigitalMiner extends MinerMachine {
    public SingleDigitalMiner(BlockEntityCreationInfo info, int tier) {
        super(info, tier, 1, 8 << tier, 0);
    }
}
