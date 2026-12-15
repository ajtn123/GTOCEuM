// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/InfiniteIntakeHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the loaded gas collector map and a GT Modern tank. Stop on obstruction or shutdown.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.generator.AirIntake;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public final class InfiniteIntakeHatchPartMachine extends FluidHatchPartMachine {
    public InfiniteIntakeHatchPartMachine(BlockEntityCreationInfo info) {
        super(info, GTValues.ULV, IO.IN, new NotifiableFluidTank(1, 64000, IO.IN, IO.NONE));
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (getOffsetTimer() % 20 == 0) intake();
        });
    }

    public void intake() {
        if (!isWorkingEnabled() || !(getLevel() instanceof ServerLevel level)) return;
        var front = getBlockPos().relative(getFrontFacing());
        if (!level.hasChunkAt(front) || !level.isEmptyBlock(front)) return;
        var air = AirIntake.air(level);
        if (air != null) tank.fillInternal(new FluidStack(air, 8000), IFluidHandler.FluidAction.EXECUTE);
    }
}
