// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry;

import java.util.function.Supplier;

import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;
import com.tterrag.registrate.builders.ItemBuilder;
import com.tterrag.registrate.util.entry.ItemEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

import dev.gtoceum.core.api.lang.ItemTooltips;

import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

/**
 * Registers GTOCEuM Core's plain items. These stand in for GTOLib's item registration helpers.
 * <p>
 * Names come from the language files, which {@code scripts/core-port/gen_lang.py} writes. Models and tags are written
 * by {@code scripts/core-port/port_items.py}, because the core does not run Registrate's data generators.
 */
public final class CoreItems {
    private CoreItems() {}

    /** A plain item. */
    public static ItemEntry<Item> item(String id) {
        return builder(id).register();
    }

    /** A plain item with a tooltip line, built each time the tooltip shows. */
    public static ItemEntry<Item> item(String id, Supplier<Component> tooltip) {
        return builder(id).onRegister(item -> ItemTooltips.add(item, tooltip)).register();
    }

    /** A plain item's builder, for items that set properties. */
    public static ItemBuilder<Item, GTRegistrate> builder(String id) {
        return REGISTRATE.item(id, Item::new);
    }
}
