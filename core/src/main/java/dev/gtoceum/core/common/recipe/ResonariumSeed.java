// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe;

import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** World of Silence replaces Deeper and Darker. Its ore drops resonant quartz, not a GregTech gem. */
public final class ResonariumSeed {
    private ResonariumSeed() {}

    public static void register() {
        BuiltInRegistries.ITEM.getOptional(Identifier.parse("world_of_silence:resonant_quarz")).ifPresent(quartz ->
                GTORecipeTypes.AUTOCLAVE_RECIPES.recipeBuilder(CoreRecipes.id("resonarium_seed"))
                        .inputItems(quartz, 16)
                        .inputItems(TagPrefix.dust, GTMaterials.EchoShard, 16)
                        .inputFluids(GTOMaterials.TranscendingMatter, 1000)
                        .outputItems(TagPrefix.gem, GTOMaterials.Resonarium)
                        .EUt(1048576).duration(200).save(CoreRecipes.output()));
    }
}
