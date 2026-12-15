// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/steam/BaseSteamMultiblockMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and written against GregTech Modern 8's steam multiblock, which keeps
//   its own steam handling and display.
// - GTOCore's recipe handling becomes a recipe modifier: recipes up to the machine's voltage run in parallel up to
//   its limit, with the duration multiplier of GTOCore's rules.
// - Left out until the large steam hatches are ported: their steam types, conversion rates and overclocking.
package dev.gtoceum.core.common.machine.multiblock.steam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import com.gregtechceu.gtceu.common.machine.multiblock.steam.SteamParallelMultiblockMachine;

import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;

public class BaseSteamMultiblockMachine extends SteamParallelMultiblockMachine implements IOwnRecipeModifier {

    private final long eut;
    private final double durationMultiplier;

    public BaseSteamMultiblockMachine(BlockEntityCreationInfo info, int maxParallels, int eut,
                                      double durationMultiplier) {
        super(info, maxParallels);
        this.eut = eut;
        this.durationMultiplier = durationMultiplier;
    }

    BaseSteamMultiblockMachine(BlockEntityCreationInfo info, int maxParallels, double durationMultiplier) {
        this(info, maxParallels, 32, durationMultiplier);
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        if (recipe.getInputEUt().getTotalEU() > eut) return ModifierFunction.NULL;
        int parallels = ParallelLogic.getParallelAmount(this, recipe, getMaxParallels());
        return ModifierFunction.builder()
                .modifyAllContents(ContentModifier.multiplier(parallels))
                .eutMultiplier(parallels)
                .durationMultiplier(durationMultiplier)
                .parallels(parallels)
                .build();
    }
}
