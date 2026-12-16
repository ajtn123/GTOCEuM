// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/data/recipe/gtm/chemistry/ReactorRecipes.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern's builder to generate both reactor sizes and replace matching native IDs.
package dev.gtoceum.core.common.recipe;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import dev.gtoceum.core.api.recipe.CoreRecipes;

public final class GregTechOverrides {
    private GregTechOverrides() {}

    public static void register() {
        // A fluid-only recipe would shadow longer inputs in the large reactor lookup.
        GTRecipeTypes.CHEMICAL_RECIPES.recipeBuilder(CoreRecipes.id("acetic_acid_from_methanol"))
                .circuitMeta(5)
                .inputFluids(GTMaterials.CarbonMonoxide, 1000)
                .inputFluids(GTMaterials.Methanol, 1000)
                .outputFluids(GTMaterials.AceticAcid.getFluid(1000))
                .duration(300).EUt(GTValues.VA[GTValues.LV]).save(CoreRecipes.output());
    }
}
