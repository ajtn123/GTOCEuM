// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/KerrNewmanHomogenizer.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's cross-recipe multiblock for GregTech Modern 8.
//   GTOCore's black hole effect is not ported.
package dev.gtoceum.core.common.machine.multiblock.electric;

import dev.gtoceum.core.api.machine.multiblock.CrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;

/** The Kerr-Newman Homogenizer: its parallel limit is its Parallel Hatch's. */
public final class KerrNewmanHomogenizer extends CrossRecipeMultiblockMachine {

    public KerrNewmanHomogenizer(BlockEntityCreationInfo info) {
        super(info, ElectricMultiblockMachine::getHatchParallel);
    }
}
