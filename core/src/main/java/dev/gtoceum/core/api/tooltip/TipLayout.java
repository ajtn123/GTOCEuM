// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.tooltip;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;

/**
 * Collects a machine's tooltip lines into sections and lays them out. Without Shift the tooltip stays short: details
 * are hidden, and so are flavour texts and the last sections when there is more than {@link #SHORT} lines to show.
 */
public final class TipLayout {
    /** Lines shown without Shift. */
    public static final int SHORT = 16;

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
    public void heading(TipSlot slot, @Nullable Component title) {
        open = new Group(slot, title);
        groups.add(open);
    }

    /** Ends the open section, so that the next line starts one that suits its role. */
    public void close() {
        open = null;
    }

    public void line(TipRole role, Component body) {
        Group group = open;
        if (role == TipRole.SUMMARY || role == TipRole.LORE || group == null) group = untitled(role.slot());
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
    public void show(List<Component> tooltip, boolean all) {
        List<Component> shown = new ArrayList<>();
        List<Component> lore = new ArrayList<>();
        boolean hidden = false;
        groups.sort(Comparator.comparing(group -> group.slot));
        for (Group group : groups) {
            if (group.lines.isEmpty()) continue;
            if (group.slot == TipSlot.DETAILS && !all) {
                hidden = true;
                continue;
            }
            List<Component> target = group.slot == TipSlot.LORE ? lore : shown;
            if (group.title != null) target.add(TipRole.HEADING.line(group.title));
            target.addAll(group.lines);
        }
        if (all || shown.size() + lore.size() <= SHORT) {
            shown.addAll(lore);
        } else {
            hidden = true;
            if (shown.isEmpty()) shown.addAll(lore);
            if (shown.size() > SHORT) shown = shown.subList(0, SHORT);
        }
        tooltip.addAll(shown);
        if (hidden) {
            tooltip.add(Component.translatable("gtceu.tooltip.hold_shift").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
