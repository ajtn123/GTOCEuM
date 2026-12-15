// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/research/DataGenerateHolderMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Share filtered analysis storage, with two catalysts and eight samples.
package dev.gtoceum.core.common.machine.multiblock.part.research;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;

public final class DataGenerateHolderMachine extends AnalyzeHolderMachine {
    public DataGenerateHolderMachine(BlockEntityCreationInfo info) { super(info, 2, 8); }
}
