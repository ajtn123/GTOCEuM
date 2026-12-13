// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.function.BiConsumer;

import appeng.api.networking.IGridNode;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.ISubMenu;
import appeng.menu.implementations.FacilityMenu;
import appeng.menu.locator.ItemMenuHostLocator;
import de.mari_023.ae2wtlib.api.AE2wtlibAPI;
import de.mari_023.ae2wtlib.api.gui.Icon;
import de.mari_023.ae2wtlib.api.registration.AddTerminalEvent;
import de.mari_023.ae2wtlib.api.registration.WTDefinition;
import de.mari_023.ae2wtlib.api.terminal.ItemWT;
import de.mari_023.ae2wtlib.api.terminal.WTMenuHost;
import de.mari_023.ae2wtlib.api.terminal.WUTHandler;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;

/** Loaded only with AE2WTLib. Its native encoding and access pages already share the Universal Terminal. */
final class WirelessPages {
    static WirelessTerminalItem create(Item.Properties properties) {
        var item = new ItemWT(properties) {
            @Override
            public MenuType<?> getMenuType(ItemMenuHostLocator locator, Player player) {
                return FacilityMenu.TYPE;
            }
        };
        AddTerminalEvent.register(event -> event.builder("gto_facility", Host::new, FacilityMenu.TYPE, item,
                new Icon(0, 0, 16, 16, new Icon.Texture(
                        Identifier.parse("ae2:textures/item/wireless_terminal.png"), 16, 16))).addTerminal());
        return item;
    }

    private static WTDefinition nextPage(WTMenuHost host) {
        if (!host.isValid()) return null;
        var stack = host.getItemStack();
        if (!AE2wtlibAPI.isUniversalTerminal(stack)) return null;
        var current = WTDefinition.ofOrNull(stack);
        if (current == null || !WUTHandler.hasTerminal(stack, current)) return null;
        if (host instanceof Host) {
            var next = WUTHandler.nextTerminal(stack, false);
            return current == WTDefinition.of("gto_facility") && next != current ? next : null;
        }
        var next = switch (current.terminalName()) {
            case "pattern_access" -> WTDefinition.of("pattern_encoding");
            case "pattern_encoding" -> WTDefinition.of("pattern_access");
            default -> null;
        };
        return next != null && WUTHandler.hasTerminal(stack, next) ? next : null;
    }

    static boolean canSwitch(Object target) {
        return target instanceof WTMenuHost host && nextPage(host) != null;
    }

    static void switchPage(ServerPlayer player, Object target) {
        if (!(target instanceof WTMenuHost host) || host.getPlayer() != player) return;
        var next = nextPage(host);
        if (next == null) return;
        WUTHandler.setCurrentTerminal(player, host.getLocator(), host.getItemStack(), next);
        WUTHandler.open(player, host.getLocator(), true);
    }

    private static final class Host extends WTMenuHost implements WirelessFacility.View {
        private final WirelessFacility.ViewCache cache = new WirelessFacility.ViewCache();

        Host(ItemWT item, Player player, ItemMenuHostLocator locator, BiConsumer<Player, ISubMenu> back) {
            super(item, player, locator, back);
        }

        @Override
        public WirelessFacility.ViewCache viewCache() {
            return cache;
        }

        @Override
        public IGridNode getActionableNode() {
            return getLinkStatus().connected() && isValid() ? super.getActionableNode() : null;
        }
    }
}
