// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;

import net.minecraft.server.level.ServerLevel;

/** The multiblock sees a normal energy hatch. Only the wireless grid can access the other side. */
public final class WirelessEnergyHatch extends EnergyHatchPartMachine {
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
        if (!isRemote()) subscribeServerTick(this::transfer);
    }

    private void transfer() {
        if (!isFormed() || !isWorkingEnabled() || !(getLevel() instanceof ServerLevel level)) return;
        long stored = energyContainer.getEnergyStored();
        boolean deposit = io == IO.OUT;
        long request = Math.min(GTValues.V[tier] * amperage,
                deposit ? stored : energyContainer.getEnergyCapacity() - stored);
        if (request <= 0) return;
        var grid = WirelessGrid.get(level);
        long moved = grid.transfer(getOwnerUUID(), tier, request, deposit, level.getGameTime());
        if (moved > 0) energyContainer.changeEnergy(deposit ? -moved : moved);
    }
}
