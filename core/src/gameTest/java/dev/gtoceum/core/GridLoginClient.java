// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import brachy.modularui.screen.ModularPanel;
import com.gregtechceu.gtceu.api.mui.GTGuiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class GridLoginClient {
    private static int ticks, attempts;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        int port = Integer.getInteger("gtoceum.verify.loginPort", 0);
        if (port == 0) return;
        var mc = Minecraft.getInstance();
        if (++ticks > 7200) { mc.stop(); return; }
        if (mc.getOverlay() != null) return;
        if (mc.screen instanceof DisconnectedScreen) {
            if (attempts >= 2 || ticks % 40 != 0) {
                if (attempts >= 2) mc.stop();
                return;
            }
        } else if (!(mc.screen instanceof TitleScreen) || attempts > 0) return;
        if (attempts == 0) checkPanelTiming(mc);
        if (!appeng.util.Platform.formatPower(32, true).equals("32 EU/t")) {
            throw new AssertionError("Pack AE2 power display should show 32 EU/t for 32 AE/t");
        }
        String address = "127.0.0.1:" + port;
        attempts++;
        ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(address),
                new ServerData("Grid test", address, ServerData.Type.LAN), false, null);
    }

    private static void checkPanelTiming(Minecraft mc) {
        class TestPanel extends ModularPanel<TestPanel> {
            TestPanel() { super("animation_test"); }
            int duration() { return getAnimator().getDuration(); }
        }
        var panel = new TestPanel().size(100, 80);
        var screen = new GTGuiScreen(panel);
        screen.constructOverlay(mc.screen);
        try {
            screen.onResize(mc.screen.width, mc.screen.height);
            int expected = mc.getUser().getName().equals("GridWest") ? 375 : 250;
            if (!panel.isOpening() || panel.duration() != expected) {
                throw new AssertionError("Expected GregTech panel to open in " + expected + " ms, got " + panel.duration());
            }
        } finally {
            screen.getPanelManager().closeAll();
            screen.getPanelManager().dispose();
        }
    }
}
