// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.tooltip;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;

/**
 * Collects a machine's tooltip lines into sections and lays them out. The lines are brief: stories and details belong in
 * the machine catalog of the quest book.
 */
public final class TipLayout {
    private static final class Group {
        final TipSlot slot;
        final @Nullable Component title;
        final List<Component> lines = new ArrayList<>();

        Group(TipSlot slot, @Nullable Component title) {
            this.slot = slot;
            this.title = title;
        }
    }

    private final List<Group> groups = new ArrayList<>();
    private @Nullable Group open;

    /** Starts a section. The lines that follow go under its title. */
    public void heading(@Nullable Component title) {
        open = new Group(TipSlot.FEATURES, title);
        groups.add(open);
    }

    /** Ends the open section, so that the next line starts one that suits its role. */
    public void close() {
        open = null;
    }

    public void line(TipRole role, Component body) {
        Group group = role == TipRole.SUMMARY || open == null ? untitled(role.slot()) : open;
        group.lines.add(role.line(body));
    }

    private Group untitled(TipSlot slot) {
        for (Group group : groups) {
            if (group != open && group.slot == slot && group.title == null) return group;
        }
        Group group = new Group(slot, null);
        groups.add(group);
        return group;
    }

    /** Appends the laid out lines. */
    public void show(List<Component> tooltip) {
        groups.sort(Comparator.comparing(group -> group.slot));
        for (Group group : groups) {
            if (group.lines.isEmpty()) continue;
            if (group.title != null) tooltip.add(TipRole.HEADING.line(group.title));
            tooltip.addAll(group.lines);
        }
    }
}
