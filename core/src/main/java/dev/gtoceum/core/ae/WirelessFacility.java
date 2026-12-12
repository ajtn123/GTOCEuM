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

    public static final class Host extends WirelessTerminalMenuHost<WirelessFacility> implements FacilityMenu.Host {
        private Set<Address> view;

        Host(WirelessFacility item, Player player, ItemMenuHostLocator locator) {
            super(item, player, locator, (p, menu) -> item.openFromInventory(p, locator));
            view = Set.copyOf(getItemStack().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                    .copyTag().read("facilityView", Address.CODEC.listOf()).orElse(List.of()));
        }

        @Override
        public IGridNode getActionableNode() {
            return getLinkStatus().connected() && isValid() ? super.getActionableNode() : null;
        }

        @Override
        public Set<Address> getView() {
            return view;
        }

        @Override
        public void saveView(Set<Address> addresses) {
            view = Set.copyOf(addresses);
            CustomData.update(DataComponents.CUSTOM_DATA, getItemStack(), tag ->
                    tag.store("facilityView", Address.CODEC.listOf(), List.copyOf(view)));
        }
    }
}
