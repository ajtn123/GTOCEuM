// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/WirelessOpticalDataHatchMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Resolve live team channels and preserve the GT8 bank and visited-hatch checks.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.IDataAccessHatch;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.multiblock.part.OpticalDataHatchMachine;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import net.minecraft.world.InteractionResult;

import java.util.Collection;

public final class WirelessOpticalDataHatchMachine extends OpticalDataHatchMachine implements WirelessChannels.Endpoint {
    @SaveField private int channel;

    public WirelessOpticalDataHatchMachine(BlockEntityCreationInfo info, boolean transmitter) {
        super(info, transmitter);
    }

    @Override public int channel() { return channel; }
    @Override public void setChannel(int value) { channel = Math.floorMod(value, 16); setChanged(); }
    @Override public void onLoad() { super.onLoad(); if (isTransmitter()) WirelessChannels.register(this); }
    @Override public void onUnload() { WirelessChannels.remove(this); super.onUnload(); }

    @Override
    protected InteractionResult onScrewdriverClick(ExtendedUseOnContext context) {
        WirelessChannels.cycle(this, context.getPlayer());
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isRecipeAvailable(GTRecipe recipe, Collection<IDataAccessHatch> seen) {
        if (isTransmitter()) return super.isRecipeAvailable(recipe, seen);
        seen.add(this);
        for (var source : WirelessChannels.sources(this, WirelessOpticalDataHatchMachine.class)) {
            if (!seen.contains(source) && source.isRecipeAvailable(recipe, seen)) return true;
        }
        return false;
    }
}
