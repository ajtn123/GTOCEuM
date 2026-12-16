// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/electric/beam/BeamAccessPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Trace loaded axis-aligned routes backwards from the receiver, carry polarization and reject optical loops.
package dev.gtoceum.core.common.machine.electric.beam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.HashSet;
import java.util.Set;

public final class BeamAccessPartMachine extends MultiblockPartMachine {
    public BeamAccessPartMachine(BlockEntityCreationInfo info) { super(info); }

    /** Power and linear Stokes components. Rotation changes polarization without creating light. */
    public record Signal(double power, double q, double u) {
        static final Signal DARK = new Signal(0, 0, 0);
        Signal add(Signal other) { return new Signal(power + other.power, q + other.q, u + other.u); }
        Signal scale(double factor) { return new Signal(power * factor, q * factor, u * factor); }
        Signal rotate(double angle) {
            double cos = Math.cos(2 * angle), sin = Math.sin(2 * angle);
            return new Signal(power, q * cos - u * sin, q * sin + u * cos);
        }
    }

    public long intensity(int min, int max) { return (long) signal(min, max).power(); }

    public Signal signal(int min, int max) {
        var trace = new Trace(min, max);
        var total = Signal.DARK;
        for (var side : Direction.values()) total = total.add(trace.read(getBlockPos(), side, 64));
        return total;
    }

    /** Follow only loaded paths leading to this port. Each route has a 64-block travel limit. */
    private final class Trace {
        final int min;
        final int max;
        final Set<BlockPos> route = new HashSet<>();
        int remaining = 4096;

        Trace(int min, int max) {
            this.min = min;
            this.max = max;
        }

        Signal read(BlockPos start, Direction side, int distance) {
            var level = getLevel();
            for (int step = 1; step <= distance && remaining-- > 0; step++) {
                var pos = start.relative(side, step);
                if (!level.hasChunkAt(pos)) break;
                if (level.isEmptyBlock(pos)) continue;
                var source = MetaMachine.getMachine(level, pos);
                if (source instanceof BeamGeneratorMachine generator && generator.getFrontFacing() == side.getOpposite()) {
                    long strength = generator.intensity(min, max);
                    return new Signal(strength, strength, 0);
                }
                if (!route.add(pos)) break;
                try {
                    int left = distance - step;
                    if (source instanceof ExcitationCrystal crystal) {
                        var input = read(pos, side, left);
                        return crystal.excite(side, input.power) ? input.scale(2) : input;
                    }
                    if (source instanceof BeamPolarizerMachine polarizer)
                        return read(pos, side, left).rotate(polarizer.rotation());
                    if (source instanceof BeamRedirector redirector) {
                        double fraction = redirector.redirectedPercent() / 100.0;
                        boolean redirected = redirector.outputSide() == side.getOpposite();
                        if (!redirected && fraction == 1) return Signal.DARK;
                        var result = read(pos, side, left).scale(redirected ? 1 : 1 - fraction);
                        if (redirected && fraction > 0) {
                            for (var from : Direction.values()) {
                                if (from.getAxis() == side.getAxis()) continue;
                                result = result.add(read(pos, from, left).scale(fraction));
                            }
                        }
                        return result;
                    }
                    return Signal.DARK;
                } finally {
                    route.remove(pos);
                }
            }
            return Signal.DARK;
        }
    }
}
