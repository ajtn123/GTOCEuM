// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Apply the owner's extra output per craft before parallel and output-space checks, including threaded starts. */
@Mixin(value = IRecipeLogicMachine.class, remap = false)
public interface ResearchYieldMixin {
    @ModifyVariable(method = "fullModifyRecipe", at = @At("HEAD"), argsOnly = true)
    private GTRecipe gtoceum$researchYield(GTRecipe recipe) {
        if (recipe.data == null || !recipe.data.contains("gtoceum_core:yield_research")) return recipe;
        var machine = ((IRecipeLogicMachine) this).self();
        if (!(machine.getLevel() instanceof ServerLevel level)) return recipe;
        var team = TeamResearch.team(machine.getOwnerUUID());
        var id = recipe.data.getStringOr("gtoceum_core:yield_research", "");
        if (team == null || !id.equals("magneto_resonatic_circuit_upgrade") ||
                !ResearchNode.require(id).unlocked(TeamResearch.get(level), team)) return recipe;
        var result = recipe.copy();
        var outputs = result.getOutputContents(ItemRecipeCapability.CAP);
        if (outputs.size() == 1) outputs.set(0, outputs.getFirst().copy(ItemRecipeCapability.CAP, ContentModifier.addition(1)));
        return result;
    }
}
