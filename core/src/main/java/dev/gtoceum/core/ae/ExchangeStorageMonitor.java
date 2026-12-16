// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import appeng.parts.reporting.StorageMonitorPart;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Net change in the watched resource over a trailing window of game time. */
public final class ExchangeStorageMonitor extends StorageMonitorPart implements IGridTickable {
    private static final int[] WINDOWS = {1, 60, 3600};
    private static final String[] UNITS = {"/s", "/min", "/h"};
    private int window;
    private long delta;
    private AEKey sampled;
    private History history;

    public ExchangeStorageMonitor(IPartItem<?> item) {
        super(item);
        getMainNode().addService(IGridTickable.class, this);
    }

    static final class History {
        private final long[] amounts = new long[3601];
        private int index;
        private int elapsed;

        void sample(long amount) {
            if (elapsed < amounts.length) elapsed++;
            index = (index + 1) % amounts.length;
            amounts[index] = amount;
        }

        long change(int seconds) {
            int age = Math.min(elapsed - 1, seconds);
            return elapsed < 2 ? 0 : amounts[index] - amounts[Math.floorMod(index - age, amounts.length)];
        }
    }

    @Override public TickingRequest getTickingRequest(IGridNode node) { return new TickingRequest(20, 20, false); }

    @Override public TickRateModulation tickingRequest(IGridNode node, int ticks) {
        var key = node.isActive() ? getDisplayed() : null;
        if (!java.util.Objects.equals(sampled, key) || ticks > 20) {
            sampled = key;
            history = null;
        }
        if (key != null) {
            if (history == null) history = new History();
            history.sample(getAmount());
        }
        long next = history == null ? 0 : history.change(WINDOWS[window]);
        if (next != delta) {
            delta = next;
            getHost().markForUpdate();
        }
        return TickRateModulation.SAME;
    }

    @Override public boolean onUseWithoutItem(Player player, Vec3 pos) {
        if (!isLocked() || appeng.util.InteractionUtil.isInAlternateUseMode(player))
            return super.onUseWithoutItem(player, pos);
        if (!isClientSide()) {
            window = (window + 1) % WINDOWS.length;
            delta = history == null ? 0 : history.change(WINDOWS[window]);
            getHost().markForUpdate();
            getHost().markForSave();
        }
        return true;
    }

    @Override public Component getRateText() {
        var key = getDisplayed();
        if (key == null) return null;
        String sign = delta > 0 ? "+" : delta < 0 ? "-" : "";
        return Component.literal(sign + key.formatAmount(Math.abs(delta), AmountFormat.SLOT) + UNITS[window])
                .withColor(delta > 0 ? 0x55ff55 : delta < 0 ? 0xff5555 : 0xffffff);
    }

    @Override public void writeToNBT(ValueOutput output) {
        super.writeToNBT(output);
        output.putInt("Window", window);
    }

    @Override public void readFromNBT(ValueInput input) {
        super.readFromNBT(input);
        window = Math.floorMod(input.getIntOr("Window", 0), WINDOWS.length);
    }

    @Override public void writeToStream(RegistryFriendlyByteBuf data) {
        super.writeToStream(data);
        data.writeByte(window);
        data.writeLong(delta);
    }

    @Override public boolean readFromStream(RegistryFriendlyByteBuf data) {
        boolean changed = super.readFromStream(data);
        int next = data.readUnsignedByte() % WINDOWS.length;
        long amount = data.readLong();
        changed |= window != next || amount != delta;
        window = next;
        delta = amount;
        return changed;
    }
}
