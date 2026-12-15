// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/wireless/energy/WirelessReceiveCover.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: queue transfers by priority from the attached ME node and retain partial packets.
package dev.gtoceum.core.common.wireless.energy;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.ICoverable;
import com.gregtechceu.gtceu.api.cover.CoverBehavior;
import com.gregtechceu.gtceu.api.cover.CoverDefinition;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TieredEnergyMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.electric.HullMachine;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class WirelessReceiveCover extends CoverBehavior implements WirelessDispatch.Port {
    @SaveField private int priority = 2;
    @Override public int priority() { return priority; }
    @Override public void priority(int value) {
        priority = value;
        if (coverHolder.getHolder() instanceof MetaMachine host) host.setChanged();
    }
    private final int tier;
    private final long rate;
    private TickableSubscription tick;
    @SaveField
    private long carry;

    public WirelessReceiveCover(CoverDefinition definition, ICoverable holder, Direction side, int tier, int amps) {
        super(definition, holder, side);
        this.tier = tier;
        rate = GTValues.V[tier] * amps;
    }

    @Override
    public boolean canAttach() {
        var target = target();
        return super.canAttach() && target != null && target.getInputVoltage() >= GTValues.V[tier] &&
                coverHolder.getCovers().stream().noneMatch(WirelessReceiveCover.class::isInstance);
    }

    private @Nullable NotifiableEnergyContainer target() {
        return switch (coverHolder.getHolder()) {
            case TieredEnergyMachine host -> host.energyContainer;
            case HullMachine hull -> hull.getTrait(NotifiableEnergyContainer.class);
            default -> null;
        };
    }

    @Override
    public void onAttached(ItemStack item, @Nullable ServerPlayer player) {
        super.onAttached(item, player);
        if (player != null && coverHolder.getHolder() instanceof MetaMachine host && host.getOwnerUUID() == null) {
            host.setOwnerUUID(player.getUUID());
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (coverHolder.getLevel() instanceof ServerLevel level)
            tick = coverHolder.subscribeServerTick(tick, () -> WirelessDispatch.submit(level, this, false));
    }

    @Override
    public void onUnload() {
        coverHolder.unsubscribe(tick);
        tick = null;
        super.onUnload();
    }

    @Override
    public void onRemoved() {
        coverHolder.unsubscribe(tick);
        tick = null;
        super.onRemoved();
    }

    @Override
    public void transfer() {
        if (tick == null) return;
        if (!(coverHolder.getLevel() instanceof ServerLevel level) ||
                !(coverHolder.getHolder() instanceof MetaMachine host)) return;
        var target = target();
        long voltage = GTValues.V[tier];
        if (target == null || target.getInputVoltage() < voltage) return;
        long need = Math.min(rate, target.getEnergyCapacity() - target.getEnergyStored());
        if (need < voltage) return;
        if (carry < need) {
            var adjacent = host.getBlockPos().relative(attachedSide);
            if (!level.hasChunkAt(adjacent)) return;
            var node = appeng.api.networking.GridHelper.getExposedNode(level, adjacent, attachedSide.getOpposite());
            carry += WirelessGrid.transfer(node, tier, need - carry, false, level.getGameTime());
        }
        // Battery buffers account for their cells in acceptEnergyFromNetwork. Keep partial packets for next tick.
        if (carry >= voltage) carry -= voltage * target.acceptEnergyFromNetwork(null, voltage, carry / voltage);
    }
}
