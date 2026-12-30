// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import dev.ftb.mods.ftbfiltersystem.api.FTBFilterSystemAPI;
import dev.ftb.mods.ftbfiltersystem.filter.ItemFilter;
import dev.ftb.mods.ftbfiltersystem.filter.ItemTagFilter;
import dev.ftb.mods.ftbfiltersystem.filter.compound.OrFilter;
import dev.ftb.mods.ftbfiltersystem.filter.compound.RootFilter;
import dev.ftb.mods.ftbfiltersystem.registry.item.SmartFilterItem;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.task.ItemTask;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Focused checks for the pinned FTB Smart Filter and FTB Quests item matcher APIs. */
final class SmartFilterCheck {
    private SmartFilterCheck() {}

    static void check(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var api = FTBFilterSystemAPI.api();
        var filter = new ItemStack(api.filterItem());
        var root = new RootFilter();
        var wool = TagKey.create(Registries.ITEM, Identifier.parse("minecraft:wool"));
        var compound = new OrFilter(root, List.of(
                new ItemFilter(root, Items.APPLE), new ItemTagFilter(root, wool)));
        SmartFilterItem.setFilter(filter, compound.asString(registries));
        helper.assertTrue(api.doesFilterMatch(filter, Items.APPLE.getDefaultInstance(), registries),
                "Smart Filter accepts its exact item rule");
        helper.assertTrue(api.doesFilterMatch(filter, Items.WHITE_WOOL.getDefaultInstance(), registries),
                "Smart Filter accepts an item from its tag rule");
        helper.assertTrue(!api.doesFilterMatch(filter, Items.STONE.getDefaultInstance(), registries),
                "Smart Filter rejects items outside the compound");

        var file = ServerQuestFile.getInstance();
        var quest = new Quest(0xF771L, new Chapter(0xF772L, file, file.getDefaultChapterGroup()));
        var itemTask = new ItemTask(0xF773L, quest).setStackAndCount(Items.APPLE.getDefaultInstance(), 1);
        helper.assertTrue(itemTask.test(Items.APPLE.getDefaultInstance())
                        && !itemTask.test(Items.STONE.getDefaultInstance()),
                "FTB Quest ItemTask matches the exact item and rejects a different item");

        var filterTask = new ItemTask(0xF774L, quest).setStackAndCount(filter.copy(), 1);
        helper.assertTrue(filterTask.test(Items.APPLE.getDefaultInstance())
                        && filterTask.test(Items.WHITE_WOOL.getDefaultInstance())
                        && !filterTask.test(Items.STONE.getDefaultInstance()),
                "FTB Quest ItemTask delegates compound and tag matching to the registered Smart Filter adapter");
        if (net.neoforged.fml.ModList.get().isLoaded("ae2")) {
            var tagTask = new ItemTask(0xF775L, quest).setStackAndCount(api.makeTagFilter(wool), 1);
            dev.gtoceum.core.ae.DetectorTest.filters(helper, itemTask, tagTask, filterTask);
        }
    }
}
