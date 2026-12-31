// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff686aa021e231d4e7dcb3a5aa85b1e25d5:
// src/main/java/com/gtocore/api/lang/GTOTips.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Keeps the methods GTOCore's tooltips call and writes to GTOCEuM Core's TipLayout. Texts are translation keys
//   that the converter wrote, not Chinese and English strings.
package dev.gtoceum.core.api.tooltip;

import com.gregtechceu.gtceu.utils.FormattingUtil;

import java.util.Arrays;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Writes the lines of a {@link TipSpec}. */
public final class GTOTips {
    private final TipLayout layout;

    GTOTips(TipLayout layout) {
        this.layout = layout;
    }

    public static TipSpec of(Consumer<GTOTips> body) {
        return new TipSpec(body);
    }

    /** A text that several tooltips share. Numbers in it are written as 1,024. */
    public static MutableComponent global(String key, Object... args) {
        return Component.translatable(key, Arrays.stream(args)
                .map(arg -> arg instanceof Number ? FormattingUtil.formatNumbers(arg) : arg).toArray());
    }

    public MutableComponent tr(String key, Object... args) {
        return global(key, args);
    }

    public GTOTips heading(Component title) {
        return heading(TipSlot.FEATURES, title);
    }

    public GTOTips heading(TipSlot slot, Component title) {
        layout.heading(slot, title);
        return this;
    }

    public GTOTips group() {
        layout.heading(TipSlot.FEATURES, null);
        return this;
    }

    public GTOTips stats() {
        layout.heading(TipSlot.STATS, null);
        return this;
    }

    public GTOTips details(Component title) {
        layout.heading(TipSlot.DETAILS, title);
        return this;
    }

    /** The layout never sorts the lines of a section. */
    public GTOTips keepOrder() {
        return this;
    }

    public GTOTips line(TipRole role, Component body) {
        layout.line(role, body);
        return this;
    }

    public GTOTips dynamic(TipRole role, Supplier<Component> body) {
        return line(role, body.get());
    }

    public GTOTips feature(Component body) {
        return line(TipRole.FEATURE, body);
    }

    public GTOTips requirement(Component body) {
        return line(TipRole.REQUIREMENT, body);
    }

    public GTOTips attention(Component body) {
        return line(TipRole.ATTENTION, body);
    }

    public GTOTips bonus(Component body) {
        return line(TipRole.BONUS, body);
    }

    public GTOTips penalty(Component body) {
        return line(TipRole.PENALTY, body);
    }

    public GTOTips warning(Component body) {
        return line(TipRole.WARNING, body);
    }

    public GTOTips supported(Component body) {
        return line(TipRole.SUPPORTED, body);
    }

    public GTOTips unsupported(Component body) {
        return line(TipRole.UNSUPPORTED, body);
    }

    public GTOTips detail(Component body) {
        return line(TipRole.DETAIL, body);
    }

    public GTOTips formula(Component body) {
        return line(TipRole.FORMULA, body);
    }

    public GTOTips control(Component body) {
        return line(TipRole.CONTROL, body);
    }

    public GTOTips leftClick(Component body) {
        return line(TipRole.CONTROL_LEFT, body);
    }

    public GTOTips rightClick(Component body) {
        return line(TipRole.CONTROL_RIGHT, body);
    }

    public GTOTips middleClick(Component body) {
        return line(TipRole.CONTROL_MIDDLE, body);
    }

    public GTOTips plain(Component body) {
        return line(TipRole.PLAIN, body);
    }

    public GTOTips statText(Component body) {
        return line(TipRole.STAT, body);
    }

    public GTOTips stat(StatKind kind, Object value) {
        return line(TipRole.STAT, kind.line(value));
    }

    public GTOTips lore(Component body) {
        return line(TipRole.LORE, body);
    }

    public GTOTips include(TipSource other) {
        other.addTo(layout);
        return this;
    }
}
