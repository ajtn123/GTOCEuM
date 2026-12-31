// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/machine/mana/multiblock/ManaEnergyMultiblockMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: GTOCore shows the mana hatches to the recipe as an energy container. Here a recipe modifier replaces the
// recipe's energy with as much mana, so the machine holds no energy that anything else could draw.
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ManaRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.chance.logic.ChanceLogic;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.NoEnergyMultiblockMachine;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** Runs energy recipes on mana, 1 mana for each EU. Overclocking only spends the same mana sooner. */
public final class ManaGreenhouseMachine extends NoEnergyMultiblockMachine {
    public static final RecipeModifier ON_MANA = (machine, recipe) -> {
        if (!(machine instanceof ManaGreenhouseMachine greenhouse)) return ModifierFunction.NULL;
        long energy = recipe.getInputEUt().getTotalEU();
        if (energy <= 0) return ModifierFunction.IDENTITY;
        long rate = ManaHatches.rate(ManaHatches.inputs(greenhouse));
        if (energy > rate) {
            return ModifierFunction.cancel(Component.translatable("gtoceum_core.machine.mana_greenhouse.rate",
                    formatNumbers(energy), formatNumbers(rate)));
        }
        int hatch = greenhouse.getParallelHatch().map(part -> part.getCurrentParallel()).orElse(1);
        int limit = (int) Math.min(hatch, rate / energy);
        int parallels = Math.max(1, ParallelLogic.getParallelAmountWithoutEU(machine, recipe, limit));
        var scaled = ModifierFunction.builder().modifyAllContents(ContentModifier.multiplier(parallels))
                .parallels(parallels).build();
        return original -> {
            var result = scaled.apply(original);
            if (result != null) spend(result, Math.multiplyExact(energy * parallels, (long) original.duration), rate);
            return result;
        };
    };

    public ManaGreenhouseMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    /** Quarters the duration while the hatches can deliver the total in it, rounded up to whole mana each tick. */
    private static void spend(GTRecipe recipe, long total, long rate) {
        while (recipe.duration > 1) {
            int faster = Math.max(1, recipe.duration / 4);
            if (Math.ceilDiv(total, (long) faster) > rate) break;
            recipe.duration = faster;
            recipe.ocLevel++;
        }
        recipe.tickInputs.remove(EURecipeCapability.CAP);
        recipe.tickInputs.put(ManaRecipeCapability.CAP, new ArrayList<>(List.of(new Content(
                Math.ceilDiv(total, (long) recipe.duration), ChanceLogic.getMaxChancedValue(), ChanceLogic.getMaxChancedValue()))));
    }
}
