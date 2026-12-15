// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/space/DysonSphereLaunchSiloMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Credit completed launches through Modern recipe logic. Use the baseline flight duration.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import net.minecraft.server.level.ServerLevel;

public final class DysonSilo extends ElectricMultiblockMachine {
    public DysonSilo(BlockEntityCreationInfo info) { super(info, new LaunchLogic(), machine -> 1); }

    @Override
    public boolean beforeWorking(GTRecipe recipe) {
        if (!(getLevel() instanceof ServerLevel level)) return false;
        var body = SpaceBody.of(level.dimension());
        return body != null && level.dimension() == body.surface() &&
                DysonSphere.get(level).state(level).launches() < DysonSphere.LIMIT && super.beforeWorking(recipe);
    }

    private static final class LaunchLogic extends RecipeLogic {
        @Override
        public void onRecipeFinish() {
            if (lastRecipe != null && getMachine().getLevel() instanceof ServerLevel level) {
                var data = DysonSphere.get(level);
                data.update(level, data.state(level).launch(Math.max(1, lastRecipe.parallels)));
            }
            markLastRecipeDirty();
            super.onRecipeFinish();
        }
    }
}
