// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/electric/beam/ExcitationCrystal.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Reserve the excitation cost per incident face per tick so split paths share the powered pass.
package dev.gtoceum.core.common.machine.electric.beam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import net.minecraft.core.Direction;

import java.util.Arrays;

/** Each incident face can be energized once per tick, even if multiple receivers sample its split beam. */
public final class ExcitationCrystal extends MetaMachine {
    private final long[] paid = new long[6];
    private long sampled = Long.MIN_VALUE;

    public ExcitationCrystal(BlockEntityCreationInfo info) { super(info); }

    boolean excite(Direction incoming, double power) {
        if (power <= 0 || power >= Long.MAX_VALUE / 2048.0 || isRemote()) return false;
        if (sampled != getLevel().getGameTime()) {
            sampled = getLevel().getGameTime();
            Arrays.fill(paid, 0);
        }
        int face = incoming.get3DDataValue();
        long cost = (long) Math.ceil(power * 2048);
        if (paid[face] >= cost) return true;
        for (var side : Direction.values()) {
            var pos = getBlockPos().relative(side);
            if (getLevel().hasChunkAt(pos) && MetaMachine.getMachine(getLevel(), pos) instanceof CrystalExciterMachine exciter &&
                    exciter.pay(cost - paid[face])) {
                paid[face] = cost;
                return true;
            }
        }
        return false;
    }
}
