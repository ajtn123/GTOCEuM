// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.lang.ItemTooltips;
import dev.gtoceum.core.api.research.DataCrystal;
import dev.gtoceum.core.api.research.ResearchTag;

@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class CoreClientEvents {
    private static final String ITEM_PREFIX = "item." + GtoceumCore.ID + ".";
    private static final String BLOCK_PREFIX = "block." + GtoceumCore.ID + ".";

    private CoreClientEvents() {}

    /**
     * Adds an item's summary line (its {@code <description id>.tooltip} text, as GTOCore does) and the lines in
     * {@link ItemTooltips}.
     */
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        var tooltip = event.getToolTip();
        String key = stack.getItem().getDescriptionId();
        if (key.startsWith(ITEM_PREFIX) || key.startsWith(BLOCK_PREFIX)) {
            long capacity = DataCrystal.capacity(stack);
            if (capacity > 0) {
                var data = DataCrystal.read(stack);
                var points = data != null && data.fits(stack) ? data.points() : null;
                tooltip.add(Component.translatable("gtoceum_core.research.capacity",
                        points == null ? 0 : points.bytes(), capacity).withStyle(ChatFormatting.AQUA));
                if (points != null) {
                    for (var tag : ResearchTag.values()) {
                        if (points.get(tag) > 0) tooltip.add(Component.translatable(
                                "gtoceum_core.research.tag." + tag.getSerializedName()).append(" " + points.get(tag)));
                    }
                }
            }
            String summary = key + ".tooltip";
            if (I18n.exists(summary)) {
                tooltip.add(Math.min(1, tooltip.size()), Component.translatable(summary).withStyle(ChatFormatting.GRAY));
            }
        }
        for (var line : ItemTooltips.get(stack.getItem())) {
            tooltip.add(line.get());
        }
    }
}
