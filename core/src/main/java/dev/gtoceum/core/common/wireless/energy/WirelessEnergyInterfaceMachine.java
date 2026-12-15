// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/wireless/energy/WirelessEnergyInterfaceMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Buffer generator packets on the front and transfer whole EU through an active ME grid.
package dev.gtoceum.core.common.wireless.energy;

import appeng.api.networking.IManagedGridNode;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import dev.gtoceum.core.common.wireless.energy.MEPowerNode;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;
import net.minecraft.server.level.ServerLevel;

/** The GT front accepts or emits packets. The ME node moves EU in the opposite direction. */
public final class WirelessEnergyInterfaceMachine extends EnergyHatchPartMachine implements WirelessDispatch.Port, IGridConnectedMachine {
    @SaveField private final MEPowerNode me = attachTrait(new MEPowerNode(this));
    private boolean online;

    @Override public IManagedGridNode getMainNode() { return me.getMainNode(); }
    @Override public boolean isOnline() { return online; }
    @Override public void setOnline(boolean value) { online = value; }

    @SaveField private int priority = 2;

    public WirelessEnergyInterfaceMachine(BlockEntityCreationInfo info) {
        this(info, GTValues.MAX, IO.IN);
    }

    public WirelessEnergyInterfaceMachine(BlockEntityCreationInfo info, int tier, IO io) {
        super(info, tier, io, 16);
    }

    @Override public int priority() { return priority; }
    @Override public void priority(int value) { priority = value; setChanged(); }

    @Override
    public void onLoad() {
        super.onLoad();
        if (getLevel() instanceof ServerLevel level) subscribeServerTick(() -> {
            if (isWorkingEnabled() && (io == IO.OUT || energyContainer.getEnergyStored() > 0)) WirelessDispatch.submit(level, this, io == IO.IN);
        });
    }

    @Override public WirelessGrid.Offer offer() {
        if (isRemoved() || !isWorkingEnabled() || io != IO.IN) return null;
        return WirelessGrid.offer(getMainNode().getNode(), tier, GTValues.V[tier] * (long) amperage, energyContainer);
    }

    @Override
    public void transfer() {
        if (isRemoved() || !isWorkingEnabled() || !(getLevel() instanceof ServerLevel level)) return;
        long stored = energyContainer.getEnergyStored();
        boolean deposit = io == IO.IN;
        long request = Math.min(GTValues.V[tier] * (long) amperage,
                deposit ? stored : energyContainer.getEnergyCapacity() - stored);
        long moved = WirelessGrid.transfer(getMainNode().getNode(), tier, request, deposit, level.getGameTime());
        if (moved > 0) energyContainer.changeEnergy(deposit ? -moved : moved);
    }
}
