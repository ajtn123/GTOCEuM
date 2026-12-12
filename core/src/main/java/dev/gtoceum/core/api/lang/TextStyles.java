// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.lang;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Mth;

/**
 * Text colours for GTOCore's tooltips. GTOCore takes them from GTOLib's StringUtils, which is not available; these are
 * close stand-ins. Tooltips are built each frame, so {@link #fullColor} cycles through the hues.
 */
public final class TextStyles {
    private TextStyles() {}

    public static MutableComponent darkGreen(Component text) {
        return text.copy().withStyle(ChatFormatting.DARK_GREEN);
    }

    public static MutableComponent golden(Component text) {
        return text.copy().withStyle(ChatFormatting.GOLD);
    }

    public static MutableComponent purplishRed(Component text) {
        return text.copy().withColor(0xD6336C);
    }

    public static MutableComponent darkPurplishRed(Component text) {
        return text.copy().withColor(0x8E1B4F);
    }

    public static MutableComponent whiteBlue(Component text) {
        return text.copy().withColor(0xA6E3FF);
    }

    public static MutableComponent fullColor(Component text) {
        float hue = (System.currentTimeMillis() % 3600L) / 3600F;
        return text.copy().withStyle(style -> style.withColor(TextColor.fromRgb(Mth.hsvToRgb(hue, 0.7F, 1F))));
    }
}
