// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import dev.gtoceum.core.api.recipe.CoreRecipes;
import net.minecraft.world.item.ItemStack;

/** Item stacks with the magic mods' own data, for recipes that only load with those mods. */
public final class MagicStacks {
    private MagicStacks() {}

    /** A Faded Nether Star that still lacks this much mana. */
    public static ItemStack fadedNetherStar(int missing) {
        var stack = new ItemStack(CoreRecipes.modItem("masterfulbotany:faded_nether_star"));
        stack.setDamageValue(missing);
        return stack;
    }
}
