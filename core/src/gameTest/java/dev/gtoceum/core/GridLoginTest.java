// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import appeng.core.definitions.AEItems;
import appeng.integration.modules.curios.CuriosIntegration;
import appeng.menu.locator.ItemMenuHostLocator;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.gregtechceu.gtceu.api.GTValues;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import dev.gtoceum.core.ae.LiveCraftingTest;
import dev.gtoceum.core.api.space.MultiplayerFactory;
import dev.gtoceum.core.ae.AutomationFixture;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.handler.timeout.ReadTimeoutHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.lang.reflect.Field;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Disposable loopback server. Keep one player working while the other disconnects and rejoins. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class GridLoginTest {
    static final int TIMEOUT_SCALE = Integer.getInteger("gtoceum.verify.loginTimeoutScale", 1);
    static final long SESSION_TICKS = 7200L * TIMEOUT_SCALE;
    // Generate spawn, platforms, towers and both ends of the connector before the clients enter configuration.
    // No forced tickets here. The Plant must still leave memory when its owner disconnects.
    private static final List<ChunkPos> TERRAIN = List.of(
            new ChunkPos(-1, -1), new ChunkPos(-1, 0), new ChunkPos(0, -1), new ChunkPos(0, 0),
            new ChunkPos(2, 2), new ChunkPos(3, 2), new ChunkPos(4, 2),
            new ChunkPos(2, 3), new ChunkPos(3, 3), new ChunkPos(4, 3),
            new ChunkPos(21, 20), new ChunkPos(22, 20), new ChunkPos(95, 100), new ChunkPos(100, 100));
    private static int prepared;
    private static final Map<UUID, Integer> visits = new LinkedHashMap<>();
    private static final Map<UUID, Integer> screens = new LinkedHashMap<>();
    private static int ticks;
    private static boolean returning;
    private static LiveCraftingTest crafting;
    private static MultiplayerFactory factory;
    private static final Map<UUID, AutomationFixture> automation = new LinkedHashMap<>();
    private static int recovered, reading;
    private static DeathLifecycle deaths;
    private static final java.util.Map<java.util.UUID, HudFixture> hud = new java.util.HashMap<>();
    private static dev.gtoceum.core.ae.LivePermissions permissions;
    private static java.util.concurrent.CompletableFuture<Void> reloading;

    // The watchdog and the test clock do not control Netty's separate read timeout.
    static void scaleReadTimeout(Connection connection) {
        if (TIMEOUT_SCALE <= 1) return;
        if (!(connection.getRemoteAddress() instanceof InetSocketAddress peer) || !peer.getAddress().isLoopbackAddress())
            throw new IllegalStateException("Expected a loopback test connection");
        var pipeline = connection.channel().pipeline();
        var reader = pipeline.get(ReadTimeoutHandler.class);
        if (reader == null) throw new IllegalStateException("Missing connection read timeout");
        // Configuration and play share a channel. Apply the scaled vanilla timeout once.
        long ms = 30_000L * TIMEOUT_SCALE;
        if (reader.getReaderIdleTimeInMillis() >= ms) return;
        pipeline.replace(reader, pipeline.context(reader).name(), new ReadTimeoutHandler(ms, TimeUnit.MILLISECONDS));
        GtoceumCore.LOGGER.info("Multiplayer test read timeout {} ms", ms);
    }

    // Vanilla starts its 15 s reply timer when it queues the ping. On a slow test host the server
    // can still be encoding recipes when the timer expires. Netty's read timeout is independent.
    @SubscribeEvent
    public static void beforeTick(ServerTickEvent.Pre event) {
        if (TIMEOUT_SCALE <= 1 || !Boolean.getBoolean("gtoceum.verify.logins")) return;
        // Registry and pack negotiation can take place long before PlayerLoggedInEvent.
        for (var connection : List.copyOf(event.getServer().getConnection().getConnections())) {
            if (connection.isConnected() && connection.getPacketListener() instanceof ServerCommonPacketListenerImpl listener) {
                String name = listener.getOwner().name();
                trace(connection, name);
                ReplyWindow.extend(listener, name);
            }
        }
    }

    private static void trace(Connection connection, String player) {
        var pipeline = connection.channel().pipeline();
        if (pipeline.get(LinkTrace.class) != null) return;
        scaleReadTimeout(connection);
        pipeline.addBefore(pipeline.context(connection).name(), "login_trace", new LinkTrace(player));
    }

    // Only the loopback test server installs LinkTrace. Keep the original challenge and require a
    // real reply. Even when no reply arrives, the deadline cannot drift beyond scale * 15 seconds.
    private static final class ReplyWindow {
        private static final int INTERVAL = ServerCommonPacketListenerImpl.LATENCY_CHECK_INTERVAL;
        private static final Field PENDING = field("keepAlivePending");
        private static final Field CHALLENGE = field("keepAliveChallenge");
        private static final Field START = field("keepAliveTime");

        private static Field field(String name) {
            try {
                var field = ServerCommonPacketListenerImpl.class.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }

        static void extend(ServerCommonPacketListenerImpl listener, String player) {
            try {
                if (!PENDING.getBoolean(listener)) return;
                long now = Util.getMillis();
                long start = START.getLong(listener);
                if (now - start < INTERVAL / 2) return;
                long challenge = CHALLENGE.getLong(listener);
                long adjusted = Math.min(now, challenge + (TIMEOUT_SCALE - 1L) * INTERVAL);
                if (adjusted <= start) return;
                if (start == challenge)
                    GtoceumCore.LOGGER.info("Allowing up to {} ms for {} to reply to the test keepalive",
                            (long) TIMEOUT_SCALE * INTERVAL, player);
                START.setLong(listener, adjusted);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Cannot adjust test keepalive deadline", e);
            }
        }
    }

    // A disconnect during a recipe sync can surface as a split payload error after the channel has closed.
    // Record the server's reason and the delay of any outstanding keepalive before that information is lost.
    private static final class LinkTrace extends ChannelDuplexHandler {
        private final String player;
        private long sent = -1;
        private boolean closing;

        LinkTrace(String player) { this.player = player; }

        @Override public void write(ChannelHandlerContext ctx, Object message, ChannelPromise promise) throws Exception {
            if (message instanceof ClientboundKeepAlivePacket ping) {
                sent = ping.getId();
                long queued = Util.getMillis() - sent;
                if (queued >= 5000) GtoceumCore.LOGGER.info("Test keepalive for {} queued for {} ms", player, queued);
            }
            if (!closing && message instanceof ClientboundDisconnectPacket exit) {
                closing = true;
                GtoceumCore.LOGGER.info("Test server disconnecting {}: {}", player, exit.reason().getString());
            }
            super.write(ctx, message, promise);
        }

        @Override public void channelRead(ChannelHandlerContext ctx, Object message) throws Exception {
            if (message instanceof ServerboundKeepAlivePacket && sent != -1) {
                long elapsed = Util.getMillis() - sent;
                if (elapsed >= 5000) GtoceumCore.LOGGER.info("Test keepalive for {} took {} ms", player, elapsed);
                sent = -1;
            }
            super.channelRead(ctx, message);
        }

        @Override public void channelInactive(ChannelHandlerContext ctx) throws Exception {
            if (sent != -1) GtoceumCore.LOGGER.warn("Test connection for {} closed with keepalive pending for {} ms",
                    player, Util.getMillis() - sent);
            super.channelInactive(ctx);
        }
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!Boolean.getBoolean("gtoceum.verify.logins")) return;
        var player = (net.minecraft.server.level.ServerPlayer) event.getEntity();
        trace(player.connection.getConnection(), player.getGameProfile().name());
        ExternalPacks.server(player.level().getServer());
        screens.put(player.getUUID(), 0);
        int count = visits.merge(player.getUUID(), 1, Integer::sum);
        GtoceumCore.LOGGER.info("Grid login {} visit {}", player.getUUID(), count);
        if (count == 1) {
            var issued = AEItems.ISSUE_ITEM_CELL.stack();
            StorageCells.getCellInventory(issued, null).insert(AEItemKey.of(Items.BRICKS), 32,
                    Actionable.MODULATE, IActionSource.empty());
            var terminal = new ItemStack(dev.gtoceum.core.ae.CoreAE.ISSUE_TERMINAL.get());
            terminal.set(net.minecraft.core.component.DataComponents.CONTAINER,
                    net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(
                            issued.copy(), AEItems.ISSUE_ITEM_CELL.stack(), AEItems.ISSUE_FLUID_CELL.stack(),
                            AEItems.ISSUE_ITEM_CELL.stack(), AEItems.ISSUE_ITEM_CELL.stack())));
            player.getInventory().setItem(6, terminal);
            player.getInventory().setItem(7, issued);
            player.getInventory().setItem(8, AEItems.ISSUE_FLUID_CELL.stack());
            if (player.getGameProfile().name().equals("GridEast")) {
                for (int n : new int[]{7, 13}) {
                    var worn = AEItems.ISSUE_ITEM_CELL.stack();
                    StorageCells.getCellInventory(worn, null).insert(AEItemKey.of(Items.BRICKS), n,
                            Actionable.MODULATE, IActionSource.empty());
                    EquippedCells.equip(player, worn);
                }
            } else {
                EquippedCells.equip(player, AEItems.ISSUE_FLUID_CELL.stack());
            }
            var level = player.level().getServer().overworld();
            int base = player.getGameProfile().name().equals("GridEast") ? 48 : 64;
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                level.setBlockAndUpdate(new BlockPos(base + dx, 199, 48 + dz),
                        net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
            }
            for (int i = 0; i < SkinFixture.BLOCKS.size(); i++) {
                var pos = SkinFixture.position(base, i);
                level.setBlockAndUpdate(pos, SkinFixture.BLOCKS.get(i).defaultBlockState());
                if (level.getBlockEntity(pos) instanceof net.minecraft.world.Container container) {
                    container.setItem(0, new ItemStack(Items.DIAMOND, 16));
                    container.setItem(1, new ItemStack(Items.GOLD_INGOT, 32));
                    container.setItem(2, new ItemStack(Items.IRON_INGOT, 64));
                }
            }
            player.teleportTo(base + .5, 200, 48.5);
            hud.put(player.getUUID(), HudFixture.setup(level, player, base));
            automation.put(player.getUUID(), new AutomationFixture(player, base));
            int x = 20 + visits.size();
            level.setChunkForced(x, 20, true);
            if (!MachinePortTest.buildTower(level, new BlockPos(x * 16 + 8, 240, 328), player.getUUID()).isFormed())
                throw new IllegalStateException("Multiplayer tower formation");
            level.setBlockAndUpdate(new BlockPos(x * 16 + 8, 239, 328),
                    appeng.core.definitions.AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        } else {
            var drives = player.getInventory().getItem(6).get(net.minecraft.core.component.DataComponents.CONTAINER);
            if (drives == null || java.util.stream.StreamSupport.stream(drives.nonEmptyItems().spliterator(), false).count() != 5)
                throw new IllegalStateException("Missing installed cells on reconnect");
            var stack = player.getInventory().getItem(7);
            if (!stack.is(AEItems.ISSUE_ITEM_CELL.asItem())
                    || StorageCells.getCellInventory(stack, null).extract(AEItemKey.of(Items.BRICKS), 64,
                    Actionable.SIMULATE, IActionSource.empty()) != 32
                    || !player.getInventory().getItem(8).is(AEItems.ISSUE_FLUID_CELL.asItem())) {
                throw new IllegalStateException("Lost portable cell contents on reconnect");
            }
            checkEquipped(player);
            GtoceumCore.LOGGER.info("Portable cell reconnect passed");
        }
    }

    static ArrayList<ItemStack> checkEquipped(net.minecraft.world.entity.player.Player player) {
        boolean east = player.getGameProfile().name().equals("GridEast");
        var expected = (east ? AEItems.ISSUE_ITEM_CELL : AEItems.ISSUE_FLUID_CELL).asItem();
        var worn = new ArrayList<ItemStack>();
        CuriosIntegration.forEachStack(player, (type, index, stack) -> {
            if (stack.is(expected)) worn.add(stack);
        });
        if (worn.size() != (east ? 2 : 1) || east && !worn.stream().map(stack ->
                StorageCells.getCellInventory(stack, null).extract(AEItemKey.of(Items.BRICKS), 64,
                        Actionable.SIMULATE, IActionSource.empty())).sorted().toList().equals(java.util.List.of(7L, 13L))) {
            throw new IllegalStateException("Equipped portable cell state " + worn);
        }
        return worn;
    }

    private static appeng.api.networking.IGridNode node(net.minecraft.server.level.ServerLevel level, int x) {
        var machine = com.gregtechceu.gtceu.api.machine.MetaMachine.getMachine(level, new BlockPos(x * 16 + 8, 240, 328));
        return ((com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine) machine).getMainNode().getNode();
    }

    @SubscribeEvent
    public static void closed(net.neoforged.neoforge.event.entity.player.PlayerContainerEvent.Close event) {
        if (!Boolean.getBoolean("gtoceum.verify.logins") || !(event.getContainer()
                instanceof appeng.menu.me.common.MEStorageMenu menu)) return;
        var player = event.getEntity();
        var id = player.getUUID();
        var restore = hud.remove(id);
        if (restore != null) restore.apply(player);
        if (menu.getType() == appeng.menu.me.items.CraftingTermMenu.TYPE) {
            if (!screens.replace(id, 3, 4)) screens.replace(id, 6, 7);
            return;
        }
        boolean item = menu.getType() == appeng.menu.me.common.MEStorageMenu.PORTABLE_ITEM_CELL_TYPE;
        if (!item && menu.getType() != appeng.menu.me.common.MEStorageMenu.PORTABLE_FLUID_CELL_TYPE) return;
        boolean equipped = item == player.getGameProfile().name().equals("GridEast");
        var expected = equipped ? checkEquipped(player).getFirst() : player.getInventory().getItem(item ? 7 : 8);
        if (!(menu.getLocator() instanceof ItemMenuHostLocator locator) || locator.locateItem(player) != expected)
            throw new IllegalStateException("Portable shortcut opened the wrong stack " + menu.getLocator());
        if (equipped) GtoceumCore.LOGGER.info("Equipped shortcut passed for {}", player.getGameProfile().name());
        if (item) screens.put(id, 1);
        else screens.replace(id, 1, 2);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!Boolean.getBoolean("gtoceum.verify.logins")) return;
        var server = event.getServer();
        try {
            run(server);
        } catch (RuntimeException | AssertionError failure) {
            GtoceumCore.LOGGER.error("Multiplayer verification failed", failure);
            server.halt(false);
        }
    }

    private static void run(net.minecraft.server.MinecraftServer server) {
        if (++ticks > SESSION_TICKS || (prepared < TERRAIN.size() || ticks % 20 == 0)
                && java.nio.file.Files.exists(java.nio.file.Path.of("../../stop-login-test"))) {
            server.halt(false);
            return;
        }
        if (prepared < TERRAIN.size()) {
            var pos = TERRAIN.get(prepared++);
            server.overworld().getChunk(pos.x(), pos.z());
            if (prepared == TERRAIN.size()) GtoceumCore.LOGGER.info("Multiplayer test terrain ready");
            return;
        }
        if (deaths != null) {
            if (deaths.tick(server)) {
                GtoceumCore.LOGGER.info("Multiplayer grid reconnect passed");
                server.halt(false);
            }
            return;
        }
        for (var online : server.getPlayerList().getPlayers()) {
            if (screens.getOrDefault(online.getUUID(), 0) == 4) {
                var fixture = automation.get(online.getUUID());
                if (fixture == null || fixture.tick(online)) {
                    automation.remove(online.getUUID());
                    screens.put(online.getUUID(), 5);
                }
            }
            if (screens.replace(online.getUUID(), 2, 3)) {
                appeng.menu.MenuOpener.open(appeng.menu.me.items.CraftingTermMenu.TYPE, online,
                        appeng.menu.locator.MenuLocators.forInventorySlot(6));
            }
        }
        if (visits.size() != 2) return;
        if (crafting == null) {
            crafting = new LiveCraftingTest(server.overworld());
            factory = new MultiplayerFactory(server.overworld());
        }
        factory.tick();
        var owners = visits.keySet().iterator();
        var first = owners.next();
        var second = owners.next();
        var a = node(server.overworld(), 21);
        var b = node(server.overworld(), 22);
        if (a == null || b == null || !a.isActive() || !b.isActive()) return;
        long now = server.overworld().getGameTime();
        var player = server.getPlayerList().getPlayer(first);
        if (server.getPlayerList().getPlayer(second) == null) return;
        if (WirelessGrid.transfer(b, GTValues.LV, 333, true, now) != 333 ||
                WirelessGrid.transfer(b, GTValues.LV, 334, false, now) != 333)
            throw new IllegalStateException("Second team balance");
        if (!returning) {
            if (player == null || screens.get(first) < 5 || screens.get(second) != 5 || !player.connection.hasClientLoaded() ||
                    !server.getPlayerList().getPlayer(second).connection.hasClientLoaded()) return;
            if (++reading < 80) return;
            if (reloading == null) {
                reloading = server.reloadResources(server.getPackRepository().getSelectedIds());
                return;
            }
            if (!reloading.isDone()) return;
            reloading.join();
            // Wait for a client response after the recipe sync. Disconnecting immediately can discard
            // NeoForge's split payloads before the receiving client processes its last fragment.
            if (screens.replace(first, 5, 6)) {
                appeng.menu.MenuOpener.open(appeng.menu.me.items.CraftingTermMenu.TYPE, player,
                        appeng.menu.locator.MenuLocators.forInventorySlot(6));
                return;
            }
            if (screens.get(first) != 7) return;
            if (!crafting.readyToDisconnect(player, server.getPlayerList().getPlayer(second))) return;
            checkEquipped(player);
            checkEquipped(server.getPlayerList().getPlayer(second));
            GtoceumCore.LOGGER.info("Equipped cells survived datapack reload");
            if (WirelessGrid.transfer(a, GTValues.LV, 700, true, now) != 700) throw new IllegalStateException("Deposit");
            returning = true;
            factory.disconnect();
            player.connection.disconnect(Component.literal("Grid rejoin"));
            return;
        }
        if (player == null || visits.get(first) < 2) return;
        if (recovered == 0 && WirelessGrid.transfer(a, GTValues.LV, 701, false, now) != 700)
            throw new IllegalStateException("Lost or duplicated charge after login");
        boolean delivered = crafting.afterRejoin(player, server.getPlayerList().getPlayer(second));
        if (++recovered >= 100 && delivered && screens.get(first) == 5 && factory.verified()) {
            if (permissions == null) permissions = new dev.gtoceum.core.ae.LivePermissions(player,
                    new BlockPos(21 * 16 + 8, 240, 328));
            if (permissions.tick(player, server.getPlayerList().getPlayer(second))) deaths = new DeathLifecycle(server);
        }
    }
}
