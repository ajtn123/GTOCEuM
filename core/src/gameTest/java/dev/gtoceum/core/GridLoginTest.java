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
            level.setBlockAndUpdate(new BlockPos(x * 16 + 8, 239, 328),
                    appeng.core.definitions.AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        }
    }

    private static appeng.api.networking.IGridNode node(net.minecraft.server.level.ServerLevel level, int x) {
        var machine = com.gregtechceu.gtceu.api.machine.MetaMachine.getMachine(level, new BlockPos(x * 16 + 8, 240, 328));
        return ((com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine) machine).getMainNode().getNode();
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
            if (player == null || player.tickCount < 40 || !player.connection.hasClientLoaded() ||
                    !server.getPlayerList().getPlayer(second).connection.hasClientLoaded()) return;
            if (WirelessGrid.transfer(a, GTValues.LV, 700, true, now) != 700) throw new IllegalStateException("Deposit");
            returning = true;
            player.connection.disconnect(Component.literal("Grid rejoin"));
            return;
        }
        if (player == null || visits.get(first) < 2) return;
        if (recovered == 0 && WirelessGrid.transfer(a, GTValues.LV, 701, false, now) != 700)
            throw new IllegalStateException("Lost or duplicated charge after login");
        if (++recovered == 100) {
            GtoceumCore.LOGGER.info("Multiplayer grid reconnect passed");
            server.halt(false);
        }
    }
}
