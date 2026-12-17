// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/integration/jade/provider/AEItemAmountProvider.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Resolve the carried terminal on the server for each request and read only the cached count of the targeted key.
package dev.gtoceum.core.integration.jade;

import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import appeng.integration.modules.curios.CuriosIntegration;
import appeng.items.tools.powered.WirelessTerminalItem;
import com.gregtechceu.gtceu.api.multiblock.util.AutobuildHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Share the construction terminal's power, range and access rules. Never retain a grid across requests. */
public final class WirelessStock {
    private WirelessStock() {}

    private static boolean charged(Player player, ItemStack stack) {
        return stack.getItem() instanceof WirelessTerminalItem terminal && terminal.hasPower(player, 1, stack);
    }

    static boolean carrying(Player player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++)
            if (charged(player, inventory.getItem(i))) return true;
        var found = new boolean[1];
        CuriosIntegration.forEachStack(player, (type, slot, stack) -> found[0] |= charged(player, stack));
        return found[0];
    }

    /** A negative result means no authorized connection. Zero means connected with none in stock. */
    public static long count(ServerPlayer player, AEKey key) {
        if (key == null || !player.isAlive()) return -1;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            var stack = inventory.getItem(i);
            if (!charged(player, stack)) continue;
            var grid = AutobuildHelper.AEWrapper.getLinkedGrid(stack, player);
            if (grid != null) return grid.getStorageService().getCachedInventory().get(key);
        }
        var link = new IGrid[1];
        CuriosIntegration.forEachStack(player, (type, slot, stack) -> {
            if (link[0] == null && charged(player, stack)) link[0] = AutobuildHelper.AEWrapper.getLinkedGrid(stack, player);
        });
        return link[0] == null ? -1 : link[0].getStorageService().getCachedInventory().get(key);
    }
}
