// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/InfiniteWaterHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Ported to GregTech Modern 8's fluid hatch, with a tank that never runs out in place of GTOLib's infinite source.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.transfer.fluid.CustomFluidTank;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/** An input hatch that holds endless water for recipes. */
public final class InfiniteWaterHatchPartMachine extends FluidHatchPartMachine {

    public InfiniteWaterHatchPartMachine(BlockEntityCreationInfo info) {
        super(info, GTValues.IV, IO.IN, new NotifiableFluidTank(List.of(new EndlessWaterTank()), IO.IN, IO.NONE));
        circuitSlot.setEnabled(false);
    }

    @Override
    public boolean swapIO() {
        return false;
    }

    @Override
    public boolean shouldOpenUI(Player player, InteractionHand hand, BlockHitResult hit) {
        return false;
    }

    /** Always full of water: draining takes nothing away and filling adds nothing. */
    private static final class EndlessWaterTank extends CustomFluidTank {

        private EndlessWaterTank() {
            super(Integer.MAX_VALUE);
            setFluid(new FluidStack(Fluids.WATER, Integer.MAX_VALUE));
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return maxDrain <= 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, maxDrain);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return resource.is(Fluids.WATER) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public CompoundTag serializeNBT(HolderLookup.Provider provider) {
            return new CompoundTag();
        }

        @Override
        public void deserializeNBT(HolderLookup.Provider provider, CompoundTag nbt) {}
    }
}
