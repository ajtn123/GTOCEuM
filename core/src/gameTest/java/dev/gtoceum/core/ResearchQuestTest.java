// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.mojang.authlib.GameProfile;
import de.marhali.json5.Json5Object;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.reward.ChoiceReward;
import dev.ftb.mods.ftbquests.quest.reward.ItemReward;
import dev.ftb.mods.ftbquests.quest.reward.RewardAutoClaim;
import dev.ftb.mods.ftbquests.quest.task.DimensionTask;
import dev.ftb.mods.ftbquests.quest.task.ItemTask;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import dev.ftb.mods.ftbquests.quest.translation.TranslationKey;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.integration.ftb.ResearchTask;
import io.netty.buffer.Unpooled;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.List;
import java.util.Map;
import java.util.UUID;

final class ResearchQuestTest {
    /** The magic and tech chapters load with their items, prerequisites and texts. */
    private static void chapters(GameTestHelper h, ServerQuestFile file) {
        if (!net.neoforged.fml.ModList.get().isLoaded("masterfulbotany")) return;
        var translations = file.getTranslationManager();
        var technology = file.getChapterGroup(0xA00000L);
        var magic = file.getChapterGroup(0xB00000L);
        for (var group : List.of(technology, magic)) {
            h.assertTrue(!group.isDefaultGroup(), "Named chapter group " + group.getCodeString());
            for (var language : List.of("en_us", "zh_cn")) {
                h.assertTrue(translations.getStringTranslation(group, language, TranslationKey.TITLE).isPresent(),
                        "Group title of " + group.getCodeString() + " in " + language);
            }
        }
        concrete(h, file);
        // Tech I to XV, then Magic I to XV
        int[] sizes = {27, 20, 29, 28, 32, 29, 24, 29, 30, 34, 24, 33, 34, 33, 36,
                26, 27, 28, 24, 31, 31, 29, 37, 24, 34, 30, 32, 27, 27, 25};
        for (int i = 0; i < sizes.length; i++) {
            long id = i < 15 ? 0xA10000L + i * 0x10000L : 0xB10000L + (i - 15) * 0x10000L;
            var chapter = file.getChapter(id);
            h.assertTrue(chapter != null && chapter.getQuests().size() == sizes[i], "Quest chapter " + Long.toHexString(id));
            h.assertTrue(chapter.getGroup() == (i < 15 ? technology : magic), "Chapter group of " + chapter.getCodeString());
            for (var language : List.of("en_us", "zh_cn")) {
                h.assertTrue(translations.getStringTranslation(chapter, language, TranslationKey.TITLE).isPresent(),
                        "Chapter title in " + language);
            }
            for (var quest : chapter.getQuests()) {
                var name = quest.getCodeString();
                for (var language : List.of("en_us", "zh_cn")) {
                    h.assertTrue(translations.getStringListTranslation(quest, language, TranslationKey.QUEST_DESC).isPresent(),
                            "Text of " + name + " in " + language);
                }
                h.assertTrue(!quest.getTasks().isEmpty() && !quest.getRewards().isEmpty(), "Tasks and rewards of " + name);
                for (var task : quest.getTasks()) {
                    if (task instanceof ItemTask item) {
                        h.assertTrue(!item.getItemStack().isEmpty() && !missing(item.getItemStack()), "Item task in " + name);
                        // Without a title players would read "Smart Filter"
                        boolean filter = BuiltInRegistries.ITEM.getKey(item.getItemStack().getItem()).getNamespace().equals("ftbfiltersystem");
                        for (var language : List.of("en_us", "zh_cn")) {
                            h.assertTrue(!filter || translations.getStringTranslation(task, language, TranslationKey.TITLE).isPresent(),
                                    "Title of the filter task " + task.getCodeString() + " in " + language);
                        }
                    } else if (task instanceof DimensionTask) {
                        h.assertTrue(!task.getAltTitle().getString().matches(".*\\w:\\w.*"),
                                "World name of " + task.getCodeString() + ": " + task.getAltTitle().getString());
                    }
                }
                for (var reward : quest.getRewards()) if (reward instanceof ItemReward item) {
                    h.assertTrue(!item.getItem().isEmpty() && !missing(item.getItem()), "Item reward in " + name);
                }
            }
        }
        // The prerequisites of Alfheim ask for the same twelve relics as its gate.
        var alfheim = file.getQuest(0xBC1015L);
        h.assertTrue(alfheim.getTasks().stream().anyMatch(DimensionTask.class::isInstance), "The Alfheim quest visits Alfheim");
        var relics = alfheim.streamDependencies().filter(Quest.class::isInstance).map(Quest.class::cast)
                .flatMap(quest -> quest.getTasks().stream()).filter(ItemTask.class::isInstance)
                .map(task -> BuiltInRegistries.ITEM.getKey(((ItemTask) task).getItemStack().getItem()).toString())
                .collect(java.util.stream.Collectors.toSet());
        h.assertTrue(relics.containsAll(dev.gtoceum.core.integration.magic.AlfheimEntry.RELICS),
                "The quests ask for every relic, not only " + relics);
    }

    private static void concrete(GameTestHelper h, ServerQuestFile file) {
        var table = file.getRewardTable(0xA13F00L);
        h.assertTrue(table != null && table.getWeightedRewards().size() == 16, "Concrete reward table");
        var colors = new java.util.HashSet<Identifier>();
        for (var color : net.minecraft.world.item.DyeColor.values()) {
            colors.add(Identifier.withDefaultNamespace(color.getName() + "_concrete"));
        }
        for (var entry : table.getWeightedRewards()) {
            h.assertTrue(entry.getReward() instanceof ItemReward item && item.getCount() == 9 * 64
                    && colors.remove(BuiltInRegistries.ITEM.getKey(item.getItem().getItem())), "Nine stacks of the chosen color");
        }
        var ids = new java.util.HashSet<String>();
        for (long chapter : List.of(0xA10000L, 0xA20000L)) {
            int count = 0;
            for (var quest : file.getChapter(chapter).getQuests()) {
                for (var reward : quest.getRewards()) {
                    if (!(reward instanceof ChoiceReward choice) || choice.getTable() != table) continue;
                    h.assertTrue(ids.add(choice.getCodeString()) && choice.isTeamReward()
                            && choice.getAutoClaimType() == RewardAutoClaim.DISABLED,
                            "Independent team choice " + choice.getCodeString());
                    count++;
                }
            }
            h.assertTrue(count == 3, "Expected three concrete choices in " + Long.toHexString(chapter));
        }
    }

    private static ItemStack specimen(String name) {
        return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("gregtech_mineralogy", name))
                .getDefaultInstance();
    }

    /** Check FTB's filter parser against live item tags. */
    private static void naturalHistory(GameTestHelper h, ServerQuestFile file) {
        var natural = file.getChapterGroup(0xE00000L);
        var miscellaneous = file.getChapterGroup(0xF00000L);
        var chapter = file.getChapter(0xE10000L);
        h.assertTrue(!natural.isDefaultGroup() && !miscellaneous.isDefaultGroup() && chapter != null &&
                chapter.getGroup() == natural && file.getChapter(0xF10000L).getGroup() == miscellaneous,
                "Natural History and Miscellaneous own the intended chapters");
        var translations = file.getTranslationManager();
        for (var lang : List.of("en_us", "zh_cn")) {
            for (var page : List.of(natural, miscellaneous, chapter))
                h.assertTrue(translations.getStringTranslation(page, lang, TranslationKey.TITLE).isPresent(),
                        "Translated title of " + page.getCodeString() + " in " + lang);
            for (var quest : chapter.getQuests()) {
                h.assertTrue(translations.getStringTranslation(quest, lang, TranslationKey.TITLE).isPresent() &&
                        translations.getStringTranslation(quest, lang, TranslationKey.QUEST_SUBTITLE).isPresent() &&
                        translations.getStringListTranslation(quest, lang, TranslationKey.QUEST_DESC).isPresent(),
                        "Mineralogy entry " + quest.getCodeString() + " in " + lang);
            }
        }
        if (!net.neoforged.fml.ModList.get().isLoaded("gregtech_mineralogy")) return;
        int count = 0;
        int nativeFinds = 0;
        for (var quest : chapter.getQuests()) {
            var task = quest.getTasksAsList().getFirst();
            if (task instanceof ItemTask item) {
                h.assertTrue(!item.getItemStack().isEmpty() && !item.consumesResources() &&
                        !missing(item.getItemStack()),
                        "Non-consuming field task " + quest.getCodeString());
            }
            boolean nativeFind = quest.hasTag("native_find");
            if (!nativeFind && !quest.hasTag("specimen")) continue;
            var prefix = nativeFind ? "native_find_" : "specimen_";
            var name = quest.getTags().stream().filter(t -> t.startsWith(prefix))
                    .findFirst().orElseThrow().substring(prefix.length());
            // Check the displayed sample against the real tag. This includes replacements such as
            // vanilla diamonds, AE2 crystals, the Mercury bucket and the edible Moon Cheese item.
            var data = new Json5Object();
            quest.writeData(data, h.getLevel().registryAccess());
            h.assertTrue(data.get("icon") instanceof Json5Object, "Missing icon for " + name);
            var icon = (Json5Object) data.get("icon");
            var sample = BuiltInRegistries.ITEM.getValue(Identifier.parse(icon.get("id").getAsString())).getDefaultInstance();
            h.assertTrue(!sample.isEmpty() && !missing(sample) && task instanceof ItemTask item && item.test(sample) &&
                    !item.test(Items.STONE.getDefaultInstance()), "Smart Filter for " + name);
            if (name.equals("quartz") || name.equals("nether_quartz")) {
                boolean nether = name.equals("nether_quartz");
                var filter = (ItemTask) task;
                h.assertTrue(filter.test(Items.QUARTZ.getDefaultInstance()) == nether &&
                        filter.test(Items.NETHER_QUARTZ_ORE.getDefaultInstance()) == nether &&
                        filter.test(specimen("raw_quartz")) != nether, "Distinct quartz samples");
            }
            if (name.equals("aquamarine")) {
                var filter = (ItemTask) task;
                h.assertTrue(filter.test(specimen("aquamarine_gem")) &&
                        filter.test(specimen("crushed_aquamarine_ore")) &&
                        !filter.test(specimen("morganite_gem")) && !filter.test(specimen("beryl_dust")),
                        "The variety keeps its identity until the last grind");
            }
            if (name.equals("certus_quartz")) {
                var filter = (ItemTask) task;
                for (var path : List.of("charged_certus_quartz_crystal", "flawless_budding_quartz",
                        "flawed_budding_quartz", "chipped_budding_quartz", "damaged_budding_quartz",
                        "small_quartz_bud", "medium_quartz_bud", "large_quartz_bud", "quartz_cluster")) {
                    var crystal = BuiltInRegistries.ITEM.getOptional(Identifier.parse("ae2:" + path)).orElseThrow();
                    h.assertTrue(filter.test(crystal.getDefaultInstance()), "Certus sample " + path);
                }
                h.assertTrue(!filter.test(Items.QUARTZ.getDefaultInstance()), "Nether Quartz is independent");
            }
            if (nativeFind) nativeFinds++;
            else count++;
        }
        h.assertTrue(count == 407 && nativeFinds == 7, "Catalog specimens and independent native finds");
    }

    /** Each page of the two catalogs asks for an item that exists, or for a family whose first item is its icon. */
    private static void catalogs(GameTestHelper h, ServerQuestFile file) {
        if (!net.neoforged.fml.ModList.get().isLoaded("masterfulbotany")) return;
        var translations = file.getTranslationManager();
        for (long id : List.of(0xF20000L, 0xF30000L)) {
            var chapter = file.getChapter(id);
            h.assertTrue(chapter != null && chapter.getGroup() == file.getChapterGroup(0xF00000L),
                    "Catalog " + Long.toHexString(id));
            for (var quest : chapter.getQuests()) {
                var name = quest.getCodeString();
                for (var language : List.of("en_us", "zh_cn")) {
                    h.assertTrue(translations.getStringListTranslation(quest, language, TranslationKey.QUEST_DESC)
                            .isPresent(), "Text of " + name + " in " + language);
                }
                if (!(quest.getTasksAsList().getFirst() instanceof ItemTask task)) continue; // A heading
                h.assertTrue(!task.getItemStack().isEmpty() && !missing(task.getItemStack()) &&
                        !task.consumesResources(), "Item of the page " + name);
                var data = new Json5Object();
                quest.writeData(data, h.getLevel().registryAccess());
                if (!(data.get("icon") instanceof Json5Object icon)) continue; // Only families have one
                var sample = BuiltInRegistries.ITEM.getValue(Identifier.parse(icon.get("id").getAsString()))
                        .getDefaultInstance();
                h.assertTrue(!missing(sample) && task.test(sample) && !task.test(Items.STONE.getDefaultInstance()),
                        "Smart Filter of the page " + name);
            }
        }
    }

    /** FTB Quests puts its own placeholder where an item does not exist. */
    private static boolean missing(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("ftbquests");
    }

    static void check(GameTestHelper h) {
        var level = h.getLevel();
        var file = ServerQuestFile.getInstance();
        h.assertTrue(file != null, "Quest file not initialized");
        dev.gtoceum.core.integration.ftb.QuestTasksTest.check(h);
        var translations = file.getTranslationManager();
        for (var language : List.of("en_us", "zh_cn")) {
            h.assertTrue(translations.getStringTranslation(file.getChapter(0xF10000L),
                    language, TranslationKey.TITLE).isPresent(), "Chapter title in " + language);
            for (int i = 1; i <= 7; i++) {
                var milestone = file.getQuest(0xF11000L + i);
                h.assertTrue(milestone.getRewards().isEmpty() && translations.getStringListTranslation(
                        milestone, language, TranslationKey.QUEST_DESC).isPresent(), "Quest link " + i + " in " + language);
            }
        }
        Map.of(1, "workbench", 2, "leather", 3, "bronze", 4, "steam", 5, "multiblock", 7, "motor").forEach((i, milestone) -> {
            var link = file.getTask(0xF12000L + i);
            h.assertTrue(link instanceof dev.ftb.mods.ftbquests.quest.task.AdvancementTask, "Advancement link " + i);
            var spec = new Json5Object();
            link.writeData(spec, level.registryAccess());
            h.assertTrue(("gtoceum_core:issue/" + milestone).equals(spec.get("advancement").getAsString()),
                    "Wrong reward link " + milestone);
        });
        h.assertTrue(file.getTask(0xF12006L) instanceof ResearchTask, "Research link");
        chapters(h, file);
        naturalHistory(h, file);
        catalogs(h, file);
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
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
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
