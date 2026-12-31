// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff686aa021e231d4e7dcb3a5aa85b1e25d5:
// src/main/java/com/gtocore/api/lang/Tx.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Keeps the colours GTOCore's machine tooltips use. GTOCEuM Core's TextStyles draws the animated ones, which
//   GTOCore takes from GTOLib.
package dev.gtoceum.core.api.tooltip;

import com.gregtechceu.gtceu.utils.FormattingUtil;
import java.util.function.UnaryOperator;

import dev.gtoceum.core.api.lang.TextStyles;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Colours and joins tooltip text. */
public final class Tx {
    private Tx() {}

    public static MutableComponent lit(Object value) {
        return Component.literal(value instanceof Number ? FormattingUtil.formatNumbers(value) : String.valueOf(value));
    }

    public static MutableComponent join(Component... parts) {
        MutableComponent result = Component.empty();
        for (Component part : parts) result.append(part);
        return result;
    }

    public static MutableComponent color(Component text, int rgb) {
        return text.copy().withStyle(style -> style.withColor(rgb));
    }

    public static MutableComponent color(Component text, ChatFormatting format) {
        return text.copy().withStyle(format);
    }

    public static MutableComponent white(Component text) {
        return color(text, ChatFormatting.WHITE);
    }

    public static MutableComponent gold(Component text) {
        return color(text, ChatFormatting.GOLD);
    }

    public static MutableComponent red(Component text) {
        return color(text, ChatFormatting.RED);
    }

    public static MutableComponent yellow(Component text) {
        return color(text, ChatFormatting.YELLOW);
    }

    public static MutableComponent green(Component text) {
        return color(text, ChatFormatting.GREEN);
    }

    public static MutableComponent aqua(Component text) {
        return color(text, ChatFormatting.AQUA);
    }

    public static MutableComponent lightPurple(Component text) {
        return color(text, ChatFormatting.LIGHT_PURPLE);
    }

    public static MutableComponent blue(Component text) {
        return color(text, ChatFormatting.BLUE);
    }

    public static MutableComponent orange(Component text) {
        return color(text, 0xFFA500);
    }

    public static MutableComponent gray(Component text) {
        return color(text, ChatFormatting.GRAY);
    }

    public static MutableComponent obfuscated(Component text) {
        return color(text, ChatFormatting.OBFUSCATED);
    }

    private static MutableComponent live(Component text, UnaryOperator<Component> style) {
        return Tips.dynamic(() -> style.apply(text));
    }

    public static MutableComponent rainbow(Component text) {
        return live(text, TextStyles::fullColor);
    }

    public static MutableComponent rainbowFast(Component text) {
        return rainbow(text);
    }

    public static MutableComponent rainbowSlow(Component text) {
        return rainbow(text);
    }

    public static MutableComponent rainbowGradient(Component text) {
        return rainbow(text);
    }

    public static MutableComponent scrollFullColor(Component text) {
        return rainbow(text);
    }

    public static MutableComponent scrollSuprachronal(Component text) {
        return live(text, TextStyles::whiteBlue);
    }

    public static MutableComponent scrollBioware(Component text) {
        return live(text, TextStyles::darkGreen);
    }

    public static MutableComponent scrollOptical(Component text) {
        return live(text, TextStyles::golden);
    }

    public static MutableComponent scrollExotic(Component text) {
        return live(text, TextStyles::purplishRed);
    }

    public static MutableComponent scrollCosmic(Component text) {
        return live(text, TextStyles::darkPurplishRed);
    }
}
