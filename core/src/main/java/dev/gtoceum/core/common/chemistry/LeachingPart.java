// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.chemistry;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import dev.gtoceum.core.CoreRegistration;
import dev.gtoceum.core.api.registry.GTOMachineBuilder;

/** The lid and distribution manifold use the old machine shells as removable fittings. */
public final class LeachingPart extends MultiblockPartMachine {
    private final boolean lid;

    private LeachingPart(BlockEntityCreationInfo info, boolean lid) {
        super(info);
        this.lid = lid;
    }

    public boolean isLid() {
        return lid;
    }

    public static GTOMachineBuilder lid() {
        return fitting("digestion_tank", GTValues.IV, true).tooltipsKey("gtoceum_core.leaching.lid");
    }

    public static GTOMachineBuilder manifold() {
        return fitting("dissolution_core", GTValues.UIV, false).tooltipsKey("gtoceum_core.leaching.manifold");
    }

    private static GTOMachineBuilder fitting(String id, int tier, boolean lid) {
        return new GTOMachineBuilder(CoreRegistration.REGISTRATE.machine(id, info -> new LeachingPart(info, lid))
                .rotationState(RotationState.NON_Y_AXIS).allowExtendedFacing(true)
                .modelProperty(GTMachineModelProperties.IS_FORMED, false))
                .tier(tier);
    }

    @Override
    public boolean canShared(MultiblockControllerMachine controller, String substructureName) {
        return false;
    }
}
