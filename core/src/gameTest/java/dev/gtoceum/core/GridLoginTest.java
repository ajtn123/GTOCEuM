// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Disposable loopback server. Keep one player working while the other disconnects and rejoins. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class GridLoginTest {
    private static final Map<UUID, Integer> visits = new LinkedHashMap<>();
    private static int ticks;
    private static boolean returning;
    private static int recovered;

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!Boolean.getBoolean("gtoceum.verify.logins")) return;
        var player = event.getEntity();
        int count = visits.merge(player.getUUID(), 1, Integer::sum);
        GtoceumCore.LOGGER.info("Grid login {} visit {}", player.getUUID(), count);
        if (count == 1) {
            var level = player.level().getServer().overworld();
            int x = 20 + visits.size();
            level.setChunkForced(x, 20, true);
            if (!MachinePortTest.buildTower(level, new BlockPos(x * 16 + 8, 240, 328), player.getUUID()).isFormed())
                throw new IllegalStateException("Multiplayer tower formation");
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!Boolean.getBoolean("gtoceum.verify.logins")) return;
        var server = event.getServer();
        if (++ticks > 7200) {
            server.halt(false);
            return;
        }
        if (visits.size() != 2) return;
        var owners = visits.keySet().iterator();
        var first = owners.next();
        var second = owners.next();
        var grid = WirelessGrid.get(server.overworld());
        long now = server.overworld().getGameTime();
        var player = server.getPlayerList().getPlayer(first);
        if (server.getPlayerList().getPlayer(second) == null) return;
        if (grid.transfer(second, GTValues.LV, 333, true, now) != 333 ||
                grid.transfer(second, GTValues.LV, 334, false, now) != 333)
            throw new IllegalStateException("Second team balance");
        if (!returning) {
            if (player == null || player.tickCount < 40 || !player.connection.hasClientLoaded() ||
                    !server.getPlayerList().getPlayer(second).connection.hasClientLoaded()) return;
            if (grid.transfer(first, GTValues.LV, 700, true, now) != 700) throw new IllegalStateException("Deposit");
            returning = true;
            player.connection.disconnect(Component.literal("Grid rejoin"));
            return;
        }
        if (player == null || visits.get(first) < 2) return;
        if (recovered == 0 && grid.transfer(first, GTValues.LV, 701, false, now) != 700)
            throw new IllegalStateException("Lost or duplicated charge after login");
        if (++recovered == 100) {
            GtoceumCore.LOGGER.info("Multiplayer grid reconnect passed");
            server.halt(false);
        }
    }
}
