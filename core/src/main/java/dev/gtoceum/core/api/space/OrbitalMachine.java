// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.machine.trait.RadioactivityTrait;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.machine.multiblock.part.research.SimpleResearchTagPartMachine;
import net.minecraft.server.level.ServerLevel;

public final class OrbitalMachine extends ElectricMultiblockMachine {
    private final RadioactivityTrait radiation;

    public OrbitalMachine(BlockEntityCreationInfo info) {
        super(info, new BiologyLogic(), machine -> 1);
        radiation = attachTrait(new RadioactivityTrait());
    }

    @Override
    public void setActiveRecipeType(int type) {
        if (type != getActiveRecipeType()) getRecipeLogic().markLastRecipeDirty();
        super.setActiveRecipeType(type);
    }

    @Override
    public GTRecipe doModifyRecipe(GTRecipe recipe) {
        return SpaceWorkspaceCondition.orbital(this, super.doModifyRecipe(recipe));
    }

    private static final class BiologyLogic extends RecipeLogic {
        @Override
        public ActionResult handleTickRecipe(GTRecipe recipe) {
            int end = recipe.data.getIntOr(GTORecipeDataKeys.RADIOACTIVITY_END, 0);
            if (end > 0 && getProgress() >= getMaxProgress() - 1 && getMachine() instanceof OrbitalMachine host &&
                    Math.abs(host.radiation.getRadioactivity() - end) > 5) {
                return ActionResult.fail(host.radiation.getFailReason(), null, IO.IN);
            }
            return super.handleTickRecipe(recipe);
        }

        @Override
        public void onRecipeFinish() {
            if (lastRecipe != null && lastRecipe.recipeType == GTORecipeTypes.BIO_RESEARCH_RECIPES.get() &&
                    getMachine() instanceof ElectricMultiblockMachine controller &&
                    getMachine().getLevel() instanceof ServerLevel) {
                SimpleResearchTagPartMachine.collect(controller, ResearchTag.BIOLOGY,
                        lastRecipe.data.getIntOr("biology_points", 0) * (double) Math.max(1, lastRecipe.parallels));
            }
            super.onRecipeFinish();
        }
    }
}
