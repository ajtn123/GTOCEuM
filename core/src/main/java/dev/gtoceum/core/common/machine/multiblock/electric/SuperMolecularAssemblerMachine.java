// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/SuperMolecularAssemblerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use AE2's native crafting plan and reserve power at the accepting hatch.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;

public final class SuperMolecularAssemblerMachine extends ElectricMultiblockMachine {
    public SuperMolecularAssemblerMachine(BlockEntityCreationInfo info) { super(info); }

    public boolean pay(int items) {
        if (items < 1 || !isFormed() || !isWorkingEnabled() || isRemote()) return false;
        var power = getEnergyContainer();
        return power.getEnergyStored() >= items && power.removeEnergy(items) == items;
    }
}
