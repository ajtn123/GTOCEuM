// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/electric/DataExportMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Select one template by command and process it with Modern's tiered machine logic.
package dev.gtoceum.core.common.machine.electric;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import dev.gtoceum.core.CoreRegistration;
import dev.gtoceum.core.api.research.ResearchTemplate;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

public final class DataExportMachine extends SimpleTieredMachine {
    public static final GTRecipeTypeEntry RECIPES = CoreRegistration.REGISTRATE
            .recipeType("data_export", GTRecipeTypes.ELECTRIC).setMaxIOSize(1, 1, 0, 0)
            .setEUIO(IO.IN).setXEIVisible(false).register();

    public DataExportMachine(BlockEntityCreationInfo info) {
        super(info, GTValues.IV, new ExportLogic(), tier -> 8000);
    }

    public boolean export(UUID team, GTRecipe target) {
        if (!(getLevel() instanceof ServerLevel level) || team == null || !team.equals(TeamResearch.team(getOwnerUUID())) ||
                !recipeLogic.isIdle() || !isWorkingEnabled()) return false;
        var input = importItems.getStackInSlot(0);
        var output = ResearchTemplate.write(level, team, target, input);
        if (output.isEmpty()) return false;
        var job = RECIPES.recipeBuilder(target.id).inputItems(input.copyWithCount(1)).outputItems(output)
                .duration(600).EUt(GTValues.VA[GTValues.IV]).build();
        if (!recipeLogic.checkMatchedRecipeAvailable(job)) return false;
        recipeLogic.updateTickSubscription();
        return true;
    }

    private static final class ExportLogic extends RecipeLogic {
        @Override
        public boolean supportsRecipeLock() {
            return false;
        }

        @Override
        public void onRecipeFinish() {
            // Each selection authorizes exactly one carrier, even with a stack in the input.
            markLastRecipeDirty();
            super.onRecipeFinish();
        }
    }
}
