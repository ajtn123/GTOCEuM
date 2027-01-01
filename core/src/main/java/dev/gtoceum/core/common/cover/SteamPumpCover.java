// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/cover/SteamPumpCover.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern fluid transfers. An optional filter can narrow the steam-only pump.
package dev.gtoceum.core.common.cover;

import com.gregtechceu.gtceu.api.capability.ICoverable;
import com.gregtechceu.gtceu.api.cover.CoverDefinition;
import com.gregtechceu.gtceu.common.cover.PumpCover;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.utils.GTTransferUtils;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

public final class SteamPumpCover extends PumpCover {
    public SteamPumpCover(CoverDefinition definition, ICoverable host, Direction side) {
        super(definition, host, side, 1, 1_000_000);
    }

    @Override
    protected int transferAny(ResourceHandler<FluidResource> source, ResourceHandler<FluidResource> destination,
                              int limit) {
        var steam = GTMaterials.Steam.getFluid();
        return GTTransferUtils.transferFluidsFiltered(source, destination,
                stack -> stack.is(steam) && filterHandler.test(stack), limit);
    }
}
