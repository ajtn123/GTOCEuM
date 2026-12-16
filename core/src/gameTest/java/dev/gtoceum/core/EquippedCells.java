// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.integration.modules.curios.CuriosIntegration;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosCapability;

/** Only loaded in pack fixtures. Use the actual slot validators and live equipped stacks. */
public final class EquippedCells {
    private EquippedCells() {}

    static void afterReload(net.minecraft.gametest.framework.GameTestHelper h) {
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "AfterReload"));
        var cell = appeng.core.definitions.AEItems.ISSUE_ITEM_CELL.stack();
        h.assertTrue(equip(player, cell).is(cell.getItem()), "Player slots disappeared after datapack reload");
    }

    public static ItemStack equip(Player player, ItemStack cell) {
        var inventory = player.getCapability(CuriosCapability.INVENTORY);
        if (inventory == null) throw new IllegalStateException("Missing Curios inventory");
        // Fake players never receive Curios' login callback.
        if (inventory.getCurios().isEmpty() && player instanceof net.neoforged.neoforge.common.util.FakePlayer)
            inventory.loadDatapacks();
        for (var entry : inventory.getCurios().entrySet()) {
            var slots = entry.getValue().getStacks();
            for (int i = 0; i < slots.getSlots(); i++) {
                if (!slots.getStackInSlot(i).isEmpty() || !slots.isItemValid(i, cell)) continue;
                if (!slots.insertItem(i, cell, false).isEmpty()) continue;
                var installed = CuriosIntegration.getStack(player, entry.getKey(), i);
                if (!ItemStack.isSameItemSameComponents(installed, cell))
                    throw new IllegalStateException("AE2 could not locate the equipped cell " + entry.getKey());
                return installed;
            }
        }
        throw new IllegalStateException("No matching slot for " + cell + " in " + inventory.getCurios().keySet());
    }
}
