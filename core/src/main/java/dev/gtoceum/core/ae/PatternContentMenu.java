// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.stacks.AEKey;
import appeng.helpers.InventoryAction;
import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantics;
import appeng.menu.guisync.GuiSync;
import appeng.menu.slot.FakeSlot;
import appeng.util.ConfigInventory;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Slots retain absolute rule indices while the client filters and scrolls the visible rows. */
public final class PatternContentMenu extends AEBaseMenu {
    private final PatternContentTerminal terminal;
    private final ConfigInventory rules;
    private int revision;

    @GuiSync(0) public int conflicts;
    @GuiSync(1) public int mixedTypes;

    PatternContentMenu(int id, Inventory inventory, PatternContentTerminal terminal) {
        super(CoreAE.PREFERENCES.get(), id, inventory, terminal);
        this.terminal = terminal;
        rules = isServerSide() ? terminal.rules : ConfigInventory.configTypes(terminal.rules.size())
                .changeListener(() -> revision++).build();
        var wrapper = rules.createMenuWrapper();
        for (int i = 0; i < rules.size(); i++) addSlot(new FakeSlot(wrapper, i), SlotSemantics.CONFIG);
        createPlayerInventorySlots(inventory);
    }

    public int revision() { return revision; }
    public AEKey key(int slot) { return rules.getKey(slot); }

    @Override public void broadcastChanges() {
        if (isServerSide()) {
            conflicts = terminal.conflicts;
            mixedTypes = terminal.mixedTypes;
        }
        super.broadcastChanges();
    }

    @Override public boolean stillValid(Player player) {
        return super.stillValid(player) && player == getPlayer()
                && (!(player instanceof ServerPlayer server) || terminal.accessible(server));
    }

    @Override public void setFilter(int slot, ItemStack stack) {
        if (stillValid(getPlayer())) super.setFilter(slot, stack);
    }

    @Override public void doAction(ServerPlayer player, InventoryAction action, int slot, long id) {
        if (stillValid(player)) super.doAction(player, action, slot, id);
    }

    // The generic fallback would silently fill an empty filter on another page.
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
