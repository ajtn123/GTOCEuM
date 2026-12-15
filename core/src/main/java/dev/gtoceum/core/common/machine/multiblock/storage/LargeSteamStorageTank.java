// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/storage/LargeSteamStorageTank.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's multiblock tank. GregTech Modern 8's
//   tanks hold at most Integer.MAX_VALUE mB, so the capacity rule's normal preset of 8,640,000,000 mB is capped there.
package dev.gtoceum.core.common.machine.multiblock.storage;

import dev.gtoceum.core.config.GTORules;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.MultiblockTankMachine;

/** The Large Steam Storage Tank: a multiblock tank that holds only steam. */
public class LargeSteamStorageTank extends MultiblockTankMachine {

    public LargeSteamStorageTank(BlockEntityCreationInfo info) {
        super(info, (int) Math.min(Integer.MAX_VALUE, GTORules.STEAM_TANK_CAPACITY.get()), null);
        getTank().setFilter(stack -> stack.getFluid() == GTMaterials.Steam.get().getFluid());
    }
}
