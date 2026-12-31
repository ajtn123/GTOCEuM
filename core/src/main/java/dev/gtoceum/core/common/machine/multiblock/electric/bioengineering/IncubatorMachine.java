// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/bioengineering/IncubatorMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's tier-casing multiblock for GregTech Modern 8.
// - The filter tier is read from the formed structure's GregTech cleanroom filters, the lowest one counting: 1 for
//   the standard filter, 2 for the sterile one and 3 for the law one.
package dev.gtoceum.core.common.machine.multiblock.electric.bioengineering;

import dev.gtoceum.core.api.machine.multiblock.TierCasingMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.machine.trait.RadioactivityTrait;

import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.network.chat.Component;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Incubator and the Large Incubator: their glass caps their voltage tier, their cleanroom filters set the filter
 * tier their recipes may ask for, and their recipes may need a radiation dose from their radiation hatches.
 */
public final class IncubatorMachine extends TierCasingMultiblockMachine {

    private final RadioactivityTrait radioactivityTrait;
    private int cleanroomTier = 1;

    public IncubatorMachine(BlockEntityCreationInfo info) {
        super(info, GTORecipeDataKeys.GLASS_TIER);
        radioactivityTrait = attachTrait(new RadioactivityTrait());
    }

    public RadioactivityTrait getRadioactivityTrait() {
        return radioactivityTrait;
    }

    public int getCleanroomTier() {
        return cleanroomTier;
    }

    @Override
    public void formStructure(String substructureName) {
        super.formStructure(substructureName);
        tier = Math.min(getCasingTier(GTORecipeDataKeys.GLASS_TIER), tier);
        int lowest = Integer.MAX_VALUE;
        for (var entry : getPatternState(substructureName).getCache().values()) {
            var block = entry.getBlockState().getBlock();
            for (var filter : GTCEuAPI.CLEANROOM_FILTERS.entrySet()) {
                if (filter.getValue().get() == block) {
                    lowest = Math.min(lowest, filter.getKey().getCleanroomType().getTier() + 1);
                }
            }
        }
        cleanroomTier = lowest == Integer.MAX_VALUE ? 1 : lowest;
    }

    @Override
    public void invalidateStructure(String name) {
        super.invalidateStructure(name);
        cleanroomTier = 1;
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe recipe) {
        int required = recipe.data.getIntOr(GTORecipeDataKeys.FILTER_CASING, 0);
        if (required > cleanroomTier) {
            RecipeLogic.putFailureReason(this, recipe,
                    TierCasings.notSatisfied(GTORecipeDataKeys.FILTER_CASING, required, cleanroomTier));
            return null;
        }
        return super.doModifyRecipe(recipe);
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager syncManager) {
        var widgets = super.getWidgetsForDisplay(syncManager);
        var filter = new IntSyncValue(this::getCleanroomTier);
        syncManager.syncValue("cleanroomTier", filter);
        widgets.add(Text.dynamic(() -> Component.translatable("gtoceum_core.tier.value", filter.getIntValue()))
                .asWidget());
        radioactivityTrait.addDisplay(widgets, syncManager);
        return widgets;
    }
}
