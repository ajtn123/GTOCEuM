// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.menu.slot.RestrictedInputSlot;
import appeng.util.Icon;
import brachy.modularui.widgets.slot.ModularSlot;
import net.minecraft.world.inventory.Slot;

/** Extra restrictions for automated inventory gestures. Normal manual clicks stay available. */
public final class TransferSlots {
    private TransferSlots() {}

    public static boolean excluded(Slot slot) {
        if (slot instanceof ModularSlot modular) return !modular.isActive() || modular.isPhantom();
        return slot instanceof RestrictedInputSlot restricted && restricted.getIcon() == Icon.BACKGROUND_VIEW_CELL;
    }
}
