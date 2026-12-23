// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.tooltip;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Everything a machine definition adds to its tooltip, drawn after the lines GregTech keeps in the definition. */
public final class MachineTips implements BiConsumer<ItemStack, List<Component>> {
    private final List<TipSource> tips = new ArrayList<>();
    private final List<BiConsumer<ItemStack, List<Component>>> builders = new ArrayList<>();

    public void add(TipSource... sources) {
        tips.addAll(List.of(sources));
    }

    public void add(BiConsumer<ItemStack, List<Component>> lines) {
        builders.add(lines);
    }

    public boolean isEmpty() {
        return tips.isEmpty() && builders.isEmpty();
    }

    @Override
    public void accept(ItemStack stack, List<Component> tooltip) {
        for (var lines : builders) lines.accept(stack, tooltip);
        show(tips, tooltip, GTUtil.isShiftDown());
    }

    public static void show(List<? extends TipSource> tips, List<Component> tooltip, boolean all) {
        var layout = new TipLayout();
        for (TipSource tip : tips) tip.addTo(layout);
        layout.show(tooltip, all);
    }
}
