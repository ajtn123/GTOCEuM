// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at d34d1408:
// src/main/java/com/gtocore/common/recipe/condition/GalaxyCondition.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Resolve both surfaces and orbits through core and serialize the galaxy with Modern's condition codec.
package dev.gtoceum.core.common.recipe.condition;

import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeCondition;
import com.gregtechceu.gtceu.api.recipe.condition.RecipeConditionType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.api.space.SpaceBody;
import dev.gtoceum.core.api.space.SpaceBody.Galaxy;
import dev.gtoceum.core.common.data.GTORecipeConditions;
import net.minecraft.network.chat.Component;

import java.util.Locale;

public final class GalaxyCondition extends RecipeCondition<GalaxyCondition> {
    public static final MapCodec<GalaxyCondition> CODEC = RecordCodecBuilder.mapCodec(i -> RecipeCondition
            .isReverse(i).and(Codec.STRING.xmap(Galaxy::valueOf, Galaxy::name).fieldOf("galaxy")
                    .forGetter(GalaxyCondition::galaxy)).apply(i, GalaxyCondition::new));

    private final Galaxy galaxy;

    public GalaxyCondition() { this(Galaxy.NONE); }
    public GalaxyCondition(Galaxy galaxy) { this(false, galaxy); }
    public GalaxyCondition(boolean reverse, Galaxy galaxy) {
        super(reverse);
        this.galaxy = galaxy;
    }

    public Galaxy galaxy() { return galaxy; }

    @Override
    public RecipeConditionType<GalaxyCondition> getType() { return GTORecipeConditions.GALAXY.value(); }

    @Override
    public Component getTooltips() {
        return Component.translatable("gtoceum_core.condition.galaxy", Component.translatable(
                "gtoceum_core.galaxy." + galaxy.name().toLowerCase(Locale.ROOT)));
    }

    @Override
    protected boolean testCondition(GTRecipe recipe, RecipeLogic logic) {
        var level = logic.getMachine().getLevel();
        return level != null && SpaceBody.galaxyOf(level.dimension()) == galaxy;
    }

    @Override
    public GalaxyCondition createTemplate() { return new GalaxyCondition(); }
}
