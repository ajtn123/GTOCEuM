// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe;

import cc.aoii.chemistry.reaction.SpecialReaction.Process;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

import static cc.aoii.chemistry.recipe.SpecialRecipe.special;

/** World of Silence replaces Deeper and Darker. Its ore drops resonant quartz, not a GregTech gem. */
public final class ResonariumSeed {
    private ResonariumSeed() {}

    public static void register() {
        BuiltInRegistries.ITEM.getOptional(Identifier.parse("world_of_silence:resonant_quarz")).ifPresent(quartz ->
                special(Process.CRYSTAL_GROWTH, GTORecipeTypes.AUTOCLAVE_RECIPES,
                        CoreRecipes.id("resonarium_seed"), 200, 1048576)
                        .feed(quartz, 16)
                        .feed(TagPrefix.dust, GTMaterials.EchoShard, 16)
                        .feedFluid(GTOMaterials.TranscendingMatter, 1000)
                        .yieldItem(TagPrefix.gem, GTOMaterials.Resonarium)
                        .register(CoreRecipes.output()));
    }
}
