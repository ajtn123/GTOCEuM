// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.parts.IPartItem;
import appeng.parts.p2p.CapabilityP2PTunnelPart;
import dev.gtoceum.core.integration.magic.ManaRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.api.mana.ManaPool;
import velrondevs.botania.api.mana.ManaReceiver;

import java.util.ArrayList;
import java.util.Optional;

/**
 * Carries mana from the block at its input to the blocks at its outputs. Mana that reaches the input is shared evenly
 * between the outputs that have room, and an output gives access to a pool at the input. Loaded only with Botania.
 */
public final class ManaTunnelPart extends CapabilityP2PTunnelPart<ManaTunnelPart, ManaReceiver> {
    public ManaTunnelPart(IPartItem<?> item) {
        super(item, BotaniaCapabilities.MANA_RECEIVER);
        inputHandler = new Input();
        outputHandler = new Output();
        emptyHandler = new Nothing();
    }

    private BlockPos target() {
        return getBlockEntity().getBlockPos().relative(getSide());
    }

    /** How much mana the block at this output takes. A receiver that only says it is not full takes any amount. */
    private int room() {
        try (var guard = getAdjacentCapability()) {
            var receiver = guard.get();
            if (receiver == emptyHandler || receiver.isFull() || !receiver.canReceiveManaFromBursts()) return 0;
            long room = ManaRoom.in(getLevel(), target(), receiver);
            return room > 0 ? (int) Math.min(room, Integer.MAX_VALUE) : receiver instanceof ManaPool ? 0 : Integer.MAX_VALUE;
        }
    }

    private void deliver(int amount) {
        try (var guard = getAdjacentCapability()) {
            guard.get().receiveMana(amount);
        }
    }

    private void distribute(int amount) {
        record Target(ManaTunnelPart part, int room) {}
        var targets = new ArrayList<Target>();
        for (var output : getOutputs()) {
            int room = output.room();
            if (room > 0) targets.add(new Target(output, room));
        }
        // The fullest goes first, so what it cannot take is shared between the others.
        targets.sort(java.util.Comparator.comparingInt(Target::room));
        int left = amount;
        for (int i = 0; i < targets.size() && left > 0; i++) {
            var target = targets.get(i);
            int share = Math.min(target.room, Math.ceilDiv(left, targets.size() - i));
            target.part.deliver(share);
            left -= share;
        }
        if (left < amount) deductTransportCost(amount - left, ManaKey.TYPE);
    }

    private class Nothing implements ManaPool {
        @Override public Level getManaReceiverLevel() { return getLevel(); }
        @Override public BlockPos getManaReceiverPos() { return getBlockEntity().getBlockPos(); }
        @Override public int getCurrentMana() { return 0; }
        @Override public int getMaxMana() { return 0; }
        @Override public boolean isFull() { return true; }
        @Override public void receiveMana(int amount) {}
        @Override public boolean canReceiveManaFromBursts() { return false; }
        @Override public boolean isOutputtingPower() { return false; }
        @Override public Optional<DyeColor> getColor() { return Optional.empty(); }
        @Override public void setColor(Optional<DyeColor> color) {}
    }

    /** An empty pool that is as large as the space behind the outputs. */
    private final class Input extends Nothing {
        @Override
        public int getMaxMana() {
            long room = 0;
            for (var output : getOutputs()) room += output.room();
            return (int) Math.min(room, Integer.MAX_VALUE);
        }

        @Override
        public boolean isFull() {
            return !isClientSide() && getMaxMana() == 0;
        }

        // The client does not know the other end. Spreaders there only need to see that this is a target.
        @Override
        public boolean canReceiveManaFromBursts() {
            return isClientSide() || isActive();
        }

        @Override
        public void receiveMana(int amount) {
            if (amount > 0 && !isClientSide() && isActive()) distribute(amount);
        }
    }

    /** The pool at the input, to take mana from. */
    private final class Output extends Nothing {
        @Override
        public int getCurrentMana() {
            try (var guard = getInputCapability()) {
                return guard.get() instanceof ManaPool pool ? pool.getCurrentMana() : 0;
            }
        }

        @Override
        public int getMaxMana() {
            try (var guard = getInputCapability()) {
                return guard.get() instanceof ManaPool pool ? pool.getMaxMana() : 0;
            }
        }

        @Override
        public boolean isOutputtingPower() {
            return true;
        }

        @Override
        public void receiveMana(int amount) {
            if (amount >= 0 || isClientSide()) return;
            try (var guard = getInputCapability()) {
                if (!(guard.get() instanceof ManaPool pool) || pool.getCurrentMana() <= 0) return;
                pool.receiveMana(amount);
                deductTransportCost(-(long) amount, ManaKey.TYPE);
            }
        }
    }
}
