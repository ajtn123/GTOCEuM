// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/machine/multiblock/part/WirelessNetworkComputationHatchMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Route GT8 computation requests through loaded team transmitters by channel.
package dev.gtoceum.core.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.IOpticalComputationProvider;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableComputationContainer;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import net.minecraft.world.InteractionResult;

import java.util.Collection;
import java.util.List;

public final class WirelessNetworkComputationHatchMachine extends MultiblockPartMachine implements WirelessChannels.Endpoint {
    @SaveField private int channel;
    private final NotifiableComputationContainer port;

    public WirelessNetworkComputationHatchMachine(BlockEntityCreationInfo info, boolean transmitter) {
        super(info);
        port = attachTrait(transmitter ? new NotifiableComputationContainer(IO.IN, true) : new Receiver());
    }

    @Override public int channel() { return channel; }
    @Override public void setChannel(int value) { channel = Math.floorMod(value, 16); setChanged(); }
    @Override public void onLoad() { super.onLoad(); if (port.isTransmitter()) WirelessChannels.register(this); }
    @Override public void onUnload() { WirelessChannels.remove(this); super.onUnload(); }
    @Override public boolean canShared(MultiblockControllerMachine controller, String name) { return false; }

    @Override
    protected InteractionResult onScrewdriverClick(ExtendedUseOnContext context) {
        WirelessChannels.cycle(this, context.getPlayer());
        return InteractionResult.SUCCESS;
    }

    private final class Receiver extends NotifiableComputationContainer {
        Receiver() { super(IO.IN, false); }

        @Override public IOpticalComputationProvider getComputationProvider() { return this; }

        @Override
        public int requestCWUt(int amount, boolean simulate, Collection<IOpticalComputationProvider> seen) {
            return route(amount, simulate, false, seen);
        }

        @Override
        public int getMaxCWUt(Collection<IOpticalComputationProvider> seen) {
            return route(Integer.MAX_VALUE, true, true, seen);
        }

        private int route(int amount, boolean simulate, boolean capacity, Collection<IOpticalComputationProvider> seen) {
            if (amount <= 0) return 0;
            seen.add(this);
            int remaining = amount;
            for (var source : WirelessChannels.sources(WirelessNetworkComputationHatchMachine.this,
                    WirelessNetworkComputationHatchMachine.class)) {
                if (seen.contains(source.port)) continue;
                for (var controller : source.getControllers()) {
                    if (!controller.isFormed() || !(controller instanceof IOpticalComputationProvider provider)
                            || seen.contains(provider)) continue;
                    seen.add(source.port);
                    int delivered = capacity ? provider.getMaxCWUt(seen) : provider.requestCWUt(remaining, simulate, seen);
                    if (!seen.contains(provider)) seen.add(provider);
                    remaining -= Math.clamp(delivered, 0, remaining);
                    if (remaining == 0) return amount;
                }
            }
            return amount - remaining;
        }

        @Override
        public boolean canBridge(Collection<IOpticalComputationProvider> seen) {
            seen.add(this);
            for (var source : WirelessChannels.sources(WirelessNetworkComputationHatchMachine.this,
                    WirelessNetworkComputationHatchMachine.class)) {
                if (!seen.contains(source.port) && !source.port.canBridge(seen)) return false;
            }
            return true;
        }

        @Override
        public List<Integer> handleRecipeInner(IO io, GTRecipe recipe, List<Integer> left, boolean simulate) {
            if (io != IO.IN) return left;
            int needed = left.stream().mapToInt(Integer::intValue).sum();
            int available = requestCWUt(Integer.MAX_VALUE, true);
            if (available < needed) return left;
            boolean total = recipe != null && recipe.data.getBooleanOr("duration_is_total_cwu", false);
            int drawn = simulate ? available : requestCWUt(total ? available : needed, false);
            if (drawn < needed) return List.of(needed - drawn);
            if (!simulate && total) for (var controller : getControllers()) {
                if (controller instanceof WorkableMultiblockMachine machine)
                    machine.getRecipeLogic().setProgressDelta(drawn - 1);
            }
            return List.of();
        }
    }
}
