// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.ftb;

import de.marhali.json5.Json5Object;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.reward.ItemReward;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** The exchange and rewards below exist only in the disposable two-player fixture. */
public final class QuestLogin {
    public static final long TRADE = 0x4800000000000109L;

    private QuestLogin() {}

    public static void trade(ServerPlayer player) {
        var file = ServerQuestFile.getInstance();
        var team = file.getTeamData(player).orElseThrow();
        var gate = file.getQuest(0x4800000000000108L);
        var quest = file.getQuest(TRADE);
        if (!team.isCompleted(gate) || !team.canStartTasks(quest)
                || !(file.getTask(0x480000000000020AL) instanceof QuestTasks.Scheduled timer)
                || timer.canSubmit(team, player))
            throw new AssertionError("Gate or persistent schedule missing after reload");
        var reward = file.getReward(0x4800000000000301L);
        var inv = player.getInventory();
        var payment = Items.PRISMARINE_SHARD;
        var goods = Items.PRISMARINE_CRYSTALS;
        if (team.getClaimType(player.getUUID(), reward) != dev.ftb.mods.ftbquests.quest.reward.RewardClaimType.CANT_CLAIM
                || !inv.add(payment.getDefaultInstance().copyWithCount(4)))
            throw new AssertionError("Unpaid trade can be claimed or inventory is full");
        file.withPlayerContext(player, () -> file.getTask(0x480000000000020BL).submitTask(team, player));
        if (!team.isCompleted(quest) || inv.countItem(payment) != 1)
            throw new AssertionError("The quest did not consume exactly three payment items");
        team.claimReward(player, reward, false, System.currentTimeMillis());
        team.claimReward(player, reward, false, System.currentTimeMillis());
        if (inv.countItem(goods) != 67 || !team.isRewardClaimed(player.getUUID(), reward))
            throw new AssertionError("Gated trade paid the wrong number of items");
        GtoceumCore.LOGGER.info("Scheduled quest, mod, preset and gated turn-in passed for {}", player.getScoreboardName());
    }

    public static void claimWhileDead(ServerPlayer player) {
        var item = Items.HONEYCOMB.getDefaultInstance();
        item.set(DataComponents.CUSTOM_NAME, Component.literal("Respawn reward"));
        var reward = new ItemReward(0x48000000000003F0L, ServerQuestFile.getInstance().getQuest(TRADE), item, 67);
        var json = new Json5Object();
        reward.writeData(json, player.registryAccess());
        json.addProperty("only_one", true);
        reward.readData(json, player.registryAccess());
        if (!reward.tryClaim(player, false) || !PendingRewards.contains(player, item)
                || reward.tryClaim(player, false) || player.getInventory().countItem(Items.HONEYCOMB) != 0)
            throw new AssertionError("Reward delivered before respawn or queued twice");
    }

    public static void checkDelivery(ServerPlayer player) {
        var inv = player.getInventory();
        if (inv.countItem(Items.HONEYCOMB) != 67) throw new AssertionError("Respawn event left reward pending");
        PendingRewards.deliver(player);
        if (inv.countItem(Items.HONEYCOMB) != 67) throw new AssertionError("Missing or duplicated deferred reward");
        for (int slot = 0; slot < inv.getContainerSize(); slot++) {
            var stack = inv.getItem(slot);
            if (stack.is(Items.HONEYCOMB) && (!stack.getHoverName().getString().equals("Respawn reward")
                    || PendingRewards.contains(player, stack))) throw new AssertionError("Stale pending stack or lost components");
        }
        GtoceumCore.LOGGER.info("Deferred FTB item reward delivered exactly once");
    }
}
