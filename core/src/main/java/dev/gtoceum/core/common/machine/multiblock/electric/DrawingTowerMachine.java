// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/DrawingTowerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Apply height and heat bonuses through Modern modifiers and consume one spool at job start.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine;
import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.pattern.Structure;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.machine.multiblock.part.SpoolHatchPartMachine;
import org.jetbrains.annotations.Nullable;

public final class DrawingTowerMachine extends CoilMultiblockMachine {
    public static final ParamKey LAYERS = ParamKey.of("gtocore.multiblock.drawing_tower.layers",
            "gtocore.multiblock.drawing_tower.layers.desc");
    private int height;
    private SpoolHatchPartMachine spool;

    public DrawingTowerMachine(BlockEntityCreationInfo info) {
        super(info);
        checkTemperature(false);
    }

    @Override public void formStructure(String name) {
        super.formStructure(name);
        if (!isFormed()) return;
        height = Structure.towerLayers(this);
        spool = getParts().stream().filter(SpoolHatchPartMachine.class::isInstance)
                .map(SpoolHatchPartMachine.class::cast).findFirst().orElse(null);
    }

    @Override public void invalidateStructure(String name) {
        spool = null;
        height = 0;
        super.invalidateStructure(name);
    }

    @Override public long getParallelLimit() {
        return getTemperature() <= 10000 ? 1 : Math.max(1, Math.round(Math.log(getTemperature() - 9600) / Math.log(1.08) - 84));
    }

    private boolean matches(GTRecipe recipe) {
        int required = recipe.data.getIntOr(GTORecipeDataKeys.SPOOL, 0);
        return spool != null && required > 0 && SpoolHatchPartMachine.tier(spool.getInventory().storage.getStackInSlot(0)) == required;
    }

    @Override public @Nullable GTRecipe doModifyRecipe(GTRecipe recipe) {
        if (!matches(recipe)) return null;
        double scale = Math.max(0.00001, 2 / Math.pow(1.2, height / 8.0 * ((getTemperature() - 5000) / 900.0)));
        var copy = recipe.copy();
        copy.duration = Math.max(1, (int) (copy.duration * scale));
        return super.doModifyRecipe(copy);
    }

    @Override public boolean beforeWorking(GTRecipe recipe) {
        if (recipe == null || !matches(recipe) || !super.beforeWorking(recipe)) return false;
        return spool.getInventory().storage.extractItem(0, 1, false).getCount() == 1;
    }
}
