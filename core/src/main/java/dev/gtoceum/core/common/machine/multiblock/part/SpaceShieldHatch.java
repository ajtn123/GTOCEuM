// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/SpaceShieldHatch.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Resolve the attached controller and its loaded parts using GregTech Modern.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;

public final class SpaceShieldHatch extends MultiblockPartMachine {
    public SpaceShieldHatch(BlockEntityCreationInfo info) { super(info); }

    @Override public boolean canShared(MultiblockControllerMachine controller, String name) { return false; }

    public boolean ready(MultiblockControllerMachine host) {
        return host.isFormed() && getControllers().contains(host) && host.getParts().stream().anyMatch(part ->
                com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.INPUT_LASER.isApplicable(part.getBlockState().getBlock()));
    }
}
