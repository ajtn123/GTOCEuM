// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/electric/beam/CrystalExciterMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a Modern receiver and debit the per-tick budget only for powered crystal passes.
package dev.gtoceum.core.common.machine.electric.beam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.TieredMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableEnergyContainer;

public final class CrystalExciterMachine extends TieredMachine {
    public final NotifiableEnergyContainer buffer;
    private long tick = Long.MIN_VALUE;
    private long spent;

    public CrystalExciterMachine(BlockEntityCreationInfo info, int tier) {
        super(info, tier);
        long voltage = GTValues.V[tier];
        buffer = attachTrait(NotifiableEnergyContainer.receiverContainer(voltage * 64, voltage, 2));
    }

    boolean pay(long amount) {
        long now = getLevel().getGameTime();
        if (now != tick) {
            tick = now;
            spent = 0;
        }
        if (amount <= 0 || amount > buffer.getInputVoltage() * buffer.getInputAmperage() - spent ||
                amount > buffer.getEnergyStored()) return false;
        spent += buffer.removeEnergy(amount);
        return true;
    }
}
