// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 89da3af6:
// src/main/java/com/gtocore/data/recipe/classified/FlotatingBeneficiation.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Keep the two additional treatments in Core. Chemistry supplies the prepared feed, cost and froth grade.
package dev.gtoceum.core.common.recipe;

import cc.aoii.chemistry.reaction.FlotationFeed;
import cc.aoii.chemistry.reaction.ReactionCatalog;

public final class FlotationReagents {
    private FlotationReagents() {}

    public static void register(ReactionCatalog.Builder catalog, FlotationFeed feed) {
        var glycol = FlotationFeed.GLYCOL.amount(feed.turpentine() * 3 / 5);
        var solution = FlotationFeed.COLLECTOR.amount(feed.xanthate().amount() * 1000 / 32);
        feed.recover(catalog, "_with_ppg", feed.xanthate(), glycol, 1000);
        feed.recover(catalog, "_with_dithiophosphinate", solution, glycol, 1750);
    }
}
