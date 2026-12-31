// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/trait/RadioactivityTrait.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's machine traits: it checks a recipe
//   as the multiblock modifies it, reads its radiation hatches from the formed parts, and gives a status line in
//   place of GTOLib's screen readouts.
package dev.gtoceum.core.common.machine.trait;

import dev.gtoceum.core.api.machine.part.IRadiationHatch;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;

import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.trait.MachineTrait;
import com.gregtechceu.gtceu.api.machine.trait.feature.IRecipeLogicModifierTrait;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.network.chat.Component;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/**
 * A multiblock's radiation: a recipe that names a radiation dose runs only while the multiblock's radiation hatches
 * give that dose, within 5 Sv.
 */
public class RadioactivityTrait extends MachineTrait implements IRecipeLogicModifierTrait {

    public static final String DOSE = "gtoceum_core.recipe.radioactivity";
    public static final String RADIATION = "gtoceum_core.idle_reason.radiation";
    private static final int TOLERANCE = 5;

    private int recipeRadioactivity;

    /** The dose the multiblock's radiation hatches give now. */
    public int getRadioactivity() {
        int radioactivity = 0;
        if (getMachine() instanceof MultiblockControllerMachine controller && controller.isFormed()) {
            for (MultiblockPartMachine part : controller.getParts()) {
                if (part instanceof IRadiationHatch hatch) radioactivity += hatch.getRadioactivity();
            }
        }
        return radioactivity;
    }

    /** The dose the current recipe needs, or 0. */
    public int getRecipeRadioactivity() {
        return recipeRadioactivity;
    }

    @Override
    public @Nullable GTRecipe modifyRecipe(GTRecipe recipe) {
        recipeRadioactivity = recipe.data.getIntOr(GTORecipeDataKeys.RADIOACTIVITY, 0);
        if (recipeRadioactivity > 0 && Math.abs(getRadioactivity() - recipeRadioactivity) > TOLERANCE) return null;
        return recipe;
    }

    @Override
    public void afterWorking() {
        recipeRadioactivity = 0;
    }

    @Override
    public Component getFailReason() {
        return Component.translatable(RADIATION);
    }

    /** Adds the radiation dose line to the multiblock's screen. */
    public void addDisplay(List<IWidget> widgets, PanelSyncManager syncManager) {
        var dose = new IntSyncValue(this::getRadioactivity);
        syncManager.syncValue("radioactivity", dose);
        widgets.add(Text.dynamic(() -> Component.translatable(DOSE, formatNumbers(dose.getIntValue()))).asWidget());
    }
}
