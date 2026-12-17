// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.ftb;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.UUID;

/** Verify both kinds of quest state in the dedicated-server restart and scheduled restore. */
public final class QuestPersistence {
    private static final UUID ID = UUID.fromString("795c752e-8e96-4156-9eb7-72ab7a01c1ad");

    public static void verify(ServerLevel level, boolean restart) {
        var player = FakePlayerFactory.get(level, new GameProfile(ID, "OfflineCollector"));
        var receipt = Items.PAPER.getDefaultInstance().copyWithCount(47);
        receipt.set(DataComponents.CUSTOM_NAME, Component.literal("Offline delivery"));
        var clocks = QuestTaskTimes.get(level);
        if (!restart) {
            clocks.complete(ID, 1205, 12345, 67890);
            player.setHealth(0);
            PendingRewards.receiver(player, stack -> { throw new AssertionError("Dead delivery"); }).accept(receipt);
            return;
        }
        if (!new QuestTaskTimes.Stamp(12345, 67890).equals(clocks.get(ID, 1205))
                || !PendingRewards.contains(player, receipt)) throw new AssertionError("Lost quest clock or item");
        PendingRewards.deliver(player);
        PendingRewards.deliver(player);
        if (PendingRewards.contains(player, receipt) || player.getInventory().countItem(Items.PAPER) != 47)
            throw new AssertionError("Offline reward was lost or delivered twice");
    }
}
