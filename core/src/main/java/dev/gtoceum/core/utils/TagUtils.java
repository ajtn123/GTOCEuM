// SPDX-License-Identifier: MIT
package dev.gtoceum.core.utils;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import java.util.Map;

/**
 * Tag helpers named as GTOLib's, which GTOCore's code calls. GTOLib is not available, so these are written from how
 * GTOCore uses them. Forge's tags are NeoForge's {@code c} tags, under their new names where those changed.
 */
public final class TagUtils {

    /** Tags GTOCore names whose common tag or GregTech Modern 8 material has another name. */
    private static final Map<String, String> RENAMED = Map.ofEntries(
            Map.entry("cobblestone", "cobblestones"),
            Map.entry("stone", "stones"),
            Map.entry("ores/plutonium", "ores/plutonium_239"),
            Map.entry("raw_fishes", "foods/raw_fish"),
            Map.entry("raw_fishes/cod", "foods/raw_cod"),
            Map.entry("cooked_fishes/cod", "foods/cooked_cod"),
            Map.entry("raw_meat", "foods/raw_meat"),
            Map.entry("raw_beef", "foods/raw_beef"),
            Map.entry("raw_chicken", "foods/raw_chicken"),
            Map.entry("raw_mutton", "foods/raw_mutton"),
            Map.entry("cooked_mutton", "foods/cooked_mutton"),
            Map.entry("raw_pork", "foods/raw_pork"),
            Map.entry("vegetables", "foods/vegetable"));

    private TagUtils() {}

    public static TagKey<Item> createItemTag(Identifier id) {
        return TagKey.create(Registries.ITEM, RLUtils.namespaced(id));
    }

    public static TagKey<Item> createCItemTag(String path) {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", RENAMED.getOrDefault(path, path)));
    }

    public static TagKey<Item> createForgeItemTag(String path) {
        return createCItemTag(path);
    }
}
