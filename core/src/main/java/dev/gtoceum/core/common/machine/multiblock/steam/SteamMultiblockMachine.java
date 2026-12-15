// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/steam/SteamMultiblockMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and written against GregTech Modern 8's block entity creation info.
package dev.gtoceum.core.common.machine.multiblock.steam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;

import dev.gtoceum.core.config.GTORules;

public final class SteamMultiblockMachine extends BaseSteamMultiblockMachine {

    public SteamMultiblockMachine(BlockEntityCreationInfo info) {
        super(info, GTORules.STEAM_PARALLELS.get(), GTORules.STEAM_DURATION.get());
    }

    public SteamMultiblockMachine(BlockEntityCreationInfo info, int eut) {
        super(info, GTORules.STEAM_PARALLELS.get(), eut, GTORules.STEAM_DURATION.get());
    }
}
