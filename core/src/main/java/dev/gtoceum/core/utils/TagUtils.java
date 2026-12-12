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
    private static final Map<String, String> RENAMED = Map.of(
            "cobblestone", "cobblestones",
            "stone", "stones",
            "ores/plutonium", "ores/plutonium_239");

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
