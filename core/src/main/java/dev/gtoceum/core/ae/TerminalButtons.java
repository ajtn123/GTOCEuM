// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.menu.AEBaseMenu;
import appeng.menu.implementations.PatternAccessTermMenu;
import appeng.menu.me.crafting.CraftConfirmMenu;
import appeng.menu.me.items.PatternEncodingTermMenu;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;

final class TerminalButtons {
    static void init() {
        NeoForge.EVENT_BUS.addListener(TerminalButtons::buttons);
    }

    private static void buttons(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)
                || !(screen.getMenu() instanceof AEBaseMenu menu)) return;
        int x = screen.getLeftPos() + screen.getImageWidth() - 18;
        int y = screen.getTopPos() - 18;
        if (menu instanceof CraftConfirmMenu) {
            add(event, menu, x, y, TerminalAction.ORDER, "+", "order_missing");
        } else if (menu.getTarget() instanceof DualTerminal
                || CoreAE.hasWirelessPages() && WirelessPages.canSwitch(menu.getTarget())) {
            if (menu instanceof PatternEncodingTermMenu) {
                add(event, menu, x, y, TerminalAction.SWITCH, "⇄", "manage");
                add(event, menu, x - 19, y, TerminalAction.NEXT, "›", "next");
                add(event, menu, x - 38, y, TerminalAction.SEND, "→", "send");
                add(event, menu, x - 57, y, TerminalAction.BATCH, "⇉", "batch");
                add(event, menu, x - 76, y, TerminalAction.ORDER, "+", "order");
            } else if (menu instanceof PatternAccessTermMenu) {
                add(event, menu, x, y, TerminalAction.SWITCH, "⇄", "encode");
            } else if (menu instanceof appeng.menu.implementations.FacilityMenu) {
                add(event, menu, x, y, TerminalAction.SWITCH, "⇄", "next_page");
            }
        }
    }

    private static void add(ScreenEvent.Init.Post event, AEBaseMenu menu, int x, int y, int action,
            String text, String label) {
        if (y < 0 && event.getScreen() instanceof AbstractContainerScreen<?> screen) {
            y = screen.getTopPos() + screen.getLeftPos() + screen.getImageWidth() - 18 - x;
            x = Math.max(0, screen.getLeftPos() - 42);
        }
        event.addListener(Button.builder(Component.literal(text), button ->
                ClientPacketDistributor.sendToServer(new TerminalAction(menu.containerId, action)))
                .bounds(x, y, 18, 17)
                .tooltip(Tooltip.create(Component.translatable("gtoceum_core.ae." + label))).build());
    }
}
