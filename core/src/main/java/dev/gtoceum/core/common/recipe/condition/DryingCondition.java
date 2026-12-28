// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe.condition;

import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeCondition;
import com.gregtechceu.gtceu.api.recipe.condition.RecipeConditionType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.common.chemistry.VacuumDryerMachine;
import dev.gtoceum.core.common.data.GTORecipeConditions;
import net.minecraft.network.chat.Component;

/** The former mega-only froth requires a researched tray bank even at sufficient temperature. */
public final class DryingCondition extends RecipeCondition<DryingCondition> {
    public static final MapCodec<DryingCondition> CODEC = RecordCodecBuilder.mapCodec(i ->
            RecipeCondition.isReverse(i).and(Codec.BOOL.fieldOf("tray_bank")
                    .forGetter(DryingCondition::requiresTrays)).apply(i, DryingCondition::new));
    private final boolean trays;

    public DryingCondition() { this(false); }
    public DryingCondition(boolean trays) { this(false, trays); }

    private DryingCondition(boolean reverse, boolean trays) {
        super(reverse);
        this.trays = trays;
    }

    public boolean requiresTrays() { return trays; }

    @Override public DryingCondition createTemplate() { return new DryingCondition(); }
    @Override public RecipeConditionType<DryingCondition> getType() { return GTORecipeConditions.DRYING.value(); }

    @Override
    public Component getTooltips() {
        return Component.translatable(trays ? "gtoceum_core.dryer.trinium" : "gtoceum_core.dryer.required");
    }

    @Override
    protected boolean testCondition(GTRecipe recipe, RecipeLogic logic) {
        return logic.getMachine() instanceof VacuumDryerMachine dryer &&
                (!trays || dryer.equipment().trays() > 0) && dryer.hasVacuum(recipe);
    }
}
