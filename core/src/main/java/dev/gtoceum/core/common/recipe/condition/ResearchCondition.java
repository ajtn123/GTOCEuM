// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe.condition;

import com.gregtechceu.gtceu.api.capability.IDataAccessHatch;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.screen.RichTooltip;
import com.gregtechceu.gtceu.api.recipe.gui.RecipeUIModifier;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeCondition;
import com.gregtechceu.gtceu.api.recipe.condition.RecipeConditionType;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.ResearchTemplate;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTORecipeConditions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

public final class ResearchCondition extends RecipeCondition<ResearchCondition> {
    public static final MapCodec<ResearchCondition> CODEC = RecordCodecBuilder.mapCodec(i -> RecipeCondition
            .isReverse(i).and(ResearchNode.CODEC.fieldOf("node")
                    .forGetter((ResearchCondition c) -> c.node)).apply(i, ResearchCondition::new));

    private final ResearchNode node;

    public ResearchNode node() {
        return node;
    }

    public ResearchCondition() {
        this(ResearchNode.require("data_base"));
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
        return Component.translatable("gtoceum_core.research.required", node.title());
    }

    @Override
    public RecipeUIModifier modifyUI() {
        return (recipe, widget) -> {
            var tooltip = new RichTooltip();
            for (var parent : node.prerequisites())
                tooltip.addLine(Text.lang("gtoceum_core.tree.parent", parent.title()));
            tooltip.addLine(Text.lang("gtoceum_core.tree.scan", node.scanName()));
            tooltip.addLine(Text.lang("gtoceum_core.tree.work", formatNumbers(node.requiredWork(false)),
                    formatNumbers(node.requiredWork(true))));
            node.requirements().values().forEach((tag, points) -> tooltip.addLine(Text.comp(tag.describe(points))));
            if (ResearchTemplate.requiresTemplate(recipe))
                tooltip.addLine(Text.lang("gtoceum_core.tree.record", ResearchTemplate.carrier(node).getHoverName()));
            tooltip.addLine(Text.lang("gtoceum_core.tree.command", node.getSerializedName()));
            widget.textComponents.child(Text.of(getTooltips()).asWidget().tooltip(tooltip));
        };
    }

    @Override
    protected boolean testCondition(GTRecipe recipe, RecipeLogic logic) {
        var machine = logic.getMachine();
        // GregTech removes the data hatch from the line when research is disabled.
        if (ResearchTemplate.requiresTemplate(recipe)) {
            if (machine instanceof MultiblockControllerMachine controller) {
                for (var part : controller.getParts()) {
                    if (part instanceof IDataAccessHatch hatch && (hatch.isCreative() || hatch.isRecipeAvailable(recipe))) {
                        return true;
                    }
                }
            }
            return false;
        }
        return machine.getLevel() instanceof ServerLevel level &&
                node.unlocked(TeamResearch.get(level), TeamResearch.team(machine.getOwnerUUID()));
    }

    @Override
    public ResearchCondition createTemplate() {
        return new ResearchCondition();
    }
}
