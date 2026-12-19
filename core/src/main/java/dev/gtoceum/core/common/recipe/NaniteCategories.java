// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/integration/emi/NanitesIntegratedProcessingEmiCategory.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use GregTech recipe categories for JEI and scope the catalysts by module without splitting machine recipe types.
package dev.gtoceum.core.common.recipe;

import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.recipe.category.GTRecipeCategory;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.data.machines.MultiBlockC;
import net.minecraft.core.Holder;

import java.util.List;

import static dev.gtoceum.core.CoreRegistration.REGISTRATE;
import static dev.gtoceum.core.common.data.GTORecipeTypes.NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES;

public final class NaniteCategories {
    private static final List<Holder<GTRecipeCategory>> CATEGORIES = List.of(
            REGISTRATE.recipeCategory("nanite_ore_extraction", NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES),
            REGISTRATE.recipeCategory("nanite_bioengineering", NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES),
            REGISTRATE.recipeCategory("nanite_polymer_twisting", NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES),
            REGISTRATE.recipeCategory("nanite_magica", NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES));

    private NaniteCategories() {}

    public static void init() {}

    public static GTRecipeCategory forModule(int module) {
        return CATEGORIES.get(module - 1).value();
    }

    public static List<MachineEntry<MultiblockMachineDefinition>> modules() {
        return List.of(MultiBlockC.ORE_EXTRACTION_MODULE, MultiBlockC.BIOENGINEERING_MODULE,
                MultiBlockC.POLYMER_TWISTING_MODULE, MultiBlockC.MAGICA_MODULE);
    }

    static void setup() {
        var modules = modules();
        for (int i = 0; i < modules.size(); i++) {
            var entry = modules.get(i);
            CATEGORIES.get(i).value().setCatalystFilter(
                    machine -> machine == entry.get() || machine == MultiBlockC.NANITES_INTEGRATED_PROCESSING_CENTER.get());
        }
        // The module selector is only present after the recipe has collected all its data.
        var base = NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.get().getRecipeBuilder();
        var previous = base.onSave;
        base.onSave((recipe, output) -> {
            if (previous != null) previous.accept(recipe, output);
            int module = recipe.data.getIntOr(GTORecipeDataKeys.MODULE, 0);
            if (module >= 1 && module <= CATEGORIES.size()) recipe.category(forModule(module));
        });
    }
}
