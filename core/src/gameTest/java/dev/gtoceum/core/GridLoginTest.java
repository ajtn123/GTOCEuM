// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import appeng.core.definitions.AEItems;
import net.minecraft.world.item.Items;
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
    private static final Map<UUID, Integer> screens = new LinkedHashMap<>();
    private static int ticks;
    private static boolean returning;
    private static int recovered;

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!Boolean.getBoolean("gtoceum.verify.logins")) return;
        var player = event.getEntity();
        screens.put(player.getUUID(), 0);
        int count = visits.merge(player.getUUID(), 1, Integer::sum);
        GtoceumCore.LOGGER.info("Grid login {} visit {}", player.getUUID(), count);
        if (count == 1) {
            var issued = AEItems.ISSUE_ITEM_CELL.stack();
            StorageCells.getCellInventory(issued, null).insert(AEItemKey.of(Items.BRICKS), 32,
                    Actionable.MODULATE, IActionSource.empty());
            player.getInventory().setItem(7, issued);
            player.getInventory().setItem(8, AEItems.ISSUE_FLUID_CELL.stack());
            var level = player.level().getServer().overworld();
            int x = 20 + visits.size();
            level.setChunkForced(x, 20, true);
            if (!MachinePortTest.buildTower(level, new BlockPos(x * 16 + 8, 240, 328), player.getUUID()).isFormed())
                throw new IllegalStateException("Multiplayer tower formation");
            level.setBlockAndUpdate(new BlockPos(x * 16 + 8, 239, 328),
                    appeng.core.definitions.AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        } else {
            var stack = player.getInventory().getItem(7);
            if (!stack.is(AEItems.ISSUE_ITEM_CELL.asItem())
                    || StorageCells.getCellInventory(stack, null).extract(AEItemKey.of(Items.BRICKS), 64,
                    Actionable.SIMULATE, IActionSource.empty()) != 32
                    || !player.getInventory().getItem(8).is(AEItems.ISSUE_FLUID_CELL.asItem())) {
                throw new IllegalStateException("Lost portable cell contents on reconnect");
            }
            GtoceumCore.LOGGER.info("Portable cell reconnect passed");
        }
    }

    private static appeng.api.networking.IGridNode node(net.minecraft.server.level.ServerLevel level, int x) {
        var machine = com.gregtechceu.gtceu.api.machine.MetaMachine.getMachine(level, new BlockPos(x * 16 + 8, 240, 328));
        return ((com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine) machine).getMainNode().getNode();
    }

    @SubscribeEvent
    public static void closed(net.neoforged.neoforge.event.entity.player.PlayerContainerEvent.Close event) {
        if (!Boolean.getBoolean("gtoceum.verify.logins") || !(event.getContainer()
                instanceof appeng.menu.me.common.MEStorageMenu menu)) return;
        var id = event.getEntity().getUUID();
        if (menu.getType() == appeng.menu.me.common.MEStorageMenu.PORTABLE_ITEM_CELL_TYPE) screens.put(id, 1);
        if (menu.getType() == appeng.menu.me.common.MEStorageMenu.PORTABLE_FLUID_CELL_TYPE) screens.replace(id, 1, 2);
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
            if (player == null || screens.get(first) != 2 || screens.get(second) != 2 || !player.connection.hasClientLoaded() ||
                    !server.getPlayerList().getPlayer(second).connection.hasClientLoaded()) return;
            if (WirelessGrid.transfer(a, GTValues.LV, 700, true, now) != 700) throw new IllegalStateException("Deposit");
            returning = true;
            player.connection.disconnect(Component.literal("Grid rejoin"));
            return;
        }
        if (player == null || visits.get(first) < 2) return;
        if (recovered == 0 && WirelessGrid.transfer(a, GTValues.LV, 701, false, now) != 700)
            throw new IllegalStateException("Lost or duplicated charge after login");
        if (++recovered >= 100 && screens.get(first) == 2) {
            GtoceumCore.LOGGER.info("Multiplayer grid reconnect passed");
            server.halt(false);
        }
    }
}
