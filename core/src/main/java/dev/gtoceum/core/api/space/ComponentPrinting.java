// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at 66e57625.
// Source: src/main/java/com/gtocore/data/recipe/generated/GTOPartsRecipeHandler.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Select the six component shapes by circuit until programmed discs are available.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import dev.gtoceum.core.api.data.material.GTOMaterialFlags;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTORecipeTypes;

import java.util.List;

import static dev.gtoceum.core.api.data.tag.GTOTagPrefix.*;

final class ComponentPrinting {
    private ComponentPrinting() {}

    static void recipes() {
        var shapes = List.of(MOTOR_ENCLOSURE, PUMP_BARREL, PISTON_HOUSING, EMITTER_BASES, SENSOR_CASING,
                FIELD_GENERATOR_CASING);
        for (var material : GTRegistries.MATERIALS) {
            if (!material.hasFlag(GTOMaterialFlags.GENERATE_COMPONENT) || material.getFluid() == null) continue;
            for (int i = 0; i < shapes.size(); i++) {
                var prefix = shapes.get(i).get();
                var output = ChemicalHelper.get(prefix, material);
                if (output.isEmpty()) continue;
                long amount = prefix.getMaterialAmount(material);
                GTORecipeTypes.THREE_DIMENSIONAL_PRINTER_RECIPES.recipeBuilder(
                                CoreRecipes.id(material.getName() + "_" + prefix.name))
                        .circuitMeta(i + 1).inputFluids(material.getFluid((int) (GTValues.L * amount / GTValues.M)))
                        .outputItems(output).duration((int) Math.max(1, material.getMass() * amount / GTValues.M))
                        .EUt(16).cleanroom(CleanroomType.CLEANROOM).save(CoreRecipes.output());
            }
        }
    }
}
