// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/electric/beam/BeamAccessPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Sample line-of-sight sources through loaded air and excitation crystals.
package dev.gtoceum.core.common.machine.electric.beam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import net.minecraft.core.Direction;

public final class BeamAccessPartMachine extends MultiblockPartMachine {
    public BeamAccessPartMachine(BlockEntityCreationInfo info) { super(info); }

    public long intensity(int min, int max) {
        long total = 0;
        for (var side : Direction.values()) {
            for (int i = 1; i <= 64; i++) {
                var pos = getBlockPos().relative(side, i);
                if (!getLevel().hasChunkAt(pos)) break;
                if (getLevel().isEmptyBlock(pos)) continue;
                var source = MetaMachine.getMachine(getLevel(), pos);
                if (source instanceof ExcitationCrystal) continue;
                if (source instanceof BeamGeneratorMachine generator && generator.getFrontFacing() == side.getOpposite())
                    total += generator.intensity(min, max);
                break;
            }
        }
        return total;
    }
}
