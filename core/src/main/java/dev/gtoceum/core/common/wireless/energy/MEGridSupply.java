// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import appeng.api.config.Actionable;
import appeng.api.networking.IManagedGridNode;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import net.minecraft.server.level.ServerLevel;

/** Optional one-way grid supply. Only the small local AE buffer uses fractional arithmetic. */
public final class MEGridSupply extends MetaMachine implements IGridConnectedMachine {
    @SaveField private final MEPowerNode me = attachTrait(new MEPowerNode(this));
    @SaveField private double buffer;
    private boolean online;

    public MEGridSupply(BlockEntityCreationInfo info) { super(info); }
    @Override public IManagedGridNode getMainNode() { return me.getMainNode(); }
    @Override public boolean isOnline() { return online; }
    @Override public void setOnline(boolean value) { online = value; }

    @Override public void onLoad() {
        super.onLoad();
        if (getLevel() instanceof ServerLevel level) subscribeServerTick(() -> supply(level.getGameTime()));
    }

    public void supply(long tick) {
        var node = me.getMainNode().getNode();
        if (node == null || !node.meetsChannelRequirements()) return;
        var energy = node.getGrid().getEnergyService();
        double demand = 512 - energy.injectPower(512, Actionable.SIMULATE);
        if (demand <= 0) return;
        long needed = (long) Math.ceil(demand - buffer);
        if (needed > 0) buffer += WirelessGrid.bootstrap(node, needed, tick);
        if (buffer <= 0) return;
        buffer = energy.injectPower(buffer, Actionable.MODULATE);
        setChanged();
    }
}
