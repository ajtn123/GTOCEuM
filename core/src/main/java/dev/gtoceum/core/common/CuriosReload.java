// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common;

import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import top.theillusivec4.curios.common.data.CuriosSlotResources;

/** Curios 15 creates a fresh listener on reload, but populates its slot maps only at server startup. */
public final class CuriosReload {
    private CuriosReload() {}

    public static void beforeSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() != null) return;
        var slots = CuriosSlotResources.SERVER;
        // Populate before Curios sends the new maps and refreshes equipped inventories.
        if (slots != null && slots.getSlots().isEmpty()) slots.populateData();
    }
}
