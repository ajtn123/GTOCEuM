// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.chemistry.reaction.Batch;
import cc.aoii.chemistry.reaction.OperatingWindow;
import cc.aoii.chemistry.reaction.ReactionCatalog.Equipment;
import cc.aoii.chemistry.reaction.ReactionCatalog.Plan;
import com.google.gson.JsonObject;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.recipe.CoreChemistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModList;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Record active production on each side of /reload. Only the live recipe manager contributes rows. */
final class RouteAudit {
    private record Context(String revision, String phase, Map<String, String> mods, List<String> materials) {}
    private record Design(String reaction, String method, OperatingWindow window, Map<String, Integer> losses,
                          String parent) {}
    private record Route(SupplyAudit.Requirements recipe, SurvivalReport.Gates gates, List<JsonObject> conditions,
                         String reaction, String direction, boolean steel, boolean towerOnly, boolean waitForOutputs,
                         Design design) {}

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
        for (var plan : CoreChemistry.catalog().plans()) {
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
        var mods = new TreeMap<String, String>();
        for (var mod : ModList.get().getMods()) mods.put(mod.getModId(), mod.getVersion().toString());
        var materials = GTRegistries.MATERIALS.stream().map(m -> m.getResourceLocation().toString()).sorted().toList();
        var context = new Context(System.getProperty("gtoceum.smoke.revision", "unknown"), phase, mods, materials);
        var catalog = designs();
        var report = new SurvivalReport();
        var routes = new TreeMap<String, Route>();
        var level = helper.getLevel();
        for (var holder : level.getServer().getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof GTRecipe gt) || gt.getType() == GTORecipeTypes.DISASSEMBLY_RECIPES.get())
                continue;
            var recipe = SupplyAudit.requirements(gt);
            if (recipe.outputs().isEmpty()) continue;
            String path = path(holder.id().identifier());
            String reaction = gt.data.getStringOr("chemistry_reaction", "");
            var design = catalog.get(path);
            // A same-ID override must not inherit the original's catalog method. GT cuts have no reaction tag.
            if (design != null && !reaction.equals(design.reaction()) &&
                    !(design.parent() != null && path.startsWith("gtceu:distillery/") && reaction.isEmpty())) {
                design = null;
            }
            var conditions = gt.conditions.stream().map(c -> c.serialize(level.registryAccess())).toList();
            routes.put(path, new Route(recipe, report.gates(path, gt), conditions, reaction,
                    gt.data.getStringOr("chemistry_direction", ""), gt.data.getBooleanOr("chemistry_steel", false),
                    gt.data.getBooleanOr("disable_distillery", false),
                    gt.data.getBooleanOr(GTRecipe.WAIT_FOR_OUTPUTS, false), design));
        }
        SupplyAudit.writeReport("routes-" + phase + ".json", Map.of("context", context, "routes", routes));
    }
}
