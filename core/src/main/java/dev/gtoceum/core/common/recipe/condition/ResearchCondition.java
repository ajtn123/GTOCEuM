// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe.condition;

import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeCondition;
import com.gregtechceu.gtceu.api.recipe.condition.RecipeConditionType;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTORecipeConditions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;

public final class ResearchCondition extends RecipeCondition<ResearchCondition> {
    public static final MapCodec<ResearchCondition> CODEC = RecordCodecBuilder.mapCodec(i -> RecipeCondition
            .isReverse(i).and(StringRepresentable.fromEnum(ResearchNode::values).fieldOf("node")
                    .forGetter((ResearchCondition c) -> c.node)).apply(i, ResearchCondition::new));

    private final ResearchNode node;

    public ResearchCondition() {
        this(ResearchNode.DataBase);
    }

    public ResearchCondition(ResearchNode node) {
        this(false, node);
    }

    private ResearchCondition(boolean reverse, ResearchNode node) {
        super(reverse);
        this.node = node;
    }

    @Override
    public RecipeConditionType<ResearchCondition> getType() {
        return GTORecipeConditions.RESEARCH.value();
    }

    @Override
    public Component getTooltips() {
        return Component.translatable("gtoceum_core.research." + node.getSerializedName());
    }

    @Override
    protected boolean testCondition(GTRecipe recipe, RecipeLogic logic) {
        var machine = logic.getMachine();
        return machine.getLevel() instanceof ServerLevel level &&
                node.unlocked(TeamResearch.get(level), TeamResearch.team(machine.getOwnerUUID()));
    }

    @Override
    public ResearchCondition createTemplate() {
        return new ResearchCondition();
    }
}
