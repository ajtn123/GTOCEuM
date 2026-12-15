// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.exodusstudio.stellaris.common.data.Planet;
import org.exodusstudio.stellaris.common.data.PlanetsData;
import org.exodusstudio.stellaris.common.entities.vehicles.RocketEntity;
import org.exodusstudio.stellaris.common.modules.Modules;
import org.exodusstudio.stellaris.common.modules.rocket.RocketModule;
import org.exodusstudio.stellaris.common.modules.rocket.RocketModules;
import org.exodusstudio.stellaris.common.utils.TeleportUtil;

import java.util.List;
import java.util.UUID;

final class SpaceTravelTest {
    static void flight(ServerLevel earth, ServerLevel moon) {
        var player = FakePlayerFactory.get(earth, new GameProfile(UUID.randomUUID(), "Space-Pilot"));
        var rocket = new RocketEntity(BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("stellaris:rocket")), earth);
        rocket.setRocketModules(new RocketModules(List.of(SpaceTravel.drive(1))));
        TeleportUtil.teleportRocketToPlanet(player, moon, rocket, BlockPos.ZERO, false);
        if (rocket.isRemoved()) throw new IllegalStateException("Undiscovered Moon accepted");
        rocket.getEntityData().set(RocketEntity.HAS_AUTOPILOT_DESTINATION, true);
        TeleportUtil.teleportRocketToPlanet(null, moon, rocket, BlockPos.ZERO, true);
        if (rocket.isRemoved() || rocket.getEntityData().get(RocketEntity.HAS_AUTOPILOT_DESTINATION)) {
            throw new IllegalStateException("Uncrewed autopilot bypassed discovery");
        }
        PlanetDiscovery.unlock(TeamResearch.get(earth), TeamResearch.team(player.getUUID()), SpaceBody.MOON);
        rocket.setRocketModules(new RocketModules(List.of()));
        TeleportUtil.teleportRocketToPlanet(player, moon, rocket, BlockPos.ZERO, false);
        if (rocket.isRemoved()) throw new IllegalStateException("Missing drive accepted");
        rocket.setRocketModules(new RocketModules(List.of(SpaceTravel.drive(1))));
        TeleportUtil.teleportRocketToPlanet(player, moon, rocket, BlockPos.ZERO, false);
        if (!rocket.isRemoved() || player.level() != moon) throw new IllegalStateException("Valid lunar flight failed");
        GtoceumCore.LOGGER.info("Space flight passed");
    }

    static void check(GameTestHelper helper) {
        var pos = new BlockPos(10, 2, 10);
        helper.setBlock(pos, GTMachines.SCANNER[GTValues.HV].get().getBlock());
        helper.runAfterDelay(2, () -> checkScanner(helper, pos));
    }

    private static void checkScanner(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Space-Test"));
        var scanner = (SimpleTieredMachine) MetaMachine.getMachine(level, helper.absolutePos(pos));
        scanner.setOwnerUUID(player.getUUID());
        var modules = new RocketModules(List.of(SpaceTravel.drive(1)));
        var json = RocketModules.CODEC.encodeStart(JsonOps.INSTANCE, modules).getOrThrow();
        var restored = RocketModules.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        helper.assertTrue(restored.contains(SpaceTravel.drive(1)), "Rocket drive must survive a save");
        var recipes = level.recipeAccess().recipeMap().byType(GTORecipeTypes.ASSEMBLER_RECIPES.get());
        for (var body : SpaceBody.values()) {
            if (!body.installed() || body == SpaceBody.EARTH) continue;
            var survey = recipes.stream().map(h -> h.value()).filter(r -> r.id.getPath().endsWith("survey_" + body.path()))
                    .findFirst().orElseThrow();
            helper.assertTrue(SpaceResources.circuit(survey) == body.ordinal() &&
                    RecipeHelper.getOutputItems(survey).getFirst().is(SpaceTravel.chip(body)), "Survey target " + body);
        }
        int drives = 0;
        for (var type : List.of(GTORecipeTypes.ASSEMBLER_RECIPES, GTORecipeTypes.ASSEMBLY_LINE_RECIPES,
                GTORecipeTypes.ASSEMBLER_MODULE_RECIPES)) {
            for (var holder : level.recipeAccess().recipeMap().byType(type.get())) {
                var recipe = holder.value();
                if (!recipe.id.getPath().contains("rocket_drive_")) continue;
                drives++;
                for (var input : RecipeHelper.getInputContents(recipe, ItemRecipeCapability.CAP)) {
                    helper.assertTrue(SizedIngredientExtensions.getItems(input).length > 0, "Empty input " + recipe.id);
                }
            }
        }
        helper.assertTrue(drives == 8, "Expected all eight drive recipes, found " + drives);
        helper.assertTrue(SpaceTravel.failure(player, restored, SpaceBody.MOON.surface()) != null, "Unscanned Moon");
        checkAccess(helper, player, restored, false);
        var survey = recipes.stream().map(h -> h.value()).filter(r -> r.id.getPath().endsWith("survey_moon"))
                .findFirst().orElseThrow();
        scanner.importItems.setStackInSlot(0, RecipeHelper.getOutputItems(survey).getFirst().copy());
        scanner.energyContainer.changeEnergy(scanner.energyContainer.getEnergyCapacity());
        var logic = scanner.getRecipeLogic();
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isWorking() && !PlanetDiscovery.unlocked(player, SpaceBody.MOON),
                "Starting the scanner must not grant access");
        logic.onRecipeFinish();
        helper.assertTrue(scanner.exportItems.getStackInSlot(0).is(SpaceTravel.BLANK.get()) &&
                SpaceTravel.failure(player, restored, SpaceBody.MOON.surface()) == null, "Completed Moon scan");
        checkAccess(helper, player, restored, true);
        helper.assertTrue(SpaceTravel.failure(player, List.of(), SpaceBody.MOON.surface()) != null &&
                SpaceTravel.failure(player, List.of(), SpaceBody.EARTH.surface()) == null, "Drive and return rules");
        var high = SpaceTravel.drive(8);
        helper.assertTrue(SpaceTravel.equipment(SpaceBody.IO, List.of(high)) == null &&
                SpaceTravel.equipment(SpaceBody.IO, List.of(SpaceTravel.drive(4))) != null &&
                SpaceTravel.equipment(SpaceBody.SATURN_RING, List.of(high)) != null &&
                SpaceTravel.equipment(SpaceBody.SATURN_RING, List.of(high, SpaceTravel.DEFLECTOR.get())) == null &&
                SpaceTravel.equipment(SpaceBody.SOLAR_SURFACE, List.of(high, SpaceTravel.DEFLECTOR.get())) != null &&
                SpaceTravel.equipment(SpaceBody.SOLAR_SURFACE, List.of(high, SpaceTravel.SHIELD.get())) == null,
                "Higher drives and special protection");
        helper.succeed();
    }

    // Compile against the release, exercise the actual 2.1 entry point when available.
    private static void checkAccess(GameTestHelper helper, Player player, Modules<RocketModule> modules, boolean allowed) {
        if (!SpaceBody.MARS.installed()) return;
        try {
            var method = Class.forName("org.exodusstudio.stellaris.common.travel.PlanetAccess")
                    .getMethod("checkRequirements", Player.class, Modules.class, Planet.class);
            var failures = (List<?>) method.invoke(null, player, modules, PlanetsData.getPlanet(SpaceBody.MOON.surface()));
            helper.assertTrue(failures.isEmpty() == allowed, "Stellaris access after discovery=" + allowed + " " + failures);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
