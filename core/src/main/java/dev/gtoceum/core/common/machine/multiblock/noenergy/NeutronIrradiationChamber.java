// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/noenergy/NeutronIrradiationChamber.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern's part inventory and controller tick subscriptions.
package dev.gtoceum.core.common.machine.multiblock.noenergy;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import dev.gtoceum.core.api.machine.multiblock.NoEnergyMultiblockMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.FastNeutronBreederReactor;
import dev.gtoceum.core.common.machine.multiblock.part.NeutronIrradiationPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.SensorPartMachine;

public final class NeutronIrradiationChamber extends NoEnergyMultiblockMachine {
    @SaveField private boolean minimumMode = true;

    public NeutronIrradiationChamber(BlockEntityCreationInfo info) {
        super(info);
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (getOffsetTimer() % 5 == 0) process(getOffsetTimer() % 20 == 0);
        });
    }

    @Override
    protected InteractionResult onScrewdriverClick(ExtendedUseOnContext context) {
        if (!isRemote() && context.getPlayer() != null) {
            minimumMode = !minimumMode;
            setChanged();
            context.getPlayer().sendOverlayMessage(Component.translatable(minimumMode ?
                    "gtoceum_core.gui.flux.minimum" : "gtoceum_core.gui.flux.average"));
        }
        return InteractionResult.SUCCESS;
    }

    public void process(boolean replenish) {
        if (!isFormed() || !isWorkingEnabled()) return;
        var hatches = getParts().stream().filter(NeutronIrradiationPartMachine.class::isInstance)
                .map(NeutronIrradiationPartMachine.class::cast).toList();
        if (hatches.isEmpty()) return;
        long total = 0;
        if (replenish) {
            for (var part : getParts()) {
                if (!(part instanceof ItemBusPartMachine bus) || bus.getInventory().getHandlerIO() != IO.IN) continue;
                var inventory = bus.getInventory().storage;
                for (int i = 0; i < inventory.getSlots(); i++) {
                    var stack = inventory.getStackInSlot(i);
                    int value = FastNeutronBreederReactor.source(stack);
                    if (value != 0) total += 1000L * value * inventory.extractItem(i, stack.getCount(), false).getCount();
                }
            }
        }
        long minimum = Long.MAX_VALUE, sum = 0;
        for (var hatch : hatches) {
            hatch.advance(total / hatches.size());
            minimum = Math.min(minimum, hatch.flux());
            sum += hatch.flux();
        }
        if (replenish) for (var part : getParts())
            if (part instanceof SensorPartMachine sensor)
                sensor.update((minimumMode ? minimum : sum / hatches.size()) / 1_000_000f);
    }
}
