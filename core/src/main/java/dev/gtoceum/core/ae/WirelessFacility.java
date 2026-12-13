// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.List;
import java.util.Set;

import appeng.api.networking.IFacility.Address;
import appeng.api.networking.IGridNode;
import appeng.core.AEConfig;
import appeng.helpers.WirelessTerminalMenuHost;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.implementations.FacilityMenu;
import appeng.menu.locator.ItemMenuHostLocator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.BlockHitResult;

public final class WirelessFacility extends WirelessTerminalItem {
    public WirelessFacility(Properties properties) {
        super(AEConfig.instance().getWirelessTerminalBattery(), properties);
    }

    @Override
    public MenuType<?> getMenuType() {
        return FacilityMenu.TYPE;
    }

    @Override
    public Host getMenuHost(Player player, ItemMenuHostLocator locator, BlockHitResult hit) {
        return new Host(this, player, locator);
    }

    // The menu polls every tick. Decode the address list only when the stack's custom data changes.
    static final class ViewCache {
        private CustomData data;
        private Set<Address> addresses;

        Set<Address> read(ItemStack stack) {
            var current = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
            if (data != current) {
                addresses = Set.copyOf(current.copyTag().read("facilityView", Address.CODEC.listOf()).orElse(List.of()));
                data = current;
            }
            return addresses;
        }
    }

    interface View extends FacilityMenu.Host {
        ItemStack getItemStack();
        ViewCache viewCache();

        @Override
        default Set<Address> getView() {
            return viewCache().read(getItemStack());
        }

        @Override
        default void saveView(Set<Address> addresses) {
            CustomData.update(DataComponents.CUSTOM_DATA, getItemStack(), tag ->
                    tag.store("facilityView", Address.CODEC.listOf(), List.copyOf(addresses)));
        }
    }

    public static final class Host extends WirelessTerminalMenuHost<WirelessFacility> implements View {
        private final ViewCache cache = new ViewCache();

        Host(WirelessFacility item, Player player, ItemMenuHostLocator locator) {
            super(item, player, locator, (p, menu) -> item.openFromInventory(p, locator));
        }

        @Override
        public ViewCache viewCache() {
            return cache;
        }

        @Override
        public IGridNode getActionableNode() {
            return getLinkStatus().connected() && isValid() ? super.getActionableNode() : null;
        }
    }
}
