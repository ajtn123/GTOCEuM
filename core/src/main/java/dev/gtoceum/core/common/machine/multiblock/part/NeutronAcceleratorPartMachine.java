// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/NeutronAcceleratorPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's energy hatch. Wireless energy covers
//   and GTOLib's part sharing are not ported.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;

import java.util.concurrent.ThreadLocalRandom;

/**
 * A neutron accelerator: an energy hatch whose energy a neutron activator turns into neutron kinetic energy, 10 to 20
 * eV for each EU.
 */
public final class NeutronAcceleratorPartMachine extends EnergyHatchPartMachine {

    public NeutronAcceleratorPartMachine(BlockEntityCreationInfo info, int tier) {
        super(info, tier, IO.IN, 1);
    }

    @Override
    protected NotifiableEnergyContainer createEnergyContainer() {
        var container = NotifiableEnergyContainer.receiverContainer(GTValues.V[tier] << 1, GTValues.V[tier], 1);
        container.setSideInputCondition(side -> side == getFrontFacing() && isWorkingEnabled());
        container.setCapabilityValidator(side -> side == null || side == getFrontFacing());
        return container;
    }

    /** Uses up to {@link #getMaxEUConsume()} EU, and returns the kinetic energy it gives, in eV. */
    public long consumeEnergy() {
        if (isWorkingEnabled() && energyContainer.getEnergyStored() > 0) {
            return Math.abs(energyContainer.changeEnergy(-getMaxEUConsume())) *
                    (10 + ThreadLocalRandom.current().nextInt(11));
        }
        return 0L;
    }

    public long getMaxEUConsume() {
        return Math.round(GTValues.V[tier] * 0.8);
    }
}
