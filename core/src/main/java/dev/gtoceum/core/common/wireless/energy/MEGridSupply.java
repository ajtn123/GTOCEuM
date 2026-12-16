// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import appeng.api.config.Actionable;
import appeng.api.config.PowerUnit;
import appeng.api.networking.IManagedGridNode;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.compat.FeCompat;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import net.minecraft.server.level.ServerLevel;

/** Optional one-way grid supply. Only the small local AE buffer uses fractional arithmetic. */
public final class MEGridSupply extends MetaMachine implements IGridConnectedMachine {
    private static final int MAX_AE_PER_TICK = 1024;
    private long supplyTick = Long.MIN_VALUE;
    private double remaining;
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
        // Follow the same EU -> FE -> AE rates as a GT cable feeding an energy acceptor.
        double aePerEu = PowerUnit.FE.convertTo(PowerUnit.AE, FeCompat.ratio(false));
        if (aePerEu <= 0 || !Double.isFinite(aePerEu)) return;
        if (tick != supplyTick) {
            supplyTick = tick;
            remaining = MAX_AE_PER_TICK;
        }
        if (remaining <= 0) return;
        double demand = Math.min(remaining, energy.getEnergyDemand(remaining));
        if (demand <= 0) return;
        if (demand > buffer) {
            long needed = (long) Math.ceil((demand - buffer) / aePerEu);
            buffer += WirelessGrid.bootstrap(node, needed, tick) * aePerEu;
        }
        if (buffer <= 0) return;
        // Keep excess from whole EU withdrawals in AE, even if the conversion rate changes.
        double offered = Math.min(buffer, demand);
        double rejected = energy.injectPower(offered, Actionable.MODULATE);
        buffer = (buffer - offered) + rejected;
        remaining -= offered - rejected;
        setChanged();
    }
}
