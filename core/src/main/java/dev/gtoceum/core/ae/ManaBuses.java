// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.behaviors.ExternalStorageStrategy;
import appeng.api.behaviors.StackExportStrategy;
import appeng.api.behaviors.StackImportStrategy;
import appeng.api.behaviors.StackTransferContext;
import appeng.api.config.Actionable;
import appeng.api.config.Settings;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.parts.storagebus.StorageBusPart;
import dev.gtoceum.core.integration.magic.BotaniaManaPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;
import org.slf4j.LoggerFactory;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.api.mana.ManaReceiver;
import velrondevs.botania.common.block.block_entity.mana.ManaPoolBlockEntity;

/** Bridges only receivers whose exact debit and credit semantics are known. */
record ManaBuses(ServerLevel level, BlockPos target, Direction face)
        implements StackImportStrategy, StackExportStrategy, ExternalStorageStrategy {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger(ManaBuses.class);
    private static final ManaKey KEY = ManaKey.INSTANCE;

    private @Nullable ManaReceiver receiver() {
        if (!level.isLoaded(target)) return null;
        var receiver = level.getCapability(BotaniaCapabilities.MANA_RECEIVER, target, face);
        return receiver instanceof ManaPoolBlockEntity || receiver instanceof BotaniaManaPort ? receiver : null;
    }

    private @Nullable IPart part(Direction side) {
        var pos = target.relative(side);
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof IPartHost host)) return null;
        return host.getPart(side.getOpposite());
    }

    private @Nullable IGrid grid() {
        var part = part(face);
        var node = part == null ? null : part.getGridNode();
        return node == null ? null : node.getGrid();
    }

    /** A sided view of a physical pool is not another inventory. Choose one active mount per grid. */
    private @Nullable Direction storageFace(@Nullable IGrid grid) {
        if (grid == null) return null;
        Direction writeOnly = null;
        for (var side : Direction.values()) {
            if (part(side) instanceof StorageBusPart bus && bus.isActive() && bus.partitionAllows(KEY)) {
                var node = bus.getGridNode();
                if (node == null || node.getGrid() != grid) continue;
                var access = bus.getConfigManager().getSetting(Settings.ACCESS);
                if (access.isAllowExtraction()) return side;
                if (writeOnly == null && access.isAllowInsertion()) writeOnly = side;
            }
        }
        return writeOnly;
    }

    @Override
    public boolean transfer(StackTransferContext context) {
        if (!context.isKeyTypeEnabled(ManaKey.TYPE) || context.isInFilter(KEY) == context.isInverted()) return false;
        var from = receiver();
        if (from == null || storageFace(grid()) != null) return false;
        int perOperation = ManaKey.TYPE.getAmountPerOperation();
        long available = extract(from, (long) context.getOperationsRemaining() * perOperation, true);
        if (available == 0) return false;
        var inventory = context.getInternalStorage().getInventory();
        var source = context.getActionSource();
        long accepted = inventory.insert(KEY, available, Actionable.SIMULATE, source);
        long debited = extract(from, accepted, false);
        if (debited == 0) return false;
        long inserted = inventory.insert(KEY, debited, Actionable.MODULATE, source);
        if (inserted < debited) {
            long refund = debited - inserted;
            if (from instanceof BotaniaManaPort port) port.refundMana(refund);
            else insert(from, refund, false);
        }
        if (inserted > 0) context.reduceOperationsRemaining(Math.ceilDiv(inserted, perOperation));
        return inserted > 0;
    }

    @Override
    public long transfer(StackTransferContext context, AEKey key, long amount) {
        if (key != KEY || amount <= 0 || storageFace(grid()) != null) return 0;
        var to = receiver();
        if (to == null) return 0;
        var inventory = context.getInternalStorage().getInventory();
        var source = context.getActionSource();
        long fit = insert(to, amount, true);
        if (fit == 0) return 0;
        long debited = StorageHelper.poweredExtraction(context.getEnergySource(), inventory, key, fit, source);
        long inserted = insert(to, debited, false);
        if (inserted < debited) {
            long leftover = debited - inserted;
            leftover -= inventory.insert(key, leftover, Actionable.MODULATE, source);
            if (leftover > 0) {
                LOG.error("Mana export to {} in {}: target refused transfer and network refund failed for {} mana",
                        target, level.dimension().identifier(), leftover);
            }
        }
        return inserted;
    }

    @Override
    public long push(AEKey key, long amount, Actionable mode) {
        var to = receiver();
        return key == KEY && to != null && storageFace(grid()) == null ? insert(to, amount, mode.isSimulate()) : 0;
    }

    @Override
    public @Nullable MEStorage createWrapper(boolean extractableOnly, Runnable changed) {
        if (receiver() == null) return null;
        return new MEStorage() {
            private @Nullable ManaReceiver mounted() {
                return !(part(face) instanceof StorageBusPart) || storageFace(grid()) == face ? receiver() : null;
            }

            @Override
            public long insert(AEKey key, long amount, Actionable mode, IActionSource source) {
                var to = mounted();
                long moved = key == KEY && to != null ? ManaBuses.insert(to, amount, mode.isSimulate()) : 0;
                if (moved > 0 && !mode.isSimulate()) changed.run();
                return moved;
            }

            @Override
            public long extract(AEKey key, long amount, Actionable mode, IActionSource source) {
                var from = mounted();
                long moved = key == KEY && from != null ? ManaBuses.extract(from, amount, mode.isSimulate()) : 0;
                if (moved > 0 && !mode.isSimulate()) changed.run();
                return moved;
            }

            @Override public boolean requiresLiveAvailability() { return true; }

            @Override public void getAvailableStacks(KeyCounter out) {
                var from = mounted();
                if (from == null) return;
                long amount = ManaBuses.extract(from, Long.MAX_VALUE, true);
                // An input-only hatch is never available storage, even in read-all mode.
                if (amount > 0) out.add(KEY, amount);
            }

            @Override public Component getDescription() { return ManaKey.NAME; }
        };
    }

    private static long insert(ManaReceiver receiver, long amount, boolean simulate) {
        if (amount <= 0) return 0;
        if (receiver instanceof BotaniaManaPort port) return port.insertMana(amount, simulate);
        var pool = (ManaPoolBlockEntity) receiver;
        int before = pool.getCurrentMana();
        int fit = (int) Math.min(amount, Math.max(0L, (long) pool.getMaxMana() - before));
        if (fit == 0 || simulate) return fit;
        pool.receiveMana(fit);
        return pool.getCurrentMana() - before;
    }

    private static long extract(ManaReceiver receiver, long amount, boolean simulate) {
        if (amount <= 0) return 0;
        if (receiver instanceof BotaniaManaPort port) return port.extractMana(amount, simulate);
        int before = receiver.getCurrentMana();
        int fit = (int) Math.min(amount, before);
        if (fit == 0 || simulate) return fit;
        receiver.receiveMana(-fit);
        return before - receiver.getCurrentMana();
    }
}
