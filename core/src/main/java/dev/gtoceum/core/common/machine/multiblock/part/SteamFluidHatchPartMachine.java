// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/SteamFluidHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Ported to GregTech Modern 8's fluid hatch. It keeps GregTech's panel style in place of GTOCore's steam skin.
package dev.gtoceum.core.common.machine.multiblock.part;

import dev.gtoceum.core.GtoceumCore;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;

import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.fluids.FluidStack;

/** The steam multiblocks' fluid input and output hatches: one tank of 16 buckets. Screwdrivers swap them. */
public class SteamFluidHatchPartMachine extends FluidHatchPartMachine {

    public SteamFluidHatchPartMachine(BlockEntityCreationInfo info, IO io) {
        super(info, 1, io, INITIAL_TANK_CAPACITY_1X, 1);
    }

    @Override
    public boolean swapIO() {
        BlockPos pos = getBlockPos();
        String swappedName = switch (io) {
            case IN -> "steam_fluid_output_hatch";
            case OUT -> "steam_fluid_input_hatch";
            default -> null;
        };
        MachineDefinition definition = swappedName == null ? null :
                GTRegistries.MACHINES.getValue(GtoceumCore.id(swappedName));
        if (definition == null) return false;
        var tanks = new FluidStack[tank.getTanks()];
        for (int i = 0; i < tanks.length; i++) tanks[i] = tank.getFluidInTank(i).copy();
        var front = getFrontFacing();
        var upwards = getUpwardsFacing();
        int color = getPaintingColor();
        getLevel().setBlockAndUpdate(pos, definition.getBlock().defaultBlockState());
        if (getLevel().getBlockEntity(pos) instanceof FluidHatchPartMachine swapped) {
            swapped.setFrontFacing(front);
            swapped.setUpwardsFacing(upwards);
            swapped.setPaintingColor(color);
            for (int i = 0; i < tanks.length && i < swapped.tank.getTanks(); i++) {
                swapped.tank.setFluidInTank(i, tanks[i]);
            }
        }
        return true;
    }
}
