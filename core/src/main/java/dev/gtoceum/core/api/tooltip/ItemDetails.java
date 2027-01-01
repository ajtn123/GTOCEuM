// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.tooltip;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.tooltip.TooltipLocation;
import net.neoforged.neoforge.event.RegisterTooltipAppendersEvent;

import java.util.function.Consumer;

/** Item-specific lines before data component tooltips, on either logical side. */
public interface ItemDetails {
    void appendDetails(ItemStack stack, Consumer<Component> lines);

    static void register(RegisterTooltipAppendersEvent event) {
        event.registerAppender(TooltipLocation.POST_CUSTOM, (stack, context, display, player, flags, lines) -> {
            if (stack.getItem() instanceof ItemDetails item) item.appendDetails(stack, lines);
        });
    }
}
