// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/StellarForgeMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern's completed-job counter and containment checks. Electric operation only.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.TierCasingMultiblockMachine;
import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.space.SpaceBody;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import org.jetbrains.annotations.Nullable;

public final class StellarForgeMachine extends TierCasingMultiblockMachine {
    public static final ParamKey MAGIC_MODULE = ParamKey.of("gtoceum_core.multiblock.stellar_forge.magic_module",
            "gtoceum_core.multiblock.stellar_forge.magic_module.desc");

    public StellarForgeMachine(BlockEntityCreationInfo info) {
        super(info, GTORecipeDataKeys.STELLAR_CONTAINMENT_TIER);
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        tier = switch (getCasingTier(GTORecipeDataKeys.STELLAR_CONTAINMENT_TIER)) {
            case 3 -> GTValues.MAX;
            case 2 -> GTValues.OpV;
            default -> GTValues.UXV;
        };
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe recipe) {
        var job = super.doModifyRecipe(recipe);
        // A shorter recipe would make less mana.
        if (job == null || com.gregtechceu.gtceu.api.capability.recipe.ManaRecipeCapability.hasTickMana(job)) return job;
        int shift = getRecipeLogic().getConsecutiveRecipes() > 0 ? 1 : 0;
        if (getLevel() != null && getLevel().dimension().equals(SpaceBody.SOLAR_SURFACE.surface())) shift++;
        if (shift == 0) return job;
        var scaled = job.copy();
        scaled.duration = Math.max(1, job.duration >> shift);
        return scaled;
    }
}
