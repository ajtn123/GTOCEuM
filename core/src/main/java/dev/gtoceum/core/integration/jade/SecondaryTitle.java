// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.jade;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.client.SecondaryNames;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.JadeIds;
import snownee.jade.api.ui.TextElement;

/** Translate only a visible title. Preserve renamed and hidden objects, including server-side disguises. */
public final class SecondaryTitle {
    private static final Identifier ID = GtoceumCore.id("jade_secondary_title");

    private SecondaryTitle() {}

    static void register(snownee.jade.api.IWailaClientRegistration registration) {
        registration.addTooltipCollectedCallback((box, accessor) -> append(box.getTooltip(), accessor));
    }

    public static void append(ITooltip tooltip, Accessor<?> accessor) {
        if (!tooltip.get(ID).isEmpty()) return;
        for (var element : tooltip.get(JadeIds.CORE_OBJECT_NAME)) {
            if (!(element instanceof TextElement text)) continue;
            var name = text.getNarration();
            if (name == null) continue;
            var line = SecondaryNames.line(name);
            // Jade flattens styled titles to literal spans when removing the primary name's colors.
            if (line == null && accessor != null && !accessor.isServersideContent()) {
                var visible = ChatFormatting.stripFormatting(text.getString());
                if (accessor instanceof BlockAccessor block) line = matching(visible, block.getBlock().getName());
                if (accessor instanceof EntityAccessor entity) line = matching(visible, entity.getEntity().getName());
                if (line == null) {
                    var stack = accessor.getPickedResult();
                    if (!stack.isEmpty()) line = matching(visible, stack.getHoverName());
                }
            }
            if (line != null) tooltip.add(SecondaryNames.atEnd() ? tooltip.size() : 1, line, ID);
            return;
        }
    }

    static Component matching(String visible, Component candidate) {
        if (!visible.equals(ChatFormatting.stripFormatting(candidate.getString()))) return null;
        return SecondaryNames.line(candidate);
    }
}
