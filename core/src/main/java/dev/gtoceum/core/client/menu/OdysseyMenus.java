// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import dev.gtoceum.core.GtoceumCore;

@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class OdysseyMenus {
    private OdysseyMenus() {}

    public static boolean enabled() {
        return ModList.get().isLoaded("modernui") && !Boolean.getBoolean("gtoceum.vanillaMenus");
    }

    public static boolean isTitle(Screen screen) {
        return screen instanceof TitleScreen || (enabled() && MenuFragment.isTitle(screen));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void open(ScreenEvent.Opening event) {
        var screen = event.getNewScreen();
        if (screen == null || !enabled()) return;
        var mc = Minecraft.getInstance();
        if (screen.getClass() == TitleScreen.class && !mc.isDemo()) {
            event.setNewScreen(MenuFragment.create(mc, screen, false));
        } else if (screen.getClass() == GenericMessageScreen.class && !mc.isDemo()
                && screen.getTitle().getContents() instanceof TranslatableContents message
                && (message.getKey().equals("selectWorld.data_read") || message.getKey().equals("selectWorld.resource_load"))) {
            event.setNewScreen(new GenericMessageScreen(screen.getTitle()) {
                @Override
                public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
                    OrbitBackdrop.draw(graphics);
                }
            });
        } else if (screen.getClass() == PauseScreen.class && ((PauseScreen) screen).showsPauseMenu()
                && mc.player != null && !mc.isDemo()) {
            event.setNewScreen(MenuFragment.create(mc, screen, true));
        }
    }

    @SubscribeEvent
    public static void remember(ClientPlayerNetworkEvent.LoggingIn event) {
        if (enabled()) LastSession.record(Minecraft.getInstance());
    }
}
