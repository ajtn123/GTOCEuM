// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.world.InteractionResult;
import net.minecraft.network.chat.Component;
import java.util.Comparator;

/** Each terminal supplies one step. Physical order is bottom to top, then north to south, then west to east. */
public final class ProcessingEncapsulatorMachine extends ElectricMultiblockMachine {
    private long paidUntil = -1;

    public ProcessingEncapsulatorMachine(BlockEntityCreationInfo info) { super(info); }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (isFormed() && isWorkingEnabled() && getOffsetTimer() % 20 == 0) power();
        });
    }

    public void power() {
        if (!isFormed() || !isWorkingEnabled() || paidUntil > getLevel().getGameTime()) return;
        long cost = 20L * GTValues.VA[GTValues.IV];
        if (energyContainer != null && energyContainer.getEnergyStored() >= cost && energyContainer.removeEnergy(cost) == cost)
            paidUntil = getLevel().getGameTime() + 20;
    }

    @Override public void invalidateStructure(String name) {
        paidUntil = -1;
        super.invalidateStructure(name);
    }

    java.util.List<GTRecipe> program() {
        if (!isFormed() || !isWorkingEnabled() || getLevel().getGameTime() >= paidUntil) return null;
        var ports = getParts().stream().filter(MachineAccessPort.class::isInstance).map(MachineAccessPort.class::cast)
                .filter(MachineAccessPort::isTerminal).sorted(Comparator.comparing(MachineAccessPort::getBlockPos)).toList();
        var steps = new java.util.ArrayList<GTRecipe>();
        for (var port : ports) {
            var step = port.step(this);
            if (step == null) return null;
            steps.add(step);
        }
        return steps.isEmpty() ? null : steps;
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        var card = context.getItemInHand();
        if (!card.is(GTItems.TOOL_DATA_STICK.asItem()) || card.getCount() != 1) return super.onUse(context);
        if (!isRemote() && context.getPlayer() != null) {
            var team = TeamResearch.team(getOwnerUUID());
            boolean ok = isFormed() && team != null && team.equals(TeamResearch.team(context.getPlayer().getUUID()));
            if (ok) MachineAccessPort.write(card, this, "center");
            context.getPlayer().sendOverlayMessage(Component.translatable(ok ?
                    "gtoceum_core.line.center" : "gtoceum_core.line.unavailable"));
        }
        return InteractionResult.SUCCESS;
    }
}
