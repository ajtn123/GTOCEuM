// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import xaero.map.WorldMapSession;
import xaero.map.controls.ControlsRegister;
import xaero.map.gui.GuiMap;

/** Loaded only with Xaero's World Map. Leave its current dimension, zoom and bindings under Xaero's control. */
final class WorldMapLink {
    private WorldMapLink() {}

    static boolean matches(KeyEvent key) {
        return ControlsRegister.keyOpenMap.matches(key);
    }

    static boolean open(Screen parent) {
        var mc = Minecraft.getInstance();
        var session = WorldMapSession.getCurrentSession();
        if (session == null || !session.isUsable() || mc.getCameraEntity() == null) return false;
        mc.setScreen(new GuiMap(parent, parent, session.getMapProcessor(), mc.getCameraEntity()));
        return true;
    }
}
