// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.game;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A page of text, buttons and tables that the server writes and the client only draws.
 * The server makes the page again for each click, so a client can only press a button that is there and enabled.
 */
public final class Sheet {
    @FunctionalInterface
    public interface Action {
        /** @param times 1, or 10 and 100 while the player holds the modifier keys */
        void run(ServerPlayer player, int times);
    }

    public static final class Cell {
        public static final int NO_CLOCK = -1;
        public final Component label;
        public final List<Component> tips = new ArrayList<>();
        public ItemStack icon = ItemStack.EMPTY;
        public boolean selected;
        public boolean enabled = true;
        public boolean button;
        /** The game time that a running clock counts from, shown after the label. */
        public long clock = NO_CLOCK;
        public int token;
        private @Nullable Action action;

        private Cell(Component label) { this.label = label; }

        public Cell tip(Component... lines) {
            tips.addAll(List.of(lines));
            return this;
        }

        public Cell icon(ItemStack stack) {
            icon = stack;
            token = 31 * token + stack.getItem().hashCode();
            return this;
        }

        public Cell selected(boolean value) {
            selected = value;
            return this;
        }

        public Cell enabled(boolean value) {
            enabled = value;
            return this;
        }

        /** Disabled cells say why when the player points at them. */
        public Cell enabled(boolean value, Component reason) {
            if (!value) tips.add(reason);
            return enabled(value);
        }
    }

    public static final class Section {
        public final Component title;
        public final int columns;
        public final List<Cell> cells = new ArrayList<>();

        private Section(Component title, int columns) {
            this.title = title;
            this.columns = columns;
        }

        public Cell text(Component label) {
            var cell = new Cell(label);
            cells.add(cell);
            return cell;
        }

        public Cell button(Component label, Action action) {
            var cell = text(label);
            cell.button = true;
            cell.action = action;
            cell.token = label.getString().hashCode();
            return cell;
        }

        public Cell button(Component label, Runnable action) {
            return button(label, (player, times) -> action.run());
        }

        public Cell clock(Component label, long since) {
            var cell = text(label);
            cell.clock = since;
            return cell;
        }
    }

    public final List<Section> sections = new ArrayList<>();

    public Section section(Component title, int columns) {
        var section = new Section(title, columns);
        sections.add(section);
        return section;
    }

    public Section section(int columns) { return section(Component.empty(), columns); }

    boolean click(ServerPlayer player, int section, int cell, int token, int times) {
        if (section < 0 || section >= sections.size()) return false;
        var cells = sections.get(section).cells;
        if (cell < 0 || cell >= cells.size()) return false;
        var target = cells.get(cell);
        if (target.action == null || !target.enabled || target.token != token) return false;
        target.action.run(player, times >= 100 ? 100 : times >= 10 ? 10 : 1);
        return true;
    }

    void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(sections.size());
        for (var section : sections) {
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, section.title);
            buf.writeVarInt(section.columns);
            buf.writeVarInt(section.cells.size());
            for (var cell : section.cells) {
                ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, cell.label);
                buf.writeByte((cell.selected ? 1 : 0) | (cell.enabled ? 2 : 0) | (cell.button ? 4 : 0)
                        | (cell.icon.isEmpty() ? 0 : 8) | (cell.tips.isEmpty() ? 0 : 16) | (cell.clock < 0 ? 0 : 32));
                if (cell.button) buf.writeInt(cell.token);
                if (!cell.icon.isEmpty()) ItemStack.STREAM_CODEC.encode(buf, cell.icon);
                if (!cell.tips.isEmpty()) {
                    buf.writeVarInt(cell.tips.size());
                    for (var tip : cell.tips) ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, tip);
                }
                if (cell.clock >= 0) buf.writeVarLong(cell.clock);
            }
        }
    }

    public static Sheet read(RegistryFriendlyByteBuf buf) {
        var sheet = new Sheet();
        for (int sections = buf.readVarInt(); sections > 0; sections--) {
            var section = sheet.section(ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), buf.readVarInt());
            for (int cells = buf.readVarInt(); cells > 0; cells--) {
                var cell = section.text(ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf));
                int flags = buf.readByte();
                cell.selected = (flags & 1) != 0;
                cell.enabled = (flags & 2) != 0;
                cell.button = (flags & 4) != 0;
                if (cell.button) cell.token = buf.readInt();
                if ((flags & 8) != 0) cell.icon = ItemStack.STREAM_CODEC.decode(buf);
                if ((flags & 16) != 0) {
                    for (int tips = buf.readVarInt(); tips > 0; tips--) {
                        cell.tips.add(ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf));
                    }
                }
                if ((flags & 32) != 0) cell.clock = buf.readVarLong();
            }
        }
        return sheet;
    }
}
