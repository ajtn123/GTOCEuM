// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/maintenance/ACMHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - GTOCore's ACMHatchPartMachine.onMachinePlaced as a block placement event, as GregTech Modern 8 has no placement
//   hook on machines.
package dev.gtoceum.core.common.forge;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.ACMHatchPartMachine;

import com.gregtechceu.gtceu.api.machine.MetaMachine;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Sneak-placing a load regulating auto maintenance hatch sets its duration multiplier to the minimum. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class ConfigurableMaintenanceHandler {

    private ConfigurableMaintenanceHandler() {}

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() == null || !event.getEntity().isShiftKeyDown() || event.getLevel().isClientSide()) return;
        if (MetaMachine.getMachine(event.getLevel(), event.getPos()) instanceof ACMHatchPartMachine hatch) {
            hatch.setDurationMultiplier(ACMHatchPartMachine.minMultiplier());
        }
    }
}
