// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.noenergy;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A shared, persistent crafting grid. The normal crafting menu retains recipe book and transfer support. */
public final class CraftingStationMachine extends MetaMachine implements MenuProvider {
    @SaveField private List<ItemStack> grid = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
    private StationMenu open;

    public CraftingStationMachine(BlockEntityCreationInfo info) { super(info); }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        if (context.getPlayer() instanceof ServerPlayer player) {
            if (open == null) player.openMenu(this);
            else player.sendOverlayMessage(Component.translatable("gtoceum_core.station.busy"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override public Component getDisplayName() { return Component.translatable(getDefinition().getDescriptionId()); }

    @Override public CraftingMenu createMenu(int id, Inventory inventory, Player player) {
        if (open != null || !Container.stillValidBlockEntity(this, player)) return null;
        open = new StationMenu(id, inventory);
        return open;
    }

    private final class StationMenu extends CraftingMenu {
        StationMenu(int id, Inventory inventory) {
            super(id, inventory, ContainerLevelAccess.create(CraftingStationMachine.this.getLevel(), CraftingStationMachine.this.getBlockPos()));
            // Set the lock only after all nine slots have been restored.
            for (int i = 0; i < 9; i++) craftSlots.setItem(i, grid.get(i).copy());
        }

        @Override public boolean stillValid(Player player) {
            return open == this && !isRemoved() && player.level() == getLevel()
                    && Container.stillValidBlockEntity(CraftingStationMachine.this, player);
        }

        @Override public void slotsChanged(Container container) {
            super.slotsChanged(container);
            if (open == this) snapshot();
        }

        private void snapshot() {
            for (int i = 0; i < 9; i++) grid.set(i, craftSlots.getItem(i).copy());
            setChanged();
        }

        @Override public void removed(Player player) {
            if (open == this) {
                snapshot();
                open = null;
            }
            // The block owns the grid. Vanilla still returns any stack held by the cursor.
            craftSlots.clearContent();
            super.removed(player);
        }
    }

    @Override public void modifyDrops(List<ItemStack> drops) {
        super.modifyDrops(drops);
        if (open != null) open.snapshot();
        open = null;
        for (var stack : grid) if (!stack.isEmpty()) drops.add(stack.copy());
    }
}
