// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import appeng.client.gui.me.search.ExtraNameSearch;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;

import java.util.Locale;

/** Search the active name and the current secondary translation without retaining stale reload data. */
final class TerminalSearch {
    private static final boolean PINYIN = ModList.get().isLoaded("jecharacters");
    private static final boolean BILINGUAL = ModList.get().isLoaded("bilingualtooltips");

    static void register() {
        if (PINYIN || BILINGUAL) ExtraNameSearch.setMatcher(TerminalSearch::matches);
    }

    static boolean contains(Component name, String term) {
        return plain(name.getString()).toLowerCase(Locale.ROOT).contains(term) || matches(name, term);
    }

    private static boolean matches(Component name, String term) {
        if (PINYIN && phonetic(name.getString(), term)) return true;
        if (BILINGUAL) {
            String translated = SecondaryNames.translate(name);
            return translated != null && (plain(translated).toLowerCase(Locale.ROOT).contains(term)
                    || PINYIN && phonetic(translated, term));
        }
        return false;
    }

    private static boolean phonetic(String name, String term) {
        return me.towdium.jecharacters.utils.Match.contains(plain(name), term);
    }

    /** Names can contain color codes, also inside words. Players type what they see. */
    private static String plain(String name) {
        return ChatFormatting.stripFormatting(name);
    }
}
