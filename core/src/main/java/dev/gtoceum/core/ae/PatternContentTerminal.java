// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.Map;
import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.networking.IGridNodeListener;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.parts.reporting.AbstractDisplayPart;
import appeng.util.ConfigInventory;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public final class PatternContentTerminal extends AbstractDisplayPart {
    final ConfigInventory rules = ConfigInventory.configTypes(32 * 9).build();

    public PatternContentTerminal(IPartItem<?> item) { super(item, true); }

    void collect(Map<AEKey, AEKey> choices) {
        for (int row = 0; row < rules.size(); row += 9) {
            AEKey preferred = null;
            for (int slot = row; slot < row + 9; slot++) {
                var key = rules.getKey(slot);
                if (key == null) continue;
                if (preferred == null) preferred = key;
                else if (preferred.getType() == key.getType() && !preferred.equals(key))
                    choices.putIfAbsent(key, preferred);
            }
        }
    }

    void invalidate() {
        getMainNode().ifPresent(grid -> grid.getService(PatternPreferences.class).dirty = true);
    }

    @Override protected void onMainNodeStateChanged(IGridNodeListener.State reason) {
        super.onMainNodeStateChanged(reason);
        invalidate();
    }

    @Override public void readFromNBT(ValueInput input) {
        super.readFromNBT(input);
        rules.readFromChildTag(input, "Preferences");
        invalidate();
    }

    @Override public void writeToNBT(ValueOutput output) {
        super.writeToNBT(output);
        rules.writeToChildTag(output, "Preferences");
    }

    private boolean accessible(ServerPlayer player) {
        var node = getGridNode();
        return node != null && node.isActive() && player.level() == getLevel()
                && getBlockEntity().getBlockPos().distSqr(player.blockPosition()) <= 36
                && CoreAE.permitsRemoteAccess(node.getGrid(), player);
    }

    @Override public boolean onUseWithoutItem(Player player, Vec3 pos) {
        if (super.onUseWithoutItem(player, pos)) return true;
        if (player instanceof ServerPlayer server && accessible(server))
            server.openMenu(new SimpleMenuProvider((id, inv, p) -> new Editor(id, server), getName()));
        return true;
    }

    final class Editor extends AbstractContainerMenu {
        private final SimpleContainer icons = new SimpleContainer(54);
        private final ServerPlayer owner;
        private int offset;

        Editor(int id, ServerPlayer player) {
            super(MenuType.GENERIC_9x6, id);
            owner = player;
            for (int i = 0; i < 54; i++) {
                addSlot(new Slot(icons, i, 8 + i % 9 * 18, 18 + i / 9 * 18) {
                    @Override public boolean mayPickup(Player player) { return false; }
                    @Override public boolean mayPlace(ItemStack stack) { return false; }
                });
            }
            addStandardInventorySlots(player.getInventory(), 8, 139);
            render();
        }

        private void render() {
            icons.clearContent();
            for (int i = 0; i < 45 && offset + i < rules.size(); i++) {
                var key = rules.getKey(offset + i);
                if (key != null) icons.setItem(i, key instanceof AEItemKey item ? item.toStack()
                        : GenericStack.wrapInItemStack(key, key.getAmountPerUnit()));
            }
            if (offset > 0) icons.setItem(45, new ItemStack(Items.ARROW));
            if (offset + 45 < rules.size()) icons.setItem(53, new ItemStack(Items.ARROW));
            var info = new ItemStack(Items.BOOK);
            info.set(DataComponents.CUSTOM_NAME, Component.translatable("gtoceum_core.ae.preferences", offset / 45 + 1));
            icons.setItem(49, info);
        }

        @Override public boolean stillValid(Player player) { return player == owner && accessible(owner); }
        @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

        @Override public void clicked(int slot, int button, ContainerInput input, Player player) {
            if (stillValid(player) && input == ContainerInput.PICKUP && slot >= 0 && slot < slots.size()) {
                if (slot >= 54) super.clicked(slot, button, input, player);
                else if (slot == 45 && offset > 0) offset -= 45;
                else if (slot == 53 && offset + 45 < rules.size()) offset += 45;
                else if (slot < 45 && slot + offset < rules.size()) {
                    var stack = getCarried();
                    var contained = button == 1 && !stack.isEmpty() ? ContainerItemStrategies.getContainedStack(stack) : null;
                    var key = contained == null ? AEItemKey.of(stack) : contained.what();
                    rules.setStack(offset + slot, key == null ? null : new GenericStack(key, 1));
                    getHost().markForSave();
                    invalidate();
                }
                render();
            }
            sendAllDataToRemote();
        }
    }
}
