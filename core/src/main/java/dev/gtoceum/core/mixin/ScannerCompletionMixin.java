// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.gtoceum.core.api.research.DataCrystal;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.api.research.scanning.CrystalScanner;
import dev.gtoceum.core.api.research.scanning.ProductionSamples;
import dev.gtoceum.core.api.space.PlanetScanner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** GregTech's custom lookup is speculative. Commit discoveries only when the scanner actually delivers its output. */
@Mixin(value = RecipeLogic.class, remap = false)
abstract class ScannerCompletionMixin {
    @WrapOperation(method = "onRecipeFinish", at = @At(value = "INVOKE",
            target = "Lcom/gregtechceu/gtceu/api/machine/trait/recipe/RecipeLogic;handleRecipeIO(Lcom/gregtechceu/gtceu/api/recipe/GTRecipe;Lcom/gregtechceu/gtceu/api/capability/recipe/IO;)Lcom/gregtechceu/gtceu/api/recipe/ActionResult;"))
    private ActionResult gtoceum$finishScan(RecipeLogic logic, GTRecipe recipe, IO io, Operation<ActionResult> original) {
        if (recipe.data != null && recipe.data.get(PlanetScanner.SCAN) instanceof CompoundTag planet &&
                logic.getMachine().getLevel() instanceof ServerLevel server) {
            logic.markLastRecipeDirty();
            var result = original.call(logic, recipe, io);
            if (result.isSuccess()) PlanetScanner.finish(TeamResearch.get(server), planet);
            return result;
        }
        if (recipe.data == null || !(recipe.data.get(CrystalScanner.SCAN) instanceof CompoundTag scan) ||
                !(logic.getMachine().getLevel() instanceof ServerLevel level)) {
            var result = original.call(logic, recipe, io);
            if (result.isSuccess()) ProductionSamples.finish(logic, recipe);
            return result;
        }
        var history = TeamResearch.get(level);
        logic.markLastRecipeDirty();
        var result = original.call(logic, CrystalScanner.output(recipe, scan, history), io);
        if (result.isSuccess()) {
            var team = scan.read("base", DataCrystal.CODEC).orElseThrow().team();
            history.recordScan(team, scan.getStringOr("key", ""), scan.getStringOr("group", ""));
        }
        return result;
    }
}
