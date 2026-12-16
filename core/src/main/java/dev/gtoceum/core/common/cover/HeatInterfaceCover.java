// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/cover/HeatInterfaceCover.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Store heat on one face. Integrate with the bounded heat graph and recipe conditions.
package dev.gtoceum.core.common.cover;

import com.gregtechceu.gtceu.api.capability.ICoverable;
import com.gregtechceu.gtceu.api.cover.CoverDefinition;
import com.gregtechceu.gtceu.api.cover.CoverBehavior;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import dev.gtoceum.core.common.machine.ThermalMachine;
import dev.gtoceum.core.common.machine.multiblock.part.HeatHatchPartMachine;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

public final class HeatInterfaceCover extends CoverBehavior {
    @SaveField @SyncToClient private int heat;
    private final int capacity;
    private final int limit;
    private TickableSubscription ticks;

    public HeatInterfaceCover(CoverDefinition definition, ICoverable host, Direction side) {
        super(definition, host, side);
        capacity = host.getHolder() instanceof MetaMachine machine
                ? Math.max(0, machine.getDefinition().getTier()) + 1 : 1;
        limit = (400 * (capacity + 1) - 293) * capacity;
    }

    public static @Nullable HeatInterfaceCover find(MetaMachine host) {
        for (var side : Direction.values()) {
            if (host.getCoverContainer().getCoverAtSide(side) instanceof HeatInterfaceCover port) return port;
        }
        return null;
    }

    @Override public boolean canAttach() {
        return super.canAttach() && coverHolder.getHolder() instanceof MetaMachine machine &&
                !(machine instanceof ThermalMachine || machine instanceof HeatHatchPartMachine) && find(machine) == null;
    }

    public int temperature() { return 293 + heat / capacity; }
    public int signal() { return Math.ceilDiv(heat * 15, limit); }

    public int receive(int sourceTemperature, int sourceCapacity, int available) {
        int balance = (sourceTemperature - temperature()) * sourceCapacity * capacity / (sourceCapacity + capacity);
        int accepted = Math.min(Math.min(capacity, limit - heat), Math.min(balance, available));
        if (accepted <= 0) return 0;
        change(accepted);
        return accepted;
    }

    private void change(int amount) {
        int old = temperature();
        heat = Math.clamp(heat + amount, 0, limit);
        coverHolder.getHolder().self().setChanged();
        syncDataHolder.markClientSyncFieldDirty("heat");
        if (temperature() != old && coverHolder.getHolder() instanceof IRecipeLogicMachine machine)
            machine.getRecipeLogic().updateTickSubscription();
    }

    @Override public void onLoad() {
        super.onLoad();
        if (coverHolder.getLevel() instanceof ServerLevel)
            ticks = coverHolder.subscribeServerTick(ticks, () -> {
                if (heat > 0 && coverHolder.getOffsetTimer() % 100 == 0) change(-1);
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
}
