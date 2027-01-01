// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/cover/AirVentCover.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the current gas collector map and fill the exposed GT face in a transaction once a second.
package dev.gtoceum.core.common.cover;

import com.gregtechceu.gtceu.api.capability.ICoverable;
import com.gregtechceu.gtceu.api.cover.CoverDefinition;
import com.gregtechceu.gtceu.api.cover.CoverBehavior;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.transfer.resource.FluidHandlerResourceHandler;
import dev.gtoceum.core.common.machine.multiblock.generator.AirIntake;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class AirVentCover extends CoverBehavior {
    private TickableSubscription ticks;

    public AirVentCover(CoverDefinition definition, ICoverable host, Direction side) {
        super(definition, host, side);
    }

    @Override public boolean canAttach() {
        return super.canAttach() && coverHolder.getHolder() instanceof MetaMachine &&
                coverHolder.getFluidHandlerCap(attachedSide, false) != null;
    }

    @Override public void onLoad() {
        super.onLoad();
        if (coverHolder.getLevel() instanceof ServerLevel level)
            ticks = coverHolder.subscribeServerTick(ticks, () -> {
                if (coverHolder.getOffsetTimer() % 20 != 0) return;
                var pos = coverHolder.getBlockPos().relative(attachedSide);
                if (!level.isLoaded(pos) || !level.isEmptyBlock(pos)) return;
                var air = AirIntake.air(level);
                if (air == null) return;
                // Access the host directly so this face never queries its own cover.
                var tank = FluidHandlerResourceHandler.of(coverHolder.getFluidHandlerCap(attachedSide, false));
                if (tank == null) return;
                try (var tx = Transaction.openRoot()) {
                    tank.insert(FluidResource.of(air), 200, tx);
                    tx.commit();
                }
            });
    }

    @Override public void onUnload() {
        coverHolder.unsubscribe(ticks);
        ticks = null;
        super.onUnload();
    }

    @Override public void onRemoved() {
        coverHolder.unsubscribe(ticks);
        ticks = null;
        super.onRemoved();
    }
}
