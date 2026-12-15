// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/InfiniteIntakeHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - The air map of GTOCore's infinite intake hatch on its own. GTOCore filled it while building the gas collector
//   recipes; this reads the loaded gas collector recipes and remakes it when recipes reload.
package dev.gtoceum.core.common.machine.multiblock.generator;

import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.recipe.condition.DimensionCondition;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** The air a machine takes in, by dimension: the fluid the gas collector makes there. */
public final class AirIntake {

    private static @Nullable RecipeMap recipes;
    private static Map<ResourceKey<Level>, Fluid> airs = Map.of();

    private AirIntake() {}

    /** The air of the level's dimension, or null if the gas collector makes none there. */
    public static synchronized @Nullable Fluid air(ServerLevel level) {
        RecipeMap current = level.recipeAccess().recipeMap();
        if (current != recipes) {
            recipes = current;
            airs = read(current);
        }
        return airs.get(level.dimension());
    }

    private static Map<ResourceKey<Level>, Fluid> read(RecipeMap recipeMap) {
        Map<ResourceKey<Level>, Fluid> result = new HashMap<>();
        for (var holder : recipeMap.byType(GTRecipeTypes.GAS_COLLECTOR_RECIPES.get())) {
            var recipe = holder.value();
            for (var condition : recipe.conditions) {
                if (condition instanceof DimensionCondition dimension && !dimension.isReverse()) {
                    var fluids = RecipeHelper.getOutputFluids(recipe);
                    if (!fluids.isEmpty()) result.putIfAbsent(dimension.getDimension(), fluids.getFirst().getFluid());
                    break;
                }
            }
        }
        return result;
    }
}
