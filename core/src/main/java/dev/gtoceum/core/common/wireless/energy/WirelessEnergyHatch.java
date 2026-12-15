// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import appeng.api.networking.IManagedGridNode;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import dev.gtoceum.core.common.wireless.energy.MEPowerNode;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;

import net.minecraft.server.level.ServerLevel;

/** The multiblock sees a normal energy hatch. Only the ME grid can access the other side. */
public final class WirelessEnergyHatch extends EnergyHatchPartMachine implements WirelessDispatch.Port, IGridConnectedMachine {
    @SaveField private final MEPowerNode me = attachTrait(new MEPowerNode(this));
    private boolean online;

    @Override public IManagedGridNode getMainNode() { return me.getMainNode(); }
    @Override public boolean isOnline() { return online; }
    @Override public void setOnline(boolean value) { online = value; }

    @SaveField private int priority = 2;
    @Override public int priority() { return priority; }
    @Override public void priority(int value) { priority = value; setChanged(); }
    public WirelessEnergyHatch(BlockEntityCreationInfo info, int tier, IO io, int amperage) {
        super(info, tier, io, amperage);
    }

    @Override
    protected NotifiableEnergyContainer createEnergyContainer() {
        var buffer = super.createEnergyContainer();
        buffer.setSideInputCondition(side -> false);
        buffer.setSideOutputCondition(side -> false);
        buffer.setCapabilityValidator(side -> side == null);
        return buffer;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (getLevel() instanceof ServerLevel level) subscribeServerTick(() -> {
            if (isFormed() && isWorkingEnabled()) WirelessDispatch.submit(level, this, io == IO.OUT);
        });
    }

    @Override public WirelessGrid.Offer offer() {
        if (isRemoved() || !isWorkingEnabled() || io != IO.OUT || !isFormed()) return null;
        return WirelessGrid.offer(getMainNode().getNode(), tier, GTValues.V[tier] * (long) amperage, energyContainer);
    }

    @Override
    public void transfer() {
        if (isRemoved() || !isFormed() || !isWorkingEnabled() || !(getLevel() instanceof ServerLevel level)) return;
        long stored = energyContainer.getEnergyStored();
        boolean deposit = io == IO.OUT;
        long request = Math.min(GTValues.V[tier] * amperage,
                deposit ? stored : energyContainer.getEnergyCapacity() - stored);
        if (request <= 0) return;
        var node = getMainNode().getNode();
        long moved = WirelessGrid.transfer(node, tier, request, deposit, level.getGameTime());
        if (moved > 0) energyContainer.changeEnergy(deposit ? -moved : moved);
    }
}
