// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/recipe/condition/GravityCondition.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and written for GregTech Modern 8's recipe conditions, with a codec.
// - A configured gravity part overrides the natural orbit and solar surface rules.
package dev.gtoceum.core.common.recipe.condition;

import dev.gtoceum.core.common.machine.multiblock.part.maintenance.ModularHatchPartMachine;
import dev.gtoceum.core.api.machine.feature.IGravityPartMachine;
import dev.gtoceum.core.api.space.SpaceEnvironment;
import dev.gtoceum.core.common.data.GTORecipeConditions;

import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeCondition;
import com.gregtechceu.gtceu.api.recipe.condition.RecipeConditionType;

import net.minecraft.network.chat.Component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jetbrains.annotations.NotNull;

/**
 * A recipe that needs zero gravity (a gravity part set to 0) or strong gravity (set to 100). The multiblock's first
 * gravity part decides.
 */
public final class GravityCondition extends RecipeCondition<GravityCondition> {

    public static final String ZERO_GRAVITY = "gtoceum_core.condition.zero_gravity";
    public static final String STRONG_GRAVITY = "gtoceum_core.condition.gravity";

    public static final MapCodec<GravityCondition> CODEC = RecordCodecBuilder.mapCodec(instance -> RecipeCondition
            .isReverse(instance).and(Codec.BOOL.fieldOf("zero").forGetter(GravityCondition::isZero))
            .apply(instance, GravityCondition::new));

    private boolean zero;

    public GravityCondition() {}

    public GravityCondition(boolean zero) {
        this.zero = zero;
    }

    public GravityCondition(boolean isReverse, boolean zero) {
        super(isReverse);
        this.zero = zero;
    }

    public boolean isZero() {
        return zero;
    }

    @Override
    public RecipeConditionType<GravityCondition> getType() {
        return GTORecipeConditions.GRAVITY.value();
    }

    @Override
    public Component getTooltips() {
        return Component.translatable(zero ? ZERO_GRAVITY : STRONG_GRAVITY);
    }

    @Override
    protected boolean testCondition(@NotNull GTRecipe recipe, @NotNull RecipeLogic recipeLogic) {
        if (recipeLogic.getMachine() instanceof MultiblockControllerMachine controller) {
            for (var part : controller.getParts()) {
                if (part instanceof ModularHatchPartMachine hatch
                        && !hatch.controlsGravity()) continue;
                if (part instanceof IGravityPartMachine gravity) {
                    return gravity.getCurrentGravity() == (zero ? 0 : 100);
                }
            }
        }
        var level = recipeLogic.getMachine().getLevel();
        return level != null && SpaceEnvironment.satisfiesGravity(level.dimension(), zero);
    }

    @Override
    public GravityCondition createTemplate() {
        return new GravityCondition();
    }
}
