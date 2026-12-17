// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import appeng.client.gui.me.FacilityScreen;
import com.gregtechceu.gtceu.integration.map.WaypointManager;
import net.minecraft.client.Minecraft;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;

/** One temporary destination shared by the facility terminal and grid map. Never writes to a player's saved waypoint set. */
public final class FacilityWaypoints {
    private static final String KEY = "gtoceum_core:facility";

    private FacilityWaypoints() {}

    static void register() {
        if (WaypointManager.isActive()) FacilityScreen.setWaypointAction(
                device -> toggle(device.address().pos(), device.name()), label("facility_hint"));
    }

    public static boolean pinned(GlobalPos target) {
        return WaypointManager.isWaypointAt(KEY, target.dimension(), target.pos());
    }

    public static void toggle(GlobalPos target, Component name) {
        if (!WaypointManager.isActive()) return;
        var client = Minecraft.getInstance();
        if (client.level == null || client.player == null) return;
        boolean active = WaypointManager.toggleWaypoint(KEY, name.getString(), 0x62e3c7, target.dimension(), target.pos());
        var message = label(active ? "pinned" : "unpinned", name, target.dimension().identifier().toString(), target.pos().toShortString());
        if (client.screen == null) client.gui.setOverlayMessage(message, false);
        else client.player.sendSystemMessage(message);
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gtoceum_core.grid." + key, args);
    }
}
