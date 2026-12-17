// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.mojang.authlib.GameProfile;
import de.marhali.json5.Json5Object;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import dev.ftb.mods.ftbquests.quest.translation.TranslationKey;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.integration.ftb.ResearchTask;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.List;
import java.util.UUID;

final class ResearchQuestTest {
    static void check(GameTestHelper h) {
        var level = h.getLevel();
        var file = ServerQuestFile.getInstance();
        h.assertTrue(file != null, "Quest file not initialized");
        dev.gtoceum.core.integration.ftb.QuestTasksTest.check(h);
        var translations = file.getTranslationManager();
        for (var language : List.of("en_us", "zh_cn")) {
            h.assertTrue(translations.getStringTranslation(file.getChapter(0x4700000000000001L),
                    language, TranslationKey.TITLE).isPresent(), "Chapter title in " + language);
            for (int i = 1; i <= 6; i++) {
                var milestone = file.getQuest(0x4700000000000100L + i);
                h.assertTrue(milestone.getRewards().isEmpty() && translations.getStringListTranslation(
                        milestone, language, TranslationKey.QUEST_DESC).isPresent(), "Quest link " + i + " in " + language);
            }
        }
        for (int i = 1; i <= 5; i++) {
            var link = file.getTask(0x4700000000000200L + i);
            h.assertTrue(link instanceof dev.ftb.mods.ftbquests.quest.task.AdvancementTask, "Advancement link " + i);
            var spec = new Json5Object();
            link.writeData(spec, level.registryAccess());
            var milestone = List.of("workbench", "leather", "bronze", "steam", "multiblock").get(i - 1);
            h.assertTrue(("gtoceum_core:issue/" + milestone).equals(spec.get("advancement").getAsString()),
                    "Wrong reward link " + milestone);
        }
        h.assertTrue(file.getTask(0x4700000000000206L) instanceof ResearchTask, "Research link");
        var chapter = new Chapter(101, file, file.getDefaultChapterGroup());
        var quest = new Quest(102, chapter);
        var task = new ResearchTask(103, quest);
        h.assertTrue(TaskType.getOrThrow("gtoceum_core:research") == task.getType(), "Register research task");
        var team = new TeamData(UUID.randomUUID(), false);
        var other = new TeamData(UUID.randomUUID(), false);
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "QuestTester"));
        var json = new Json5Object();
        var registries = level.registryAccess();
        task.writeData(json, registries);
        var copy = new ResearchTask(104, quest);
        copy.readData(json, registries);
        h.assertTrue(!copy.canSubmit(team, player), "Locked research must not complete a quest");
        var key = ResearchNode.require("data_base").discoveryKey();
        TeamResearch.get(level).recordScan(team.getTeamId(), key, key);
        h.assertTrue(copy.canSubmit(team, player) && !copy.canSubmit(other, player), "Team research isolation");
        json.addProperty("node", "invalid_test_node");
        copy.readData(json, registries);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            copy.writeNetData(buffer);
            task.readNetData(buffer);
            h.assertTrue(!task.canSubmit(team, player) && task.getAltTitle().getString().contains("invalid_test_node"),
                    "Unknown research must stay locked across sync");
        } finally {
            buffer.release();
        }
    }
}
