// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.chemistry.reaction.Batch;
import cc.aoii.chemistry.reaction.OperatingWindow;
import cc.aoii.chemistry.reaction.ReactionCatalog.Equipment;
import cc.aoii.chemistry.reaction.ReactionCatalog.Plan;
import cc.aoii.chemistry.recipe.ReactionRecipes;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.recipe.CoreChemistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;

import java.util.Map;
import java.util.TreeMap;

/** Record active production on each side of /reload. Only the live recipe manager contributes rows. */
final class RouteAudit {
    private record Design(String reaction, String method, OperatingWindow window, Map<String, Integer> losses,
                          String parent) {}

    private static String path(Identifier id) {
        return id.getNamespace().equals(GtoceumCore.ID) ? id.getPath() : id.toString();
    }

    // Losses use one catalog batch, including the uncollected fractions of a full tower charge.
    private static Design design(Plan plan, Batch batch, String parent) {
        var losses = new TreeMap<String, Integer>();
        batch.losses().forEach((species, quantity) -> losses.put(species.form() + "/" + species.id(), quantity));
        var route = plan.route();
        return new Design(plan.reaction(), plan.method().name(),
                route.window() == null ? route.conditions().chamber() : route.window(), losses, parent);
    }

    private static Map<String, Design> designs() {
        var result = new TreeMap<String, Design>();
        for (var plan : ReactionRecipes.plans(CoreChemistry.catalog())) {
            var route = plan.route();
            String parent = path(ChemistryCatalogTest.key(plan, route.equipment()));
            result.put(parent, design(plan, plan.batch(), null));
            if (route.equipment() == Equipment.REACTOR) {
                result.put(path(ChemistryCatalogTest.key(plan, Equipment.LARGE_REACTOR)), design(plan, plan.batch(), parent));
            }
            for (var cut : plan.distilleryCuts()) {
                var fluid = BuiltInRegistries.FLUID.getKey(ChemistryCatalogTest.fluid(cut.fluid()).getFluid());
                var id = ChemistryCatalogTest.type(Equipment.DISTILLERY).get().id
                        .withSuffix("/" + route.path() + "_to_" + fluid.getPath());
                result.put(path(id), design(plan, cut.batch(), parent));
            }
        }
        return result;
    }

    static void write(GameTestHelper helper, String phase) {
        var catalog = designs();
        var report = new SurvivalReport();
        var level = helper.getLevel();
        var routes = new RouteExport<Design>(level.registryAccess());
        for (var holder : level.getServer().getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof GTRecipe gt) || gt.getType() == GTORecipeTypes.DISASSEMBLY_RECIPES.get())
                continue;
            var recipe = SupplyAudit.requirements(gt);
            String path = path(holder.id().identifier());
            String reaction = gt.data.getStringOr("chemistry_reaction", "");
            var design = catalog.get(path);
            // A same-ID override must not inherit the original's catalog method. GT cuts have no reaction tag.
            if (design != null && !reaction.equals(design.reaction()) &&
                    !(design.parent() != null && path.startsWith("gtceu:distillery/") && reaction.isEmpty())) {
                design = null;
            }
            routes.add(path, gt, recipe, recipe.outputs().isEmpty() ? null : report.gates(path, gt), design);
        }
        routes.write(phase);
    }
}
