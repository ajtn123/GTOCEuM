// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.tooltip;

import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;

/** What a tooltip line tells the player, which decides its marker and colour. */
public enum TipRole {
    HEADING("", ChatFormatting.GOLD),
    SUMMARY("", ChatFormatting.GRAY),
    PLAIN("", ChatFormatting.GRAY),
    STAT("", ChatFormatting.GRAY),
    FEATURE("• ", ChatFormatting.GRAY),
    DETAIL("• ", ChatFormatting.GRAY),
    FORMULA("= ", ChatFormatting.GRAY),
    REQUIREMENT("! ", ChatFormatting.GOLD),
    ATTENTION("! ", ChatFormatting.YELLOW),
    WARNING("⚠ ", ChatFormatting.RED),
    BONUS("+ ", ChatFormatting.GREEN),
    PENALTY("- ", ChatFormatting.RED),
    SUPPORTED("✔ ", ChatFormatting.GREEN),
    UNSUPPORTED("✘ ", ChatFormatting.RED),
    CONTROL("» ", ChatFormatting.AQUA),
    CONTROL_LEFT("» ", ChatFormatting.AQUA),
    CONTROL_RIGHT("» ", ChatFormatting.AQUA),
    CONTROL_MIDDLE("» ", ChatFormatting.AQUA),
    LORE("", ChatFormatting.DARK_GRAY);

    private final String marker;
    private final ChatFormatting colour;

    TipRole(String marker, ChatFormatting colour) {
        this.marker = marker;
        this.colour = colour;
    }

    /** The section a line of this role goes to when it has no heading. */
    TipSlot slot() {
        return switch (this) {
            case SUMMARY -> TipSlot.SUMMARY;
            case STAT -> TipSlot.STATS;
            case DETAIL -> TipSlot.DETAILS;
            case LORE -> TipSlot.LORE;
            default -> TipSlot.FEATURES;
        };
    }

    MutableComponent line(Component body) {
        boolean whole = this == HEADING || this == LORE || this == WARNING;
        MutableComponent text = Component.empty()
                .withStyle(whole ? colour : ownColours(body) ? ChatFormatting.WHITE : ChatFormatting.GRAY);
        if (this == LORE) text.withStyle(ChatFormatting.ITALIC);
        if (!marker.isEmpty()) text.append(Component.literal(marker).withStyle(colour));
        return text.append(body);
    }

    /** GregTech's texts start with a colour of their own. It ends at each value, which is white in such a line. */
    private static boolean ownColours(Component body) {
        return body.getContents() instanceof TranslatableContents contents &&
                Language.getInstance().getOrDefault(contents.getKey()).startsWith("§");
    }
}
