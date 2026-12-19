// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.common.mui.GTByteBufAdapters;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.GenericSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Window lines that the server writes. A line without text takes no space. */
public final class SyncedText {

    private SyncedText() {}

    public static IWidget line(PanelSyncManager sync, String name, Supplier<@Nullable Component> text) {
        var value = GenericSyncValue.<FriendlyByteBuf, Component>builder(Component.class)
                .nullable()
                .adapter(GTByteBufAdapters.COMPONENT)
                .getter(text)
                .build();
        sync.syncValue(name, value);
        return Text.dynamic(() -> value.getValue() == null ? Component.empty() : value.getValue()).asWidget()
                .setEnabledIf(widget -> value.getValue() != null);
    }

    /** The first {@code max} of a list of lines whose length can change. */
    public static List<IWidget> lines(PanelSyncManager sync, String name, int max, Supplier<List<Component>> text) {
        var widgets = new ArrayList<IWidget>(max);
        // The first line asks for the list, and the others read from it.
        List<Component> current = new ArrayList<>();
        for (int i = 0; i < max; i++) {
            int index = i;
            widgets.add(line(sync, name + i, () -> {
                if (index == 0) {
                    current.clear();
                    current.addAll(text.get());
                }
                return index < current.size() ? current.get(index) : null;
            }));
        }
        return widgets;
    }
}
