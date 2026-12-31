// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70.
// Source: src/main/java/com/gtocore/common/recipe/condition/BeamCondition.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Gate GT8 recipes on the live wavelength and combined power of mounted ports.
package dev.gtoceum.core.common.recipe.condition;

import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeCondition;
import com.gregtechceu.gtceu.api.recipe.condition.RecipeConditionType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.common.data.GTORecipeConditions;
import dev.gtoceum.core.common.machine.multiblock.electric.research.LaserComputationTestingPlatformMachine;
import net.minecraft.network.chat.Component;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

public final class BeamCondition extends RecipeCondition<BeamCondition> {
    public static final MapCodec<BeamCondition> CODEC = RecordCodecBuilder.mapCodec(i -> RecipeCondition.isReverse(i)
            .and(i.group(Codec.LONG.fieldOf("intensity").forGetter((BeamCondition c) -> c.intensity),
                    Codec.INT.fieldOf("min_nm").forGetter((BeamCondition c) -> c.min),
                    Codec.INT.fieldOf("max_nm").forGetter((BeamCondition c) -> c.max)))
            .apply(i, BeamCondition::new));
    private final long intensity;
    private final int min;
    private final int max;

    public BeamCondition() { this(64, 749, 751); }
    public BeamCondition(long intensity, int min, int max) { this(false, intensity, min, max); }
    private BeamCondition(boolean reverse, long intensity, int min, int max) {
        super(reverse);
        this.intensity = intensity;
        this.min = Math.min(min, max);
        this.max = Math.max(min, max);
    }

    @Override public RecipeConditionType<BeamCondition> getType() { return GTORecipeConditions.BEAM.value(); }
    @Override public BeamCondition createTemplate() { return new BeamCondition(); }
    @Override public Component getTooltips() {
        return Component.translatable("gtoceum_core.beam.required", formatNumbers(min), formatNumbers(max),
                formatNumbers(intensity));
    }

    @Override
    protected boolean testCondition(GTRecipe recipe, RecipeLogic logic) {
        return logic.getMachine() instanceof LaserComputationTestingPlatformMachine host &&
                host.intensity(min, max) >= intensity;
    }
}
