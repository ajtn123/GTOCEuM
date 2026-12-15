// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/wireless/energy/WirelessEnergyInterfaceMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Buffer generator packets on the front and apply the quest's 10% loss on successful grid deposits.
package dev.gtoceum.core.common.wireless.energy;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;
import net.minecraft.server.level.ServerLevel;

/** Standalone interface for generators without a wireless dynamo slot. */
public final class WirelessEnergyInterfaceMachine extends EnergyHatchPartMachine implements WirelessDispatch.Port {
    @SaveField private int priority = 2;
    @SaveField private int credit;

    public WirelessEnergyInterfaceMachine(BlockEntityCreationInfo info) {
        super(info, GTValues.MAX, IO.IN, 16);
    }

    @Override public int priority() { return priority; }
    @Override public void priority(int value) { priority = value; setChanged(); }

    @Override
    public void onLoad() {
        super.onLoad();
        if (getLevel() instanceof ServerLevel level) subscribeServerTick(() -> {
            if (isWorkingEnabled() && energyContainer.getEnergyStored() > 0) WirelessDispatch.submit(level, this, true);
        });
    }

    @Override
    public void transfer() {
        if (isRemoved() || !isWorkingEnabled() || !(getLevel() instanceof ServerLevel level)) return;
        long stored = energyContainer.getEnergyStored();
        long deliverable = (stored * 9 + credit) / 10;
        if (deliverable <= 0) return;
        long accepted = WirelessGrid.get(level).transfer(getOwnerUUID(), GTValues.MAX, deliverable, true, level.getGameTime());
        if (accepted <= 0) return;
        // Credit is measured in tenths of an EU. Retain fractional amounts across small deposits and reloads.
        long cost = (10 * accepted - credit + 8) / 9;
        credit = (int) (credit + cost * 9 - accepted * 10);
        energyContainer.changeEnergy(-cost);
        setChanged();
    }
}
