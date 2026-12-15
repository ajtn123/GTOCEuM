// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/data/GTORarities.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core.
// - The rarities are NeoForge enum extensions (META-INF/enumextensions.json) in place of Rarity.create.
package dev.gtoceum.core.common.data;

import java.util.function.UnaryOperator;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.Rarity;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;

public final class GTORarities {
    public static final Rarity LEGEND = Proxies.LEGEND.getValue();
    public static final Rarity COSMIC = Proxies.COSMIC.getValue();

    private GTORarities() {}

    /**
     * The enum extension parameters. They live apart from the values above because Rarity reads them while it is
     * initialized, before the values exist.
     */
    public static final class Proxies {
        public static final EnumProxy<Rarity> LEGEND = new EnumProxy<>(Rarity.class, -1, "gtoceum_core:legend",
                (UnaryOperator<Style>) style -> style.withColor(ChatFormatting.GOLD));
        public static final EnumProxy<Rarity> COSMIC = new EnumProxy<>(Rarity.class, -1, "gtoceum_core:cosmic",
                (UnaryOperator<Style>) style -> style.withColor(ChatFormatting.RED));

        private Proxies() {}
    }
}
