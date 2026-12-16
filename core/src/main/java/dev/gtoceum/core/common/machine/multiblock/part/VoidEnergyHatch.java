// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;

/** Generator output sink. Never expose stored charge or accept power from a cable. */
public final class VoidEnergyHatch extends EnergyHatchPartMachine {
    public VoidEnergyHatch(BlockEntityCreationInfo info) {
        super(info, GTValues.MAX, IO.OUT, 16);
    }

    @Override protected NotifiableEnergyContainer createEnergyContainer() {
        var sink = new NotifiableEnergyContainer(Long.MAX_VALUE, 0, 0, GTValues.V[GTValues.MAX], 16) {
            @Override public long changeEnergy(long delta) { return Math.max(0L, delta); }
        };
        sink.setSideOutputCondition(side -> false);
        sink.setCapabilityValidator(side -> false);
        return sink;
    }
}
