// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;

/** Each job pays for the whole linked sequence, net of intermediate products. */
public final class EncapsulatorExecutionModuleMachine extends ElectricMultiblockMachine {
    @SaveField private boolean linked;
    @SaveField private long address;
    @SaveField private String signature = "";

    public EncapsulatorExecutionModuleMachine(BlockEntityCreationInfo info) {
        super(info, new LineLogic(), machine -> machine.getHatchParallel());
        getRecipeLogic().setKeepSubscribing(true);
    }

    public boolean bind(ProcessingEncapsulatorMachine center) {
        if (isRemote() || !isFormed() || !center.isFormed() || getLevel() != center.getLevel()
                || !MachineAccessPort.sameTeam(this, center) || getRecipeLogic().isActive()) return false;
        var steps = center.program();
        if (steps == null || PackagedLine.build(steps, getMaxVoltage()) == null) return false;
        signature = signature(steps);
        address = center.getBlockPos().asLong();
        linked = true;
        setChanged();
        return true;
    }

    @Override public InteractionResult onUse(ExtendedUseOnContext context) {
        var card = context.getItemInHand();
        if (!card.is(GTItems.TOOL_DATA_STICK.asItem())) return super.onUse(context);
        if (!isRemote() && context.getPlayer() != null) {
            var team = TeamResearch.team(getOwnerUUID());
            boolean ok = team != null && team.equals(TeamResearch.team(context.getPlayer().getUUID())) &&
                    MachineAccessPort.read(card, this, "center") instanceof ProcessingEncapsulatorMachine center && bind(center);
            context.getPlayer().sendOverlayMessage(Component.translatable(ok ?
                    "gtoceum_core.line.connected" : "gtoceum_core.line.unavailable"));
        }
        return InteractionResult.SUCCESS;
    }

    private static String signature(java.util.List<GTRecipe> steps) {
        return steps.stream().map(step -> step.id.toString()).collect(java.util.stream.Collectors.joining("|"));
    }

    public GTRecipe nextStep() {
        if (!linked || !isFormed() || isRemote()) return null;
        var pos = BlockPos.of(address);
        if (!getLevel().hasChunkAt(pos) || !(MetaMachine.getMachine(getLevel(), pos) instanceof ProcessingEncapsulatorMachine center)
                || !MachineAccessPort.sameTeam(this, center)) return null;
        var steps = center.program();
        if (steps == null || !signature.equals(signature(steps))) return null;
        var line = PackagedLine.build(steps, getMaxVoltage());
        if (line == null) return null;
        for (var handler : getCapabilitiesFlat(com.gregtechceu.gtceu.api.capability.recipe.IO.IN,
                com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability.CAP)) {
            for (Object item : handler.getContents()) {
                if (item instanceof net.minecraft.world.item.ItemStack stack &&
                        stack.is(appeng.core.definitions.AEItems.BLANK_PATTERN.asItem())) return line.job(true);
            }
        }
        return line.job(false);
    }

    private static final class LineLogic extends RecoverableRecipeLogic {
        @Override public void findAndHandleRecipe() {
            var machine = (EncapsulatorExecutionModuleMachine) getMachine();
            lastRecipe = lastOriginRecipe = lastUnrolledRecipe = null;
            var job = machine.nextStep();
            if (job != null) checkMatchedRecipeAvailable(job.copy());
        }

        @Override public void onRecipeFinish() {
            markLastRecipeDirty();
            super.onRecipeFinish();
        }
    }
}
