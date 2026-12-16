// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/cover/WirelessChargerCover.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Resolve a live ME connection on every transfer. Charge single items in physical GT inventories.
package dev.gtoceum.core.common.cover;

import appeng.api.networking.GridHelper;
import com.gregtechceu.gtceu.api.capability.ICoverable;
import com.gregtechceu.gtceu.api.cover.CoverBehavior;
import com.gregtechceu.gtceu.api.cover.CoverDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import dev.gtoceum.core.common.machine.multiblock.electric.AreaChargerMachine;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

public final class WirelessChargerCover extends CoverBehavior {
    private TickableSubscription ticks;

    public WirelessChargerCover(CoverDefinition definition, ICoverable host, Direction face) {
        super(definition, host, face);
    }

    @Override public boolean canAttach() {
        return super.canAttach() && coverHolder.getHolder() instanceof MetaMachine machine
                && !machine.getTraits(NotifiableItemStackHandler.class).isEmpty()
                && coverHolder.getCovers().stream().noneMatch(WirelessChargerCover.class::isInstance);
    }

    @Override public void onLoad() {
        super.onLoad();
        if (coverHolder.getLevel() instanceof ServerLevel level)
            ticks = coverHolder.subscribeServerTick(ticks, () -> {
                if (level.getGameTime() % 20 == 0) transfer();
            });
    }

    @Override public void onUnload() {
        coverHolder.unsubscribe(ticks);
        ticks = null;
        super.onUnload();
    }

    @Override public void onRemoved() {
        coverHolder.unsubscribe(ticks);
        ticks = null;
        super.onRemoved();
    }

    public void transfer() {
        if (!(coverHolder.getLevel() instanceof ServerLevel level)
                || !(coverHolder.getHolder() instanceof MetaMachine host)) return;
        var pos = host.getBlockPos().relative(attachedSide);
        if (!level.hasChunkAt(pos)) return;
        var node = GridHelper.getExposedNode(level, pos, attachedSide.getOpposite());
        if (node == null || !node.isActive()) return;
        for (var charger : node.getGrid().getMachines(AreaChargerMachine.class)) {
            if (!charger.canCharge(host) || charger.getEnergyContainer().getEnergyStored() <= 0) continue;
            for (var handler : host.getTraits(NotifiableItemStackHandler.class)) {
                var slots = handler.storage;
                for (int i = 0; i < slots.getSlots(); i++) {
                    var input = slots.getStackInSlot(i);
                    var result = charger.charge(input);
                    if (input != result) slots.setStackInSlot(i, result);
                }
            }
            return;
        }
    }
}
