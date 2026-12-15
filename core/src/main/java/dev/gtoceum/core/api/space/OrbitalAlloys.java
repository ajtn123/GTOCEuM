// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/mixin/gtm/recipe/AlloyBlastRecipeProducerMixin.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the GregTech producer directly for missing terrestrial and orbital alloy routes.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.BlastProperty;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.data.recipe.misc.alloyblast.AlloyBlastRecipeProducer;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;

final class OrbitalAlloys extends AlloyBlastRecipeProducer {
    static void register() {
        var producer = new OrbitalAlloys();
        for (var entry : java.util.List.of(GTOMaterials.SuperheavyLAlloy, GTOMaterials.SuperheavyHAlloy,
                GTOMaterials.AbyssalAlloy)) {
            var material = entry.get();
            producer.produce(material, material.getPropertyOrThrow(PropertyKey.BLAST), CoreRecipes.output());
        }
    }

    @Override protected GTRecipeBuilder createBuilder(BlastProperty property, Material material) {
        int duration = super.createBuilder(property, material).duration;
        boolean orbital = material != GTOMaterials.AbyssalAlloy.get();
        int voltage = property.getEUtOverride();
        var type = orbital ? GTORecipeTypes.SPACE_SMELTING_RECIPES : GTORecipeTypes.ALLOY_BLAST_RECIPES;
        return type.recipeBuilder(CoreRecipes.id(material.getName()))
                .duration(orbital ? Math.max(1, duration / 4) : duration).EUt(voltage < 0 ? GTValues.VA[GTValues.MV] : voltage)
                .blastFurnaceTemp(property.getBlastTemperature());
    }
}
