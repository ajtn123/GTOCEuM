// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6.
// Source: src/main/java/com/gtocore/common/data/GTOItems.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: The game coins, with our own models.
package dev.gtoceum.core.common.data;

import com.gregtechceu.gtceu.utils.FormattingUtil;
import com.tterrag.registrate.util.entry.ItemEntry;
import dev.gtoceum.core.api.registry.CoreItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

/** The items that the arcade machines and the Trading Station use. */
public final class ArcadeItems {
    private ArcadeItems() {}

    private static final String[] COIN_IDS = {"1", "10", "100", "1k", "10k", "100k", "1m", "10m"};

    /** Worth 1, 10, 100 and so on. */
    public static final ItemEntry<Item>[] GAME_COINS = coins();

    @SuppressWarnings("unchecked")
    private static ItemEntry<Item>[] coins() {
        var coins = new ItemEntry[COIN_IDS.length];
        long value = 1;
        for (int i = 0; i < coins.length; i++, value *= 10) {
            long worth = value;
            coins[i] = CoreItems.item("game_coins_" + COIN_IDS[i], () -> Component.translatable(
                    "gtoceum_core.game.coin_value", FormattingUtil.formatNumbers(worth)));
        }
        return coins;
    }

    public static void init() {}
}
