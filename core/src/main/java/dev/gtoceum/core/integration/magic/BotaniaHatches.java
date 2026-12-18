// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import com.gregtechceu.gtceu.api.capability.IControllable;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.MachineTrait;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.api.mana.ManaCollector;
import velrondevs.botania.api.mana.ManaPool;
import velrondevs.botania.api.mana.ManaReceiver;

/** Loaded only with Botania installed. Each machine uses the same port for its whole loaded lifetime. */
public final class BotaniaHatches extends MachineTrait {
    private final NotifiableManaContainer mana;
    private final long rate;
    private final boolean tank;
    private BotaniaManaPort port;

    private BotaniaHatches(NotifiableManaContainer mana, long rate, boolean tank) {
        this.mana = mana;
        this.rate = rate;
        this.tank = tank;
    }

    public static void attach(MetaMachine machine, NotifiableManaContainer mana, long rate) {
        machine.attachTrait(new BotaniaHatches(mana, rate, false));
    }

    /** A tank is a mana pool to Botania, and fills the mana receivers on all its sides. */
    public static void attachTank(MetaMachine machine, NotifiableManaContainer mana) {
        machine.attachTrait(new BotaniaHatches(mana, Integer.MAX_VALUE, true));
    }

    public static void register(RegisterCapabilitiesEvent event, Block... blocks) {
        event.registerBlock(BotaniaCapabilities.MANA_RECEIVER, (level, pos, state, entity, side) ->
                entity instanceof MetaMachine machine ? machine.getTraitOrThrow(BotaniaHatches.class).port() : null, blocks);
        event.registerBlock(BotaniaCapabilities.SPARK_ATTACHABLE, (level, pos, state, entity, side) ->
                (side == null || side == Direction.UP) && entity instanceof MetaMachine machine
                        ? machine.getTraitOrThrow(BotaniaHatches.class).port() : null, blocks);
    }

    private BotaniaManaPort port() {
        if (port == null) port = new BotaniaManaPort(mana, getLevel(), getBlockPos(), tank);
        return port;
    }

    @Override
    public void onMachineLoad() {
        // Functional flowers bind to nearby pools without checking whether those pools can be drained.
        // Inputs still expose their receiver and spark capabilities, but must not advertise themselves as donors.
        if (!isRemote() && mana.getHandlerIO() == IO.OUT) {
            port().addToNetwork();
            subscribeServerTick(null, tank ? this::fillNeighbors : this::pushMana);
        }
    }

    @Override
    public void onMachineUnload() {
        if (port != null && mana.getHandlerIO() == IO.OUT) port.removeFromNetwork();
        port = null;
    }

    private void fillNeighbors() {
        if (getMachine().getOffsetTimer() % 20 != 0 ||
                getMachine() instanceof IControllable control && !control.isWorkingEnabled()) return;
        for (var side : Direction.values()) {
            var target = getBlockPos().relative(side);
            if (mana.getStored() == 0) return;
            if (!getLevel().hasChunkAt(target)) continue;
            var receiver = getLevel().getCapability(BotaniaCapabilities.MANA_RECEIVER, target, side.getOpposite());
            if (receiver == null || receiver.isFull() || !receiver.canReceiveManaFromBursts()) continue;
            int moved = (int) mana.extract(space(receiver, target), false);
            if (moved > 0) receiver.receiveMana(moved);
        }
    }

    /** The mana a receiver has room for, or 0 when it does not say. */
    private long space(ManaReceiver receiver, BlockPos pos) {
        if (receiver instanceof BotaniaManaPort other && other.isOutputtingPower()) return 0; // Not back and forth.
        var spark = getLevel().getCapability(BotaniaCapabilities.SPARK_ATTACHABLE, pos, Direction.UP);
        if (spark != null) return Math.max(0, spark.getAvailableSpaceForMana());
        return switch (receiver) {
            case ManaPool pool -> Math.max(0L, (long) pool.getMaxMana() - pool.getCurrentMana());
            case ManaCollector collector -> Math.max(0L, (long) collector.getMaxMana() - collector.getCurrentMana());
            default -> 0;
        };
    }

    private void pushMana() {
        if (mana.getStored() == 0 || getMachine() instanceof IControllable control && !control.isWorkingEnabled()) return;
        var side = getMachine().getFrontFacing();
        var target = getBlockPos().relative(side);
        if (!getLevel().hasChunkAt(target)) return;
        var receiver = getLevel().getCapability(BotaniaCapabilities.MANA_RECEIVER, target, side.getOpposite());
        if (!(receiver instanceof ManaPool pool) || pool.isFull()) return;
        var sparkTarget = getLevel().getCapability(BotaniaCapabilities.SPARK_ATTACHABLE, target, Direction.UP);
        long space = sparkTarget != null ? sparkTarget.getAvailableSpaceForMana() :
                Math.max(0L, (long) pool.getMaxMana() - pool.getCurrentMana());
        int moved = (int) mana.extract(Math.min(rate, Math.min(space, Integer.MAX_VALUE)), false);
        if (moved > 0) pool.receiveMana(moved);
    }
}
