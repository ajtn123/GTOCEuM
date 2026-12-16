// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import net.minecraft.network.chat.Component;

/**
 * GTOCore's optional structure modules: parts a player may build onto a multiblock to unlock recipe types, raise caps
 * or add hatches. Each controller retains its own latest successful match.
 */
public final class StructureModules {

    public static final String MODULE_REQUIRED = "gtoceum_core.issue.module_required.desc";

    private StructureModules() {}

    /** Upstream module constants and ported controllers share one translation namespace. */
    static String moduleKey(String key) {
        return key.startsWith("gtocore.") ? "gtoceum_core." + key.substring("gtocore.".length()) : key;
    }

    public static boolean has(MultiblockControllerMachine machine, String moduleNameKey) {
        return machine.isFormed() && OptionalPattern.active(machine.getDefaultPatternState()).contains(moduleKey(moduleNameKey));
    }

    /** Records that the recipe needs the module, named by its language key, as the machine's recipe failure. */
    public static void recordMissing(MultiblockControllerMachine machine, GTRecipe recipe, String moduleNameKey) {
        RecipeLogic.putFailureReason(machine, recipe,
                Component.translatable(MODULE_REQUIRED, Component.translatable(moduleKey(moduleNameKey))));
    }
}
