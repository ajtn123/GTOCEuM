// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/research/DataCenter.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Drive team computation directly from the data bank tick. Omit overclocking and template export.
package dev.gtoceum.core.common.machine.multiblock.electric.research;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableComputationContainer;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.research.DataBankMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.DataAccessHatchMachine;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.api.research.ResearchQueue;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;

public final class DataCenter extends DataBankMachine {
    @SaveField
    private int coolantTicks;
    private int inputLimit;

    public DataCenter(BlockEntityCreationInfo info) {
        super(info);
    }

    public int getInputLimit() {
        return inputLimit;
    }

    public long getResearchEUt() {
        return 2L * Math.max(getEnergyUsage(), GTValues.VA[GTValues.EV]);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) scheduleForNextServerTick(() -> {
            var team = TeamResearch.team(getOwnerUUID());
            if (team != null && getLevel() instanceof ServerLevel level) {
                ResearchQueue.get(level).bind(team, GlobalPos.of(level.dimension(), getBlockPos()));
            }
        });
    }

    @Override
    public void onMachineDestroyed() {
        if (getLevel() instanceof ServerLevel level) {
            ResearchQueue.get(level).remove(GlobalPos.of(level.dimension(), getBlockPos()));
        }
        super.onMachineDestroyed();
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        if (!isFormed() || isRemote()) return;
        var glass = new TierCasings(GTORecipeDataKeys.GLASS_TIER);
        glass.read(getDefaultPatternState());
        int tier = glass.getTier(GTORecipeDataKeys.GLASS_TIER) - GTValues.LuV;
        int slots = 0;
        for (var part : getParts()) {
            if (part instanceof DataAccessHatchMachine hatch) slots += hatch.importItems.getSlots();
        }
        inputLimit = tier < 0 ? 0 : (int) ((16L << tier) * (1 + slots / 10000d));
    }

    @Override
    public void tick() {
        if (!isFormed() || !(getLevel() instanceof ServerLevel level)) {
            updateTickSubscription();
            return;
        }
        var team = TeamResearch.team(getOwnerUUID());
        var queue = ResearchQueue.get(level);
        var position = GlobalPos.of(level.dimension(), getBlockPos());
        var node = team == null ? null : queue.bind(team, position).target().orElse(null);
        if (node == null) {
            super.tick();
            return;
        }
        if (!isWorkingEnabled()) return;
        var history = TeamResearch.get(level);
        long remaining = node.requiredWork(history, team) - history.work(team, node);
        if (remaining <= 0 || !node.prerequisitesMet(history, team)) {
            queue.cancel(team, position);
            super.tick();
            return;
        }
        int work = compute((int) Math.min(inputLimit, remaining));
        getRecipeLogic().setStatus(work > 0 ? RecipeLogic.Status.WORKING : RecipeLogic.Status.IDLE);
        if (work > 0) {
            history.contribute(team, node, work);
            if (work >= remaining) queue.cancel(team, position);
        }
    }

    private int compute(int limit) {
        long eut = getResearchEUt();
        var energy = getEnergyContainer();
        if (limit <= 0 || energy.getEnergyStored() < eut) return 0;
        for (var input : getTraitsFromParts(NotifiableComputationContainer.class)) {
            if (input.isTransmitter() || input.getHandlerIO() != IO.IN) continue;
            int available = input.requestCWUt(limit, true);
            if (available <= 0) continue;
            if (coolantTicks == 0 && !refill()) return 0;
            int actual = input.requestCWUt(Math.min(limit, available), false);
            if (actual <= 0 || energy.removeEnergy(eut) != eut) return 0;
            coolantTicks--;
            return actual;
        }
        return 0;
    }

    private boolean refill() {
        // Import hatches disallow external draining. Use the controller's normal recipe input path.
        var coolant = GTRecipeBuilder.ofRaw().inputFluids(GTMaterials.PCBCoolant, 100).build();
        if (!RecipeHelper.matchContents(this, coolant).isSuccess() ||
                !RecipeHelper.handleRecipeIO(this, coolant, IO.IN, getRecipeLogic().getChanceCaches()).isSuccess()) return false;
        coolantTicks = 20;
        return true;
    }
}
