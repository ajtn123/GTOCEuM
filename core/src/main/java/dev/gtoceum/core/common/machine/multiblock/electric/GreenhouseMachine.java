// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/GreenhouseMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Check skylight through Modern's recipe modifier and clamp the progress penalty at zero.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;

public final class GreenhouseMachine extends ElectricMultiblockMachine {
    public GreenhouseMachine(BlockEntityCreationInfo info) { super(info); }

    public int skyLight() {
        var level = getLevel();
        if (level == null) return 0;
        // The 5 by 5 pattern puts the planting bed two blocks behind the controller.
        var center = getBlockPos().relative(getFrontFacing().getOpposite(), 2).above();
        int light = 15;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                light = Math.min(light, level.getBrightness(LightLayer.SKY, center.offset(x, 0, z)));
            }
        }
        return Math.max(0, light - (level.dimension() == Level.OVERWORLD ? level.getSkyDarken() : 0));
    }

    @Override public GTRecipe doModifyRecipe(GTRecipe recipe) {
        return skyLight() == 0 ? null : super.doModifyRecipe(recipe);
    }

    public static int adjustedProgress(int progress, int skyLight) {
        return skyLight == 0 ? 0 : skyLight < 13 ? Math.max(0, progress - 10) : progress;
    }

    @Override public boolean onWorking() {
        if (!super.onWorking()) return false;
        if (getOffsetTimer() % 20 == 0) {
            int light = skyLight();
            var logic = getRecipeLogic();
            if (light < 13) logic.setProgress(adjustedProgress(logic.getProgress(), light));
        }
        return true;
    }
}
