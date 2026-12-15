// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.google.gson.JsonObject;
import com.gregtechceu.gtceu.common.data.GTMaterialBlocks;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.recipe.condition.DimensionCondition;
import com.mojang.serialization.JsonOps;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import java.util.UUID;

public final class SpaceProgressionTest {
    public static void check(GameTestHelper helper) {
        var recipes = helper.getLevel().recipeAccess().recipeMap();
        var mods = ModList.get();
        boolean stellaris = mods.isLoaded("stellaris");
        boolean far = mods.isLoaded("stellaris_far_orbits");
        helper.assertTrue(SpaceBody.EARTH.installed() == stellaris && SpaceBody.IO.installed() == far,
                "Installed planet records must match the staged mods");
        helper.assertTrue(SpaceBody.of(Level.OVERWORLD) == SpaceBody.EARTH &&
                SpaceBody.galaxyOf(SpaceBody.GLACIO.orbit()) == SpaceBody.Galaxy.PROXIMA_CENTAURI &&
                SpaceBody.galaxyOf(SpaceBody.BARNARDA_C.surface()) == SpaceBody.Galaxy.BARNARDA &&
                SpaceBody.solarPower(SpaceBody.GLACIO.orbit()).orElseThrow() == 256 &&
                SpaceBody.SATURN_RING.orbit() == null, "Planet and orbit metadata must remain distinct");
        helper.assertTrue(SpaceEnvironment.satisfiesGravity(SpaceBody.EARTH.orbit(), true) &&
                SpaceEnvironment.satisfiesGravity(SpaceBody.SOLAR_SURFACE.surface(), false) &&
                !SpaceEnvironment.satisfiesGravity(SpaceBody.MOON.surface(), true) &&
                !SpaceEnvironment.vacuum(helper.getLevel(), helper.absolutePos(net.minecraft.core.BlockPos.ZERO)),
                "GTO gravity applies to orbits and the solar surface only");
        for (var body : SpaceBody.values()) {
            helper.assertTrue(SpaceBody.of(body.surface()) == body && (body.orbit() == null ||
                    SpaceBody.of(body.orbit()) == body), "Dimension lookup failed for " + body);
            if (body.installed()) {
                helper.assertTrue(SpaceEnvironment.gravity(body.surface()).isPresent(), "Missing live planet " + body);
                if (body.orbit() != null) helper.assertTrue(SpaceEnvironment.gravity(body.orbit()).isPresent(),
                        "Missing live orbit " + body);
            }
            var prefix = PlanetaryOres.prefix(body);
            var ores = PlanetaryMaterials.forBody(body);
            helper.assertTrue((prefix != null) == (body.installed() && !ores.isEmpty()), "Unexpected prefix for " + body);
            if (prefix == null) continue;
            var stone = TagPrefix.ORES.get(prefix).stoneType().get();
            helper.assertTrue(!stone.isAir() && BuiltInRegistries.BLOCK.getKey(stone.getBlock())
                    .equals(body.surface().identifier().withSuffix("_stone")), "Wrong stone for " + body);
            for (var ore : ores) {
                helper.assertTrue(GTMaterialBlocks.MATERIAL_BLOCKS.contains(prefix, ore.get()),
                        "Missing " + body + " " + ore.getId());
            }
            helper.assertTrue(prefix.isIgnored(GTMaterials.Neutronium.get()), "Foreign ores must be excluded from " + body);
        }
        var deposits = helper.getLevel().registryAccess().lookupOrThrow(GTRegistries.Keys.BEDROCK_FLUID);
        var planetary = deposits.listElements().filter(entry ->
                entry.key().identifier().getNamespace().equals("gtoceum_core")).toList();
        int expected = (stellaris ? 2 : 0) + (SpaceBody.MARS.installed() ? 1 : 0) + (far ? 17 : 0);
        helper.assertTrue(planetary.size() == expected, "Expected " + expected + " planetary deposits, got " + planetary.size());
        for (var entry : planetary) {
            var deposit = entry.value();
            var dimension = deposit.dimensionFilter.iterator().next();
            var body = SpaceBody.of(dimension);
            helper.assertTrue(body != null && body.installed() && body.surface() == dimension &&
                    deposit.dimensionFilter.size() == 1 && deposit.getMinimumYield() > 0 &&
                    deposit.getMaximumYield() >= deposit.getMinimumYield() && deposit.getWeight() > 0,
                    "Invalid deposit " + entry.key());
        }
        if (stellaris) helper.assertTrue(planetary.stream().anyMatch(entry ->
                entry.value().dimensionFilter.contains(SpaceBody.MOON.surface()) &&
                entry.value().getStoredFluid() == GTMaterials.Helium3.getFluid() &&
                entry.value().getMaximumYield() == 180), "Moon must supply helium-3");
        var gas = recipes.byType(GTORecipeTypes.SPACE_GAS_COLLECTOR_RECIPES.get());
        if (far) {
            var circuits = SpaceResources.orbitalGases(recipes, SpaceBody.IO).stream().map(SpaceResources::circuit).toList();
            helper.assertTrue(circuits.equals(java.util.List.of(8, 9)), "Io gas circuits " + circuits);
            helper.assertTrue(SpaceEnvironment.gravity(SpaceBody.IO.surface()).orElseThrow() == 1.8,
                    "Io gravity must come from Far Orbits");
        }
        helper.assertTrue(gas.size() == (stellaris ? 6 : 0) + (far ? 7 : 0), "Orbital gas recipes " + gas.size());
        for (var holder : gas) {
            var recipe = holder.value();
            helper.assertTrue(recipe.conditions.stream().anyMatch(c -> c instanceof DimensionCondition dim &&
                    SpaceBody.isOrbit(dim.getDimension())) && RecipeHelper.getOutputFluids(recipe).getFirst().getAmount() == 256000,
                    "Wrong orbital gas condition or amount for " + recipe.id);
        }
        var debris = recipes.byType(GTORecipeTypes.SPACE_DEBRIS_COLLECTION_RECIPES.get());
        helper.assertTrue(debris.size() == 18, "Expected three galaxies and six drones, got " + debris.size());
        for (var galaxy : SpaceBody.Galaxy.values()) {
            int count = SpaceResources.debris(recipes, galaxy).size();
            helper.assertTrue(count == (galaxy == SpaceBody.Galaxy.NONE ? 0 : 6), "Wrong debris recipes for " + galaxy);
        }
        var team = UUID.randomUUID();
        var data = TeamResearch.CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();
        helper.assertTrue(PlanetDiscovery.unlock(data, team, SpaceBody.IO) &&
                !PlanetDiscovery.unlock(data, team, SpaceBody.IO), "Discovery must be idempotent");
        var saved = TeamResearch.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        var restored = TeamResearch.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(PlanetDiscovery.unlocked(restored, team, SpaceBody.of(SpaceBody.IO.orbit())) &&
                !PlanetDiscovery.unlocked(restored, UUID.randomUUID(), SpaceBody.IO), "Discovery must stay with the team");
        helper.succeed();
    }
}
