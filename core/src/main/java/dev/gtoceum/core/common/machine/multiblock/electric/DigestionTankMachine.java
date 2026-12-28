// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/DigestionTankMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern coil checks and fluid render, and mark the active pool with steam particles.
package dev.gtoceum.core.common.machine.multiblock.electric;

import cc.aoii.chemistry.machine.ProcessTanks;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import dev.gtoceum.core.api.machine.multiblock.RecordedFluid;
import dev.gtoceum.core.api.pattern.GTOPredicates;
import dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine;
import net.minecraft.server.level.ServerLevel;

public final class DigestionTankMachine extends CoilMultiblockMachine {
    public DigestionTankMachine(BlockEntityCreationInfo info) {
        super(info);
        checkTemperature(false);
    }

    private final RecordedFluid fluid = RecordedFluid.attach(this, GTOPredicates.DataKeys.A);

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        fluid.record(name);
    }

    @Override public boolean onWorking() {
        if (!super.onWorking()) return false;
        if (getOffsetTimer() % 20 == 0 && getLevel() instanceof ServerLevel level) {
            ProcessTanks.vent(level, getBlockPos().relative(getFrontFacing().getOpposite(), 3).above());
        }
        return true;
    }
}
