// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/steam/LargeSteamMultiblockMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and written against GregTech Modern 8's block entity creation info.
package dev.gtoceum.core.common.machine.multiblock.steam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;

import dev.gtoceum.core.config.GTORules;

public final class LargeSteamMultiblockMachine extends BaseSteamMultiblockMachine {

    public LargeSteamMultiblockMachine(BlockEntityCreationInfo info) {
        super(info, GTORules.LARGE_STEAM_PARALLELS.get(), GTORules.LARGE_STEAM_DURATION.get());
    }

    public LargeSteamMultiblockMachine(BlockEntityCreationInfo info, int eut) {
        super(info, GTORules.LARGE_STEAM_PARALLELS.get(), eut, GTORules.LARGE_STEAM_DURATION.get());
    }

    @Override
    protected boolean canOverclock() {
        return true;
    }
}
