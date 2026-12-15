// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/LargeSteamHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Ported to GregTech Modern 8's fluid hatch: the tank takes only the hatch's fluid, as GTOCore's AE2 fluid key
//   filter did.
// - The language keys are under gtoceum_core; the texts come from GTOCore's language files.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.SteamHatchPartMachine;

import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The large steam input hatches. Each takes one steam fluid, holds {@code 2^m} times a steam hatch, and tells a large
 * steam multiblock how far it may overclock ({@code o}) and how much of its fluid makes one EU ({@code c}).
 */
public final class LargeSteamHatchPartMachine extends FluidHatchPartMachine {

    public static final String ACCEPTED_FLUID = "gtoceum_core.machine.accepted_fluid";
    public static final String CONVERSION_RATE = "gtoceum_core.machine.conversion_rate";

    public final int o;
    public final int m;
    public final double c;
    public final FluidStack f;

    public LargeSteamHatchPartMachine(BlockEntityCreationInfo info, int o, int m, double c, FluidStack f) {
        super(info, 0, IO.IN, new NotifiableFluidTank(1, SteamHatchPartMachine.INITIAL_TANK_CAPACITY << m, IO.IN));
        this.o = o;
        this.m = m;
        this.c = c;
        this.f = f;
        tank.setFilter(stack -> FluidStack.isSameFluid(stack, f));
        circuitSlot.setEnabled(false);
    }

    @Override
    public boolean swapIO() {
        return false;
    }
}
