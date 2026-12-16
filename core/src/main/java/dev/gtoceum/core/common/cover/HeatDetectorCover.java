// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/cover/HeatDetectorCover.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Read native thermal machines, sealed hatches and heat interfaces. Honor inversion.
package dev.gtoceum.core.common.cover;

import com.gregtechceu.gtceu.api.capability.ICoverable;
import com.gregtechceu.gtceu.api.cover.CoverDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.cover.detector.DetectorCover;
import dev.gtoceum.core.common.machine.ThermalMachine;
import dev.gtoceum.core.common.machine.multiblock.part.HeatHatchPartMachine;
import net.minecraft.core.Direction;

public final class HeatDetectorCover extends DetectorCover {
    public HeatDetectorCover(CoverDefinition definition, ICoverable host, Direction side) {
        super(definition, host, side);
    }

    @Override public boolean canAttach() {
        return super.canAttach() && coverHolder.getHolder() instanceof MetaMachine machine &&
                (machine instanceof ThermalMachine || machine instanceof HeatHatchPartMachine ||
                        HeatInterfaceCover.find(machine) != null);
    }

    @Override protected void update() {
        int signal = switch (coverHolder.getHolder()) {
            case ThermalMachine machine -> machine.heatSignal();
            case HeatHatchPartMachine hatch -> hatch.heatSignal();
            case MetaMachine machine -> {
                var port = HeatInterfaceCover.find(machine);
                yield port == null ? -1 : port.signal();
            }
            default -> -1;
        };
        setRedstoneSignalOutput(!isWorkingEnabled() || signal < 0 ? 0 : isInverted() ? 15 - signal : signal);
    }
}
