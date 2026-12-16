// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/data/recipe/classified/RarityForge.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Preserve the original circuit numbers. Use Apotheosis gem components and minimum purities.
package dev.gtoceum.core.api.recipe;

import com.gregtechceu.gtceu.api.GTValues;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import net.minecraft.world.item.ItemStack;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import net.minecraft.resources.Identifier;

public final class GemUpgrades {
    private GemUpgrades() {}

    /** Loaded only in packs with Apotheosis. */
    public static void register(String[] gems) {
        var materials = new String[] {"mysterious_scrap_metal", "timeworn_fabric", "luminous_crystal_shard",
                "arcane_sands", "godforged_pearl"};
        for (int slot = 0; slot < gems.length; slot++) {
            // GregTech loads recipes before Placebo populates the registry. Bind the holder by ID on every reload.
            var gem = GemRegistry.INSTANCE.holder(Identifier.fromNamespaceAndPath("apotheosis", gems[slot]));
            var base = new ItemStack(Apoth.Items.GEM);
            base.set(Apoth.Components.GEM, gem);
            // Mirrors data/apotheosis/apotheosis/gems in the pinned pack. GameTests check the live floors.
            var minimum = switch (gems[slot]) {
                case "the_end/endersurge" -> Purity.FLAWLESS;
                case "the_end/mageslayer" -> Purity.NORMAL;
                case "the_nether/inferno", "the_nether/blood_lord", "overworld/earth", "overworld/royalty" -> Purity.FLAWED;
                default -> Purity.CRACKED;
            };
            for (int i = minimum.ordinal(); i < materials.length; i++) {
                var grade = Purity.values()[i];
                var input = base.copyWithCount(2);
                input.set(Apoth.Components.PURITY, grade);
                var output = base.copy();
                output.set(Apoth.Components.PURITY, grade.next());
                GTORecipeTypes.RARITY_FORGE_RECIPES.recipeBuilder(
                                CoreRecipes.id("merge_gem_" + gems[slot].replace('/', '_') + "_" + i))
                        .inputItems(input)
                        .inputItems(CoreRecipes.optionalItem("apotheosis:gem_dust"), i * 2 + 1)
                        .inputItems(CoreRecipes.optionalItem("apotheosis:" + materials[i]), 3)
                        .outputItems(output)
                        .circuitMeta(slot + 1).EUt(GTValues.VA[i + 3]).duration(200).save(CoreRecipes.output());
            }
        }
    }
}
