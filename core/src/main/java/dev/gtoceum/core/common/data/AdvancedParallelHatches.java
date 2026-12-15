// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/data/machines/GCYMMachines.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Extend Modern's native IV–UV series and reuse its highest tier overlay.
package dev.gtoceum.core.common.data;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ParallelHatchPartMachine;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.registerTieredMachines;

public final class AdvancedParallelHatches {
    private AdvancedParallelHatches() {}

    public static final MachineEntry<MachineDefinition>[] HATCH = registerTieredMachines("parallel_hatch",
            tier -> VN[tier] + "并行控制仓", ParallelHatchPartMachine::new, (tier, builder) -> builder
                    .langValue(VN[tier] + " Parallel Control Hatch")
                    .allRotation().abilities(PartAbility.PARALLEL_HATCH)
                    .workableTieredHullRenderer(GTCEu.id("block/machines/parallel_hatch_mk4"))
                    .notAllowSharedTooltips().register(), UHV, UEV, UIV, UXV, OpV, MAX);

    public static void init() {}
}
