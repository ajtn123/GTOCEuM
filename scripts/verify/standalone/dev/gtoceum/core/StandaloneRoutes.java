// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.addon.ChemistryProvider;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.data.TransformerMaterials;
import com.gregtechceu.gtceu.gametest.framework.GameTest;
import com.gregtechceu.gtceu.gametest.framework.GameTestHolder;
import com.gregtechceu.gtceu.gametest.framework.PrefixGameTestTemplate;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;

import java.util.List;
import java.util.Map;

/** Loaded in GT's test source set, with no compile-time dependency on either addon. */
@PrefixGameTestTemplate(false)
@GameTestHolder(GTCEu.MOD_ID)
public final class StandaloneRoutes {
    @GameTest(template = "empty_5x5", timeoutTicks = 2400)
    public static void reload(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        export(helper, "before");
        var reload = server.reloadResources(server.getPackRepository().getSelectedIds());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(reload.isDone(), "Still reloading GT recipes"))
                .thenExecute(() -> {
                    reload.join();
                    export(helper, "after");
                }).thenSucceed();
    }

    private static void export(GameTestHelper helper, String phase) {
        var mods = ModList.get();
        boolean chemistry = Boolean.getBoolean("gtoceum.smoke.chemistry");
        helper.assertTrue(!mods.isLoaded("gtoceum_core") && !mods.isLoaded("gregtech_mineralogy")
                        && mods.isLoaded("gregtech_chemistry") == chemistry,
                "Wrong standalone installation");
        helper.assertTrue((ChemistryProvider.find() != null) == chemistry, "Incorrect base chemistry owner");
        var level = helper.getLevel();
        var routes = new RouteExport<Void>(level.registryAccess());
        for (var holder : level.getServer().getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof GTRecipe gt)) continue;
            var id = holder.id().identifier();
            if (id.getPath().endsWith("/soda_ash_from_bicarbonate") || id.getPath().endsWith("/calcite_from_quicklime")) {
                var found = gt.getType().db().find(Map.of(
                        ItemRecipeCapability.CAP, List.copyOf(RecipeHelper.getInputItems(gt)),
                        FluidRecipeCapability.CAP, List.copyOf(RecipeHelper.getInputFluids(gt))),
                        candidate -> id.equals(candidate.id));
                helper.assertTrue(found != null && gt.getType().getRecipesInCategory(gt.recipeCategory).contains(gt),
                        "Missing machine lookup or viewer category for " + id);
            }
            var recipe = RouteExport.requirements(gt, RouteExport::item, c -> c.getClass().getSimpleName());
            int heat = gt.data.getIntOr("ebf_temp", 0);
            var gates = new RouteExport.Gates(RouteExport.selector(gt), heat > 0 ? heat : null, null);
            routes.add(id.toString(), gt, recipe, gates, null);
        }
        routes.write(phase);
        TransformerMaterials.check(helper);
    }
}
