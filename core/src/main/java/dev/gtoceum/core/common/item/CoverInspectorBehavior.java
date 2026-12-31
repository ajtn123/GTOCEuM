// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/item/CoverInspectorBehavior.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Inspect all six faces of machines and pipes. Include live heat interface temperatures.
package dev.gtoceum.core.common.item;

import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.capability.ICoverable;
import com.gregtechceu.gtceu.api.item.component.IInteractionItem;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.common.cover.HeatInterfaceCover;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

import java.util.ArrayList;
import java.util.List;

public final class CoverInspectorBehavior implements IInteractionItem {
    public static List<Component> inspect(ICoverable host) {
        var lines = new ArrayList<Component>();
        for (var face : Direction.values()) {
            var cover = host.getCoverAtSide(face);
            if (cover == null) continue;
            var side = Component.translatable("gtoceum_core.inspector." + face.getSerializedName());
            var name = cover.getPickItem().getHoverName();
            var line = Component.translatable("gtoceum_core.inspector.face", side, name);
            if (cover instanceof HeatInterfaceCover contact) line.append(Component.translatable(
                    "gtceu.universal.padded_parentheses", FormattingUtil.formatNumbers(contact.temperature()) + " K"));
            lines.add(line);
        }
        if (lines.isEmpty()) lines.add(Component.translatable("gtoceum_core.inspector.empty"));
        return lines;
    }

    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        if (!context.isSecondaryUseActive()) return InteractionResult.PASS;
        var host = GTCapabilityHelper.getCoverable(context.getLevel(), context.getClickedPos(), context.getClickedFace());
        if (host == null) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player) inspect(host).forEach(player::sendSystemMessage);
        return InteractionResult.SUCCESS;
    }
}
