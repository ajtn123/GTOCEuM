// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.wireless.energy;

import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.trait.GridNodeHolder;
import net.minecraft.core.Direction;
import java.util.EnumSet;

/** Channel-bearing ME endpoint. GT packet direction is controlled separately by the energy container. */
public final class MEPowerNode extends GridNodeHolder {
    public MEPowerNode(IGridConnectedMachine machine) {
        super(machine);
        getMainNode().setExposedOnSides(EnumSet.allOf(Direction.class));
    }

    @Override protected void createMainNode() {
        if (!getMainNode().isReady() && !getMachine().isRemoved()) super.createMainNode();
    }
}
