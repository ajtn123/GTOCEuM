// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;

/** A sealed thermal bath. The fluid's registered temperature sets the contact temperature. */
public final class HeatHatchPartMachine extends FluidHatchPartMachine {
    private final int limit;

    public HeatHatchPartMachine(BlockEntityCreationInfo info, int limit) {
        super(info, limit > 850 ? GTValues.IV : GTValues.ULV, IO.BOTH, INITIAL_TANK_CAPACITY_1X, 1);
        this.limit = limit;
    }

    public int maxTemperature() { return limit; }

    public int heatSignal() {
        return Math.ceilDiv(Math.max(0, temperature()) * 15, limit);
    }

    /** Empty ports have no temperature and cannot satisfy a cold recipe. */
    public int temperature() {
        var fluid = tank.getFluidInTank(0);
        return fluid.getAmount() < 1000 ? -1 : Math.min(limit, fluid.getFluid().getFluidType().getTemperature());
    }
}
