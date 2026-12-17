// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.jetbrains.annotations.Nullable;
import pageqwq.bilingualtooltips.BilingualTooltips;
import pageqwq.bilingualtooltips.BilingualTooltipsConfig;
import pageqwq.bilingualtooltips.ShouldShowPolicy;
import pageqwq.bilingualtooltips.TranslationHolder;
import pageqwq.bilingualtooltips.TranslationTable;

import java.util.List;

/** Expand nested GT material names against the current Bilingual Tooltips table, preserving the primary language. */
public final class SecondaryNames {
    private SecondaryNames() {}

    public static @Nullable String translate(Component name) {
        var table = TranslationHolder.get();
        if (table.isEmpty()) return null;
        var result = new StringBuilder();
        return append(name, table, result) ? result.toString() : null;
    }

    private static boolean append(Component node, TranslationTable table, StringBuilder out) {
        boolean found = false;
        if (node.getContents() instanceof TranslatableContents text) {
            String pattern = table.get(text.getKey());
            if (pattern == null) {
                String fallback = text.getFallback();
                pattern = Language.getInstance().getOrDefault(text.getKey(), fallback == null ? text.getKey() : fallback);
            } else found = true;
            var args = text.getArgs().clone();
            for (int i = 0; i < args.length; i++) {
                if (args[i] instanceof Component part) {
                    var nested = new StringBuilder();
                    found |= append(part, table, nested);
                    args[i] = nested.toString();
                }
            }
            // Let Minecraft handle numbered substitutions, percent escapes and malformed resource-pack strings.
            out.append(args.length == 0 ? pattern :
                    Component.translatableWithFallback("gtoceum_core.secondary_format", pattern, args).getString());
        } else out.append(node.plainCopy().getString());
        for (var sibling : node.getSiblings()) found |= append(sibling, table, out);
        return found;
    }

    public static @Nullable Component line(Component name) {
        var config = BilingualTooltips.config();
        if (!ShouldShowPolicy.shouldShow(config, Minecraft.getInstance().hasShiftDown())) return null;
        String other = translate(name);
        if (other == null || other.isBlank() || config.onlyWhenDifferent && other.equals(name.getString())) return null;
        return Component.literal(other).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
    }

    public static boolean atEnd() {
        return BilingualTooltips.config().position == BilingualTooltipsConfig.Position.END;
    }

    static void add(List<Component> lines, Component name, @Nullable String existingKey) {
        if (lines.isEmpty()) return;
        var translated = line(name);
        if (translated == null) return;
        String raw = existingKey == null ? null : TranslationHolder.get().get(existingKey);
        for (int i = 1; i < lines.size(); i++) {
            var old = lines.get(i);
            if (old.getString().equals(translated.getString())) return;
            if (raw != null && old.getStyle().isItalic() && old.getString().equals(raw)) {
                lines.set(i, translated);
                return;
            }
        }
        lines.add(atEnd() ? lines.size() : 1, translated);
    }
}
