// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.ftb;

import com.mojang.authlib.GameProfile;
import de.marhali.json5.Json5Object;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.AbstractBooleanTask;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.UUID;

public final class QuestTasksTest {
    private QuestTasksTest() {}

    public static void check(GameTestHelper helper) {
        helper.assertTrue(!QuestTasks.ready(59, 0, 60, false) && QuestTasks.ready(60, 0, 60, false),
                "Relative timer boundary");
        helper.assertTrue(QuestTasks.ready(60, 1, 60, true) && !QuestTasks.ready(119, 60, 60, true)
                && QuestTasks.ready(120, 60, 60, true), "Fixed timer boundary");
        helper.assertTrue(!QuestTasks.ready(10, 20, 60, false) && !QuestTasks.ready(100, 0, 0, false)
                && !QuestTasks.ready(100, 0, -1, true), "Clock rollback and invalid intervals");

        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Timekeeper"));
        var file = ServerQuestFile.getInstance();
        var quest = new Quest(1102, new Chapter(1101, file, file.getDefaultChapterGroup()));
        var team = new TeamData(UUID.randomUUID(), true);
        var other = new TeamData(UUID.randomUUID(), true);
        var timer = new QuestTasks.Scheduled(1103, quest);
        var mod = new QuestTasks.ModLoaded(1104, quest);
        var difficulty = new QuestTasks.Difficulty(1105, quest);
        helper.assertTrue(TaskType.getOrThrow("gtoceum_core:scheduled") == timer.getType()
                && TaskType.getOrThrow("gtoceum_core:mod") == mod.getType()
                && TaskType.getOrThrow("gtoceum_core:difficulty") == difficulty.getType(), "Quest type registration");
        var config = new Json5Object();
        config.addProperty("mod_id", "gtceu");
        config.addProperty("preset", "normal");
        config.addProperty("interval_seconds", 60L);
        config.addProperty("in_game_time", true);
        var synced = new QuestTasks.Scheduled(1113, quest);
        roundTrip(helper, timer, config, synced);
        mod.readData(config, level.registryAccess());
        difficulty.readData(config, level.registryAccess());
        helper.assertTrue(synced.canSubmit(team, player) && mod.canSubmit(team, player)
                && difficulty.canSubmit(team, player), "New quest availability");
        QuestTaskTimes.get(level).complete(team.getTeamId(), quest.id, level.getGameTime() / 20L, 0);
        helper.assertTrue(!synced.canSubmit(team, player) && synced.canSubmit(other, player), "Per-team cooldown");
        config.addProperty("mod_id", "not_in_this_pack");
        config.addProperty("preset", "expert");
        var missing = new QuestTasks.ModLoaded(1114, quest);
        var locked = new QuestTasks.Difficulty(1115, quest);
        roundTrip(helper, mod, config, missing);
        roundTrip(helper, difficulty, config, locked);
        helper.assertTrue(!missing.canSubmit(team, player) && !locked.canSubmit(team, player), "Inactive quest conditions");
    }

    private static void roundTrip(GameTestHelper helper, AbstractBooleanTask source,
                                  Json5Object config, AbstractBooleanTask result) {
        var registries = helper.getLevel().registryAccess();
        source.readData(config, registries);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
        try {
            source.writeNetData(buffer);
            result.readNetData(buffer);
            helper.assertTrue(!buffer.isReadable(), "Task left unread sync data");
        } finally {
            buffer.release();
        }
    }
}
