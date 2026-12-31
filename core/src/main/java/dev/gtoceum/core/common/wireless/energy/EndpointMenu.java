// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;
import static dev.gtoceum.core.common.wireless.energy.METeleportationEndpointMachine.message;

/** Server-owned destination snapshot. Clicks refer to the displayed machine, never a fresh list index. */
final class EndpointMenu extends AbstractContainerMenu {
    private static final int PAGE = 18;
    private final SimpleContainer icons = new SimpleContainer(27);
    private final METeleportationEndpointMachine source;
    private final List<METeleportationEndpointMachine> options;
    final ServerPlayer traveler;
    METeleportationEndpointMachine target;
    private int offset;
    private long lastCharge = -1;

    EndpointMenu(int id, ServerPlayer player, METeleportationEndpointMachine source,
                 List<METeleportationEndpointMachine> options) {
        super(MenuType.GENERIC_9x3, id);
        for (int i = 0; i < icons.getContainerSize(); i++) {
            addSlot(new Slot(icons, i, 8 + 18 * (i % 9), 18 + 18 * (i / 9)) {
                @Override public boolean mayPickup(Player player) { return false; }
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public ItemStack remove(int count) { return ItemStack.EMPTY; }
            });
        }
        addStandardInventorySlots(player.getInventory(), 8, 85);
        this.traveler = player;
        this.source = source;
        this.options = options;
        render();
    }

    private void icon(int slot, ItemStack stack, Component text) {
        stack.set(DataComponents.CUSTOM_NAME, text);
        icons.setItem(slot, stack);
    }

    private void render() {
        icons.clearContent();
        for (int i = 0; i < PAGE && offset + i < options.size(); i++) {
            var dest = options.get(offset + i);
            icon(i, new ItemStack(dest.getLevel() == source.getLevel() ? Items.ENDER_PEARL : Items.ENDER_EYE),
                    message("route", dest.address(), formatNumbers(source.fare(dest))));
        }
        if (offset > 0) icon(18, new ItemStack(Items.ARROW), Component.translatable("spectatorMenu.previous_page"));
        if (offset + PAGE < options.size()) icon(26, new ItemStack(Items.ARROW), Component.translatable("spectatorMenu.next_page"));
    }

    @Override public boolean stillValid(Player player) { return player == traveler && source.near(traveler); }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override public void clicked(int slot, int button, ContainerInput input, Player player) {
        if (input == ContainerInput.PICKUP && button == 0 && target == null && stillValid(player)) {
            if (slot >= 0 && slot < PAGE && offset + slot < options.size()) {
                target = options.get(offset + slot);
                source.request(this);
            } else if (slot == 18 && offset > 0 || slot == 26 && offset + PAGE < options.size()) {
                offset += slot == 18 ? -PAGE : PAGE;
                render();
            }
        }
        sendAllDataToRemote();
    }

    void progress(long stored, long cost) {
        if (lastCharge == stored) return;
        lastCharge = stored;
        icon(22, new ItemStack(Items.REDSTONE), message("charging", formatNumbers(stored), formatNumbers(cost)));
        traveler.sendOverlayMessage(message("charging", formatNumbers(stored), formatNumbers(cost)));
    }

    void fail(String key) {
        traveler.closeContainer();
        traveler.sendOverlayMessage(message(key));
    }

    @Override public void removed(Player player) {
        source.cancel(this);
        super.removed(player);
    }
}
