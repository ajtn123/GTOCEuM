// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/data/machines/GTMachineModify.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern output stacks and live muffler rolls. No Ad Astra ice shard is installed.
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;

public final class MufflerRecovery {
    private MufflerRecovery() {}

    public static ItemStack tinyDust(WorkableMultiblockMachine controller, GTRecipe recipe) {
        var dusts = new ArrayList<ItemStack>();
        for (var stack : RecipeHelper.getOutputItems(recipe)) {
            var material = ChemicalHelper.getMaterialEntry(stack.getItem());
            if (material == null || material.tagPrefix() != TagPrefix.dust.get() || material.material() == null) continue;
            var dust = ChemicalHelper.get(TagPrefix.dustTiny.get(), material.material());
            if (!dust.isEmpty()) dusts.add(dust.copyWithCount(1));
        }
        return dusts.isEmpty() ? ChemicalHelper.get(TagPrefix.dustTiny, GTMaterials.Ash)
                : dusts.get(controller.getLevel().getRandom().nextInt(dusts.size()));
    }

    public static ItemStack drying(WorkableMultiblockMachine machine, GTRecipe recipe) {
        return recipe.recipeType == GTORecipeTypes.VACUUM_DRYING_RECIPES.get()
                ? tinyDust(machine, recipe) : ChemicalHelper.get(TagPrefix.dustTiny, GTMaterials.Salt);
    }

    public static ItemStack first(WorkableMultiblockMachine machine, GTRecipe recipe) {
        var outputs = RecipeHelper.getOutputItems(recipe);
        return outputs.isEmpty() ? ItemStack.EMPTY : outputs.getFirst().copyWithCount(1);
    }
}
