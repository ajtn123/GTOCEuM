// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/research/DataCenter.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Apply team overclocking to live optical supply each tick. ResearchCommand handles template export.
package dev.gtoceum.core.common.machine.multiblock.electric.research;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableComputationContainer;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.item.GTDataComponents;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.research.DataBankMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.DataAccessHatchMachine;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.ISubscription;
import com.gregtechceu.gtceu.utils.ResearchManager;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.ResearchQueue;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeMap;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

public final class DataCenter extends DataBankMachine {
    @SaveField
    private int coolantTicks;
    private final List<ISubscription> hatchListeners = new ArrayList<>();
    private double baseLimit;
    // An idle center must not keep a previous reload's entire recipe map alive.
    private WeakReference<RecipeMap> lastRecipes = new WeakReference<>(null);
    private int inputLimit;

    public DataCenter(BlockEntityCreationInfo info) {
        super(info);
    }

    public int getInputLimit() {
        if (baseLimit == 0 || !(getLevel() instanceof ServerLevel level)) return 0;
        var recipes = level.recipeAccess().recipeMap();
        if (!lastRecipes.refersTo(recipes)) {
            // Use the same lookup as GregTech's hatch. Multiple sticks may reference the same recipe.
            var stored = new HashSet<GTRecipe>();
            for (var part : getParts()) {
                if (!(part instanceof DataAccessHatchMachine hatch)) continue;
                var items = hatch.importItems;
                for (int i = 0; i < items.getSlots(); i++) {
                    var stack = items.getStackInSlot(i);
                    var data = stack.get(GTDataComponents.RESEARCH_ITEM);
                    if (data == null || !ResearchManager.isStackDataItem(stack, true)) continue;
                    var entries = data.recipeType().getDataStickEntry(data.researchId());
                    if (entries != null) stored.addAll(entries);
                }
            }
            inputLimit = (int) (baseLimit * (1 + stored.size() / 100d));
            lastRecipes = new WeakReference<>(recipes);
        }
        return inputLimit;
    }

    /** Each tripling of available supply doubles the live request, as in the original data center. */
    public int researchRate(TeamResearch history, UUID team, int available) {
        int rate = getInputLimit();
        if (rate <= 0 || available <= 0) return 0;
        if (available <= rate) return available;
        int threshold = rate;
        if (threshold <= available / 3 && ResearchNode.require("data_center_overclocking").unlocked(history, team)) {
            // Compare before multiplying. The optical network uses signed 32-bit CWU/t.
            while (threshold <= available / 3) {
                threshold *= 3;
                rate *= 2;
            }
        }
        return rate;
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
        clearHatches();
        super.formStructure(name);
        if (!isFormed() || isRemote()) return;
        var glass = new TierCasings(GTORecipeDataKeys.GLASS_TIER);
        glass.read(getDefaultPatternState());
        int tier = glass.getTier(GTORecipeDataKeys.GLASS_TIER) - GTValues.LuV;
        int slots = 0;
        for (var part : getParts()) {
            if (part instanceof DataAccessHatchMachine hatch) {
                slots += hatch.importItems.getSlots();
                hatchListeners.add(hatch.importItems.addChangedListener(() -> lastRecipes.clear()));
            }
        }
        baseLimit = tier < 0 ? 0 : (16L << tier) * (1 + slots / 10000d);
    }

    private void clearHatches() {
        hatchListeners.forEach(ISubscription::unsubscribe);
        hatchListeners.clear();
        lastRecipes.clear();
        baseLimit = 0;
    }

    @Override
    public void invalidateStructure(String name) {
        clearHatches();
        super.invalidateStructure(name);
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
        int work = compute(history, team, remaining);
        getRecipeLogic().setStatus(work > 0 ? RecipeLogic.Status.WORKING : RecipeLogic.Status.IDLE);
        if (work > 0) {
            history.contribute(team, node, work);
            if (work >= remaining) queue.cancel(team, position);
        }
    }

    private int compute(TeamResearch history, UUID team, long remaining) {
        long eut = getResearchEUt();
        var energy = getEnergyContainer();
        if (baseLimit <= 0 || energy.getEnergyStored() < eut) return 0;
        for (var input : getTraitsFromParts(NotifiableComputationContainer.class)) {
            if (input.isTransmitter() || input.getHandlerIO() != IO.IN) continue;
            int available = input.requestCWUt(Integer.MAX_VALUE, true);
            int request = (int) Math.min(remaining, researchRate(history, team, available));
            if (request <= 0) continue;
            if (coolantTicks == 0 && !refill()) return 0;
            int actual = input.requestCWUt(request, false);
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
