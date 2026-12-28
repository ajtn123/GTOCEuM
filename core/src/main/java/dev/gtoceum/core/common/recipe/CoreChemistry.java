// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe;

import cc.aoii.chemistry.recipe.RecipeBook;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.recipe.CoreRecipes;

import static dev.gtoceum.core.common.data.GTORecipeTypes.*;

/** Keep the same reload output, replacement rules and machine layouts as pack-only recipes. */
public final class CoreChemistry {
    private CoreChemistry() {}

    public static RecipeBook book() {
        return new RecipeBook(CoreRecipes.output(), GtoceumCore.ID, machine -> switch (machine) {
            case ARC_GENERATOR -> ARC_GENERATOR_RECIPES;
            case CHEMICAL_VAPOR_DEPOSITION -> CHEMICAL_VAPOR_DEPOSITION_RECIPES;
            case CRYSTALLIZATION -> CRYSTALLIZATION_RECIPES;
            case DEHYDRATOR -> DEHYDRATOR_RECIPES;
            case DESULFURIZER -> DESULFURIZER_RECIPES;
            case DIGESTION_TREATMENT -> DIGESTION_TREATMENT_RECIPES;
            case DISSOLUTION_TREATMENT -> DISSOLUTION_TREATMENT_RECIPES;
            case ELECTROPLATING -> ELECTROPLATING_RECIPES;
            case EVAPORATION -> EVAPORATION_RECIPES;
            case FUEL_CELL_ENERGY_ABSORPTION -> FUEL_CELL_ENERGY_ABSORPTION_RECIPES;
            case FUEL_CELL_ENERGY_RELEASE -> FUEL_CELL_ENERGY_RELEASE_RECIPES;
            case FUEL_REFINING -> FUEL_REFINING_RECIPES;
            case GAS_COMPRESSOR -> GAS_COMPRESSOR_RECIPES;
            case HEAT_EXCHANGER -> HEAT_EXCHANGER_RECIPES;
            case LIQUEFACTION_FURNACE -> LIQUEFACTION_FURNACE_RECIPES;
            case PETROCHEMICAL_PLANT -> PETROCHEMICAL_PLANT_RECIPES;
            case POLYMERIZATION_REACTOR -> POLYMERIZATION_REACTOR_RECIPES;
            case RARE_EARTH_CENTRIFUGAL -> RARE_EARTH_CENTRIFUGAL_RECIPES;
            case REACTION_FURNACE -> REACTION_FURNACE_RECIPES;
            case STEAM_CRACKING -> STEAM_CRACKING_RECIPES;
            case WATER_PURIFICATION_PLANT -> WATER_PURIFICATION_PLANT_RECIPES;
            case WOOD_DISTILLATION -> WOOD_DISTILLATION_RECIPES;
        });
    }
}
