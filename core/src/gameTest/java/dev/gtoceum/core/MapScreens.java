// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.GTCEu;
import dev.gtoceum.core.client.FacilityWaypoints;
import dev.gtoceum.core.client.GridScreen;
import dev.gtoceum.core.common.wireless.energy.GridOverview;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import xaero.hud.minimap.BuiltInHudModules;

import java.util.List;

/** Synthetic grid locations, real GUI events and the active minimap session on each login. */
final class MapScreens {
    private static final GlobalPos HERE = GlobalPos.of(Level.OVERWORLD, new BlockPos(-42, 72, -83));
    private static final GlobalPos REMOTE = GlobalPos.of(Level.NETHER, new BlockPos(17, 60, 48));
    private static int ticks;
    private static boolean checkedRejoin;

    static boolean tick(Minecraft mc, int attempts) {
        if (attempts == 0 || mc.player == null || mc.player.tickCount < 12
                || (attempts == 1 ? ticks >= 30 : checkedRejoin)) return false;
        var session = BuiltInHudModules.MINIMAP.getCurrentSession();
        if (session == null || ticks == 0 && mc.screen != null) return true;
        var pins = session.getWorldManager().getCustomWaypoints(GTCEu.id(GTCEu.MOD_ID));
        if (attempts > 1) {
            if (FacilityWaypoints.pinned(REMOTE) || !pins.isEmpty())
                throw new AssertionError("Waypoint survived disconnect");
            FacilityWaypoints.toggle(HERE, Component.literal("New session"));
            if (pins.size() != 1 || pins.values().iterator().next().isDisabled())
                throw new AssertionError("Waypoint sent to stale session");
            FacilityWaypoints.toggle(HERE, Component.literal("New session"));
            checkedRejoin = true;
            GtoceumCore.LOGGER.info("Map session reset passed");
            return false;
        }
        switch (++ticks) {
            case 1 -> {
                GridScreen.open(new GridOverview(Level.OVERWORLD.identifier().toString(), List.of(
                        new GridOverview.Tower(HERE, 5, 8192, "134217728", "268435456"),
                        new GridOverview.Tower(GlobalPos.of(Level.OVERWORLD, new BlockPos(170, 68, 109)),
                                6, 32768, "50331648", "104857600"),
                        new GridOverview.Tower(REMOTE, 7, 131072, "0", "536870912")), "8200", "4096"));
                click(mc, "pin");
                if (!FacilityWaypoints.pinned(HERE) || pins.size() != 1 || pins.values().iterator().next().isDisabled())
                    throw new AssertionError("Grid pin missing in Xaero");
            }
            case 10 -> GridLoginClient.capture(mc, "grid-map");
            case 14 -> {
                click(mc, "unpin");
                if (FacilityWaypoints.pinned(HERE) || !pins.isEmpty()) throw new AssertionError("Grid unpin");
                FacilityWaypoints.toggle(HERE, Component.literal("Storage"));
                FacilityWaypoints.toggle(REMOTE, Component.literal("Remote"));
                var remote = pins.values().iterator().next();
                if (!FacilityWaypoints.pinned(REMOTE) || pins.size() != 1 || !remote.isDisabled()
                        || remote.getX() != REMOTE.pos().getX()) throw new AssertionError("Cross-dimension pin");
                click(mc, "map");
            }
            case 30 -> {
                if (mc.screen == null || !mc.screen.getClass().getName().equals("xaero.map.gui.GuiMap"))
                    throw new AssertionError("World map did not open " + mc.screen);
                mc.setScreen(null);
                GtoceumCore.LOGGER.info("Grid and dimension-aware map pins passed");
            }
        }
        return true;
    }

    private static void click(Minecraft mc, String key) {
        String label = I18n.get("gtoceum_core.grid." + key);
        mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> button.getMessage().getString().equals(label)).findFirst()
                .orElseThrow(() -> new AssertionError("Grid button " + label)).onPress(new KeyEvent(257, 0, 0));
    }
}
