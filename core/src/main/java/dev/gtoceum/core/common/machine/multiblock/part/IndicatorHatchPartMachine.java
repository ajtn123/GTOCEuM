// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/IndicatorHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's multiblock part.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;

import net.minecraft.core.Direction;

import org.jetbrains.annotations.Nullable;

/** An indicator hatch: its multiblock sets a redstone signal, which it gives out of its back. */
public final class IndicatorHatchPartMachine extends MultiblockPartMachine {

    @SaveField
    private int redstoneSignalOutput;

    public IndicatorHatchPartMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    public int getRedstoneSignalOutput() {
        return redstoneSignalOutput;
    }

    public void setRedstoneSignalOutput(int redstoneSignalOutput) {
        if (this.redstoneSignalOutput != redstoneSignalOutput) {
            this.redstoneSignalOutput = redstoneSignalOutput;
            notifyBlockUpdate();
        }
    }

    @Override
    public int getOutputSignal(@Nullable Direction side) {
        return side == getFrontFacing().getOpposite() ? redstoneSignalOutput : 0;
    }

    @Override
    public boolean canConnectRedstone(Direction side) {
        return side == getFrontFacing();
    }

    @Override
    public boolean canShared(MultiblockControllerMachine controller, String substructureName) {
        return false;
    }
}
