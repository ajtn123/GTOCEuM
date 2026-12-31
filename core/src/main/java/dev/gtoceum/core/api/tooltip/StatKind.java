// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.tooltip;

import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** A named number or value of a machine, shown as "name: value". */
public enum StatKind {
    PARALLEL(ChatFormatting.LIGHT_PURPLE),
    PATTERN_SLOTS(ChatFormatting.GOLD),
    RECIPE_TYPE(ChatFormatting.YELLOW),
    ENERGY_CAPACITY(ChatFormatting.RED),
    VOLTAGE(ChatFormatting.GREEN),
    TIME_MULTIPLIER(ChatFormatting.AQUA),
    MULTIPLIER(ChatFormatting.AQUA),
    MAIN_FUNCTION(ChatFormatting.YELLOW),
    CAPACITY(ChatFormatting.GOLD);

    private final ChatFormatting colour;

    StatKind(ChatFormatting colour) {
        this.colour = colour;
    }

    public MutableComponent line(Object value) {
        Component shown = switch (value) {
            case Component text -> text;
            case Number number when this == ENERGY_CAPACITY -> ElectricText.energy(number.longValue());
            case Number number -> Component.literal(number(number.longValue()));
            default -> Component.literal(String.valueOf(value));
        };
        String name = name().toLowerCase(java.util.Locale.ROOT);
        return Component.translatable("gtoceum_core.tip.stat." + name,
                Component.empty().withStyle(ChatFormatting.WHITE).append(shown)).withStyle(colour);
    }

    public static String number(long value) {
        return FormattingUtil.formatNumbers(value);
    }
}
