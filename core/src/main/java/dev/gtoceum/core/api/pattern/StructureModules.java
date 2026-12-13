// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.network.chat.Component;

/**
 * GTOCore's optional structure modules: parts a player may build onto a multiblock to unlock recipe types, raise caps
 * or add hatches. They are not ported yet, so no machine has one; the machines behave as GTOCore's do without them.
 */
public final class StructureModules {

    public static final String MODULE_REQUIRED = "gtoceum_core.issue.module_required.desc";

    private StructureModules() {}

    /** Whether the machine's formed structure has the module. No module is ported yet, so this is always false. */
    public static boolean has(MultiblockControllerMachine machine, String moduleNameKey) {
        return false;
    }

    /** Records that the recipe needs the module, named by its language key, as the machine's recipe failure. */
    public static void recordMissing(MultiblockControllerMachine machine, GTRecipe recipe, String moduleNameKey) {
        RecipeLogic.putFailureReason(machine, recipe,
                Component.translatable(MODULE_REQUIRED, Component.translatable(moduleNameKey)));
    }
}
