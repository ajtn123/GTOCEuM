// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.glodblock.github.extendedae.common.tileentities.TileWirelessConnector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Reuse the dedicated tower unload cycles. Only the remote end and its drive leave memory. */
public final class ConnectorTest {
    private static final BlockPos HOME = new BlockPos(1528, 226, 1608);
    private static final BlockPos REMOTE = HOME.east(80);
    private static final AEItemKey KEY = AEItemKey.of(Items.AMETHYST_SHARD);

    public static void prepare(ServerLevel level) {
        level.setChunkForced(95, 100, true);
        level.getChunk(95, 100);
    }

    public static boolean ticking(ServerLevel level) {
        return level.isPositionEntityTicking(HOME) && level.isPositionEntityTicking(REMOTE);
    }

    public static void place(ServerLevel level) {
        if (!ticking(level)) throw new IllegalStateException("Connector chunks must be ticking before placement");
        var block = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("extendedae:wireless_connect")).orElseThrow();
        for (var pos : new BlockPos[]{HOME, REMOTE}) {
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            level.setBlockAndUpdate(pos.below(), AEBlocks.DENSE_ENERGY_CELL.block().defaultBlockState());
            var cell = (EnergyCellBlockEntity) level.getBlockEntity(pos.below());
            cell.injectAEPower(cell.getAEMaxPower(), Actionable.MODULATE);
        }
        level.setBlockAndUpdate(REMOTE.above(), AEBlocks.DRIVE.block().defaultBlockState());
        var drive = (DriveBlockEntity) level.getBlockEntity(REMOTE.above());
        drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        var home = connector(level, HOME);
        home.setFrequency(home.getNewFreq());
        connector(level, REMOTE).setFrequency(home.getFrequency());
    }

    private static TileWirelessConnector connector(ServerLevel level, BlockPos pos) {
        return (TileWirelessConnector) level.getBlockEntity(pos);
    }

    public static appeng.api.networking.IManagedGridNode remote(ServerLevel level) {
        return connector(level, REMOTE).getMainNode();
    }

    /** Only call after a successful transfer. Looking up either cell during unload can pull its chunk back in. */
    public static double recharge(ServerLevel level) {
        double supplied = 0;
        for (var pos : new BlockPos[]{HOME, REMOTE}) {
            var cell = (EnergyCellBlockEntity) level.getBlockEntity(pos.below());
            double missing = cell.getAEMaxPower() - cell.getAECurrentPower();
            supplied += missing - cell.injectAEPower(missing, Actionable.MODULATE);
        }
        return supplied;
    }

    public static void throughput(ServerLevel level, int round) {
        var done = new CompletableFuture<Void>();
        Consumer<ServerTickEvent.Post> sample = new Consumer<>() {
            int tick;
            @Override public void accept(ServerTickEvent.Post event) {
                if (done.isDone()) return;
                try {
                    transfer(level, 20 * round + tick);
                    if (++tick == 20) done.complete(null);
                } catch (RuntimeException | AssertionError failure) {
                    done.completeExceptionally(failure);
                }
            }
        };
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, sample);
        try {
            done.orTimeout(30, TimeUnit.SECONDS).join();
        } finally {
            NeoForge.EVENT_BUS.unregister(sample);
        }
    }

    public static void transfer(ServerLevel level, int round) {
        var a = connector(level, HOME);
        var b = connector(level, REMOTE);
        if (!a.isConnected() || !b.isConnected() || !REMOTE.equals(a.getOtherSide()) || !HOME.equals(b.getOtherSide())
                || a.getGridNode().getGrid() != b.getGridNode().getGrid() || !a.getGridNode().isActive())
            throw new IllegalStateException("ExtendedAE link failed on round " + round + ": " + a.isConnected()
                    + "/" + b.isConnected() + " peers " + a.getOtherSide() + "/" + b.getOtherSide()
                    + " nodes " + a.getMainNode().isReady() + "/" + b.getMainNode().isReady()
                    + " ticking " + ticking(level) + " frequencies " + a.getFrequency() + "/" + b.getFrequency()
                    + " same grid " + (a.getGridNode().getGrid() == b.getGridNode().getGrid())
                    + " powered " + a.getGridNode().isPowered() + "/" + b.getGridNode().isPowered());
        var inventory = a.getGridNode().getGrid().getStorageService().getInventory();
        var source = IActionSource.empty();
        if (inventory.extract(KEY, Long.MAX_VALUE, Actionable.MODULATE, source) != (round == 0 ? 0 : 4096)
                || inventory.insert(KEY, 4096, Actionable.MODULATE, source) != 4096
                || inventory.extract(KEY, Long.MAX_VALUE, Actionable.SIMULATE, source) != 4096)
            throw new IllegalStateException("Connector lost or duplicated stored items on round " + round);
    }

    public static void disconnected(ServerLevel level) {
        var a = connector(level, HOME);
        long visible = a.getGridNode().getGrid().getStorageService().getInventory()
                .extract(KEY, 1, Actionable.SIMULATE, IActionSource.empty());
        if (a.isConnected() || visible != 0 || a.getOtherSide() != null)
            throw new IllegalStateException("ExtendedAE after unload: connected=" + a.isConnected()
                    + " peer=" + a.getOtherSide() + " extractable=" + visible);
    }
}
