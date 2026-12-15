// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/electric/VacuumPumpMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's simple tiered machine. A recipe of
//   another tier fails in doModifyRecipe. The vacuum tier tooltip on the machine's screen is left out.
package dev.gtoceum.core.common.machine.electric;

import dev.gtoceum.core.api.machine.feature.IVacuumMachine;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.common.data.machines.GTMachineUtils;

import org.jetbrains.annotations.Nullable;

/**
 * GTOCore's vacuum pump. While it works it pumps down, by 2 times its tier's voltage each second up to 12,000; idle,
 * it loses twice that. Every 1,200 makes one vacuum tier, up to its own tier plus one, which it gives the machines
 * beside it.
 */
public final class VacuumPumpMachine extends SimpleTieredMachine implements IVacuumMachine {

    @SaveField
    @SyncToClient
    private int vacuumTier;
    @SaveField
    private int totalEU;
    private @Nullable TickableSubscription tickSubs;

    public VacuumPumpMachine(BlockEntityCreationInfo info, int tier) {
        super(info, tier, GTMachineUtils.defaultTankSizeFunction);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) tickSubs = subscribeServerTick(this::tick);
    }

    @Override
    public void onUnload() {
        super.onUnload();
        unsubscribe(tickSubs);
        tickSubs = null;
    }

    private void tick() {
        if (getOffsetTimer() % 20 != 0) return;
        if (getRecipeLogic().isWorking()) {
            if (totalEU < 12000) totalEU += 2 * (int) GTValues.VA[getTier()];
        } else if (totalEU > 0) {
            totalEU = Math.max(0, totalEU - 4 * (int) GTValues.VA[getTier()]);
        }
        int tier = Math.min(getTier() + 1, (int) Math.ceil(totalEU / 1200.0));
        if (tier != vacuumTier) {
            vacuumTier = tier;
            syncDataHolder.markClientSyncFieldDirty("vacuumTier");
        }
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe recipe) {
        if (getTier() != recipe.data.getIntOr(GTORecipeDataKeys.TIER, -1)) return null;
        return super.doModifyRecipe(recipe);
    }

    @Override
    public int getVacuumTier() {
        return vacuumTier;
    }
}
