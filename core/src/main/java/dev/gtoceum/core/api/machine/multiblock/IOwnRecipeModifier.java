// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;

/**
 * A machine that modifies its recipes itself, in place of the modifiers its definition lists. GTOLib's machines did
 * this by overriding how they found a recipe; the core's builder ({@code MultiblockBuilder}) asks the machine first.
 */
public interface IOwnRecipeModifier {

    ModifierFunction getOwnModifier(GTRecipe recipe);
}
