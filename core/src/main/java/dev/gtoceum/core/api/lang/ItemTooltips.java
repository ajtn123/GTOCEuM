// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.lang;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

/** Extra tooltip lines for GTOCEuM Core's items. The client adds them in {@code CoreClientEvents}. */
public final class ItemTooltips {
    private static final Map<Item, List<Supplier<Component>>> LINES = new IdentityHashMap<>();

    private ItemTooltips() {}

    public static void add(Item item, Supplier<Component> line) {
        LINES.computeIfAbsent(item, i -> new ArrayList<>()).add(line);
    }

    public static List<Supplier<Component>> get(Item item) {
        return LINES.getOrDefault(item, List.of());
    }
}
