// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.tooltip;

import java.util.Optional;
import java.util.function.Supplier;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;

/** Single tooltip lines for the machine builders. */
public final class Tips {
    private Tips() {}

    private static TipSource line(TipRole role, Component body) {
        return layout -> layout.line(role, body);
    }

    public static TipSource heading(Component title) {
        return layout -> layout.heading(TipSlot.FEATURES, title);
    }

    public static TipSource stat(Component body) {
        return line(TipRole.STAT, body);
    }

    public static TipSource stat(StatKind kind, Object value) {
        return line(TipRole.STAT, kind.line(value));
    }

    public static TipSource feature(Component body) {
        return line(TipRole.FEATURE, body);
    }

    public static TipSource requirement(Component body) {
        return line(TipRole.REQUIREMENT, body);
    }

    public static TipSource bonus(Component body) {
        return line(TipRole.BONUS, body);
    }

    public static TipSource warning(Component body) {
        return line(TipRole.WARNING, body);
    }

    public static TipSource supported(Component body) {
        return line(TipRole.SUPPORTED, body);
    }

    public static TipSource formula(Component body) {
        return line(TipRole.FORMULA, body);
    }

    public static TipSource detail(Component body) {
        return line(TipRole.DETAIL, body);
    }

    public static TipSource control(Component body) {
        return line(TipRole.CONTROL, body);
    }

    public static TipSource rightClick(Component body) {
        return line(TipRole.CONTROL_RIGHT, body);
    }

    public static TipSource lore(Component body) {
        return line(TipRole.LORE, body);
    }

    /** Text that is made anew each time it is drawn, for animated colours and names that load late. */
    public static MutableComponent dynamic(Supplier<? extends Component> text) {
        return MutableComponent.create(new Live(text));
    }

    /** Client only, like every tooltip. It has no codec of its own to send it with. */
    private record Live(Supplier<? extends Component> text) implements ComponentContents {
        @Override
        public <T> Optional<T> visit(FormattedText.StyledContentConsumer<T> consumer, Style style) {
            return text.get().visit(consumer, style);
        }

        @Override
        public <T> Optional<T> visit(FormattedText.ContentConsumer<T> consumer) {
            return text.get().visit(consumer);
        }

        @Override
        public MapCodec<? extends ComponentContents> codec() {
            return PlainTextContents.MAP_CODEC;
        }
    }
}
