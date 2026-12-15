// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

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
        String address = "127.0.0.1:" + port;
        attempts++;
        ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(address),
                new ServerData("Grid test", address, ServerData.Type.LAN), false, null);
    }
}
