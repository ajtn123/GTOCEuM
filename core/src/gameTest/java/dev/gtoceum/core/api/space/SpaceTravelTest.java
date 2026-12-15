// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.data.GTItems;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.exodusstudio.stellaris.common.utils.Utils;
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
import net.minecraft.server.level.ServerPlayer;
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
        verifySuit(earth);
        var player = FakePlayerFactory.get(earth, new GameProfile(UUID.randomUUID(), "Space-Pilot"));
        var rocket = new RocketEntity(BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("stellaris:rocket")), earth);
        verifyCost(rocket);
        if (!SpaceTravel.HAS_STATS) {
            var launch = new RocketEntity(rocket.getType(), earth);
            launch.setPos(8.5, earth.getMaxY() - 4, 8.5);
            launch.setRocketModules(new RocketModules(List.of(SpaceTravel.drive(4))));
            // NeoForge fake players cannot mount. Use a server player with the test connection for launch.
            var pilot = new ServerPlayer(earth.getServer(), earth, new GameProfile(UUID.randomUUID(), "Fuel-Test"),
                    net.minecraft.server.level.ClientInformation.createDefault());
            pilot.connection = player.connection;
            pilot.setPos(launch.position());
            if (!pilot.startRiding(launch, true, false)) throw new IllegalStateException("Test pilot could not mount");
            int cost = SpaceTravel.launchCost(4);
            launch.getFuelTank().setFuelAmount(cost - 1);
            launch.startRocket();
            if (launch.getFuel() != cost - 1) throw new IllegalStateException("Underfunded launch");
            launch.getFuelTank().setFuelAmount(cost + 10);
            launch.startRocket();
            if (launch.getFuel() != 10) throw new IllegalStateException("Wrong launch debit " + launch.getFuel());
            pilot.stopRiding();
            launch.discard();
        }
        var fuels = new java.util.HashSet<net.minecraft.world.level.material.Fluid>();
        for (int tier = 1; tier <= 8; tier++) {
            rocket.setRocketModules(new RocketModules(List.of(SpaceTravel.drive(tier))));
            var tank = rocket.getFuelTank();
            if (tank.getCapacity() != 3000 + 1000 * tier || tank.getFuelFluid() != SpaceTravel.fuelFluid(tier))
                throw new IllegalStateException("Wrong fuel or capacity at " + tier + " " + tank.getCapacity());
            fuels.add(tank.getFuelFluid());
        }
        if (fuels.size() != 7) throw new IllegalStateException("Expected seven distinct rocket fuels");
        rocket.setRocketModules(new RocketModules(List.of(SpaceTravel.drive(2), SpaceTravel.drive(5), SpaceTravel.SHIELD.get())));
        if (rocket.getFuelTank().getFuelFluid() != SpaceTravel.fuelFluid(5) || rocket.getTankCapacity() != 8000)
            throw new IllegalStateException("Highest drive must set fuel and capacity exactly once");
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

    private static void verifySuit(ServerLevel level) {
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Suit-Test"));
        player.setItemSlot(EquipmentSlot.HEAD, BuiltInRegistries.ITEM.getValue(
                Identifier.parse("stellaris:space_suit_helmet")).getDefaultInstance());
        player.setItemSlot(EquipmentSlot.CHEST, GTItems.NANO_CHESTPLATE.asStack());
        player.setItemSlot(EquipmentSlot.LEGS, GTItems.QUANTUM_LEGGINGS.asStack());
        if (Utils.isLivingInSpaceSuit(player)) throw new IllegalStateException("Missing boots sealed the suit");
        player.setItemSlot(EquipmentSlot.FEET, GTItems.QUANTUM_BOOTS.asStack());
        if (!Utils.isLivingInSpaceSuit(player)) throw new IllegalStateException("GT suit seal");
        player.setItemSlot(EquipmentSlot.HEAD, GTItems.QUANTUM_HELMET.asStack());
        if (Utils.isLivingInSpaceSuit(player)) throw new IllegalStateException("Missing oxygen helmet");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        var oxygen = level.recipeAccess().recipeMap().byType(GTORecipeTypes.MIXER_RECIPES.get()).stream()
                .map(h -> h.value()).filter(r -> r.id.getPath().endsWith("life_support_oxygen")).findFirst().orElseThrow();
        var fluid = RecipeHelper.getOutputFluids(oxygen).getFirst();
        if (fluid.isEmpty() || fluid.getAmount() != 1000 || !BuiltInRegistries.FLUID.getKey(fluid.getFluid())
                .equals(Identifier.parse("stellaris:oxygen"))) throw new IllegalStateException("Life support oxygen");
    }

    private static void verifyCost(RocketEntity rocket) {
        if (SpaceBody.MARS.installed() && !SpaceTravel.HAS_STATS)
            throw new IllegalStateException("Missing 2.1 rocket stats");
        if (!SpaceTravel.HAS_STATS) return;
        try {
            var method = Class.forName("org.exodusstudio.stellaris.common.travel.PlanetAccess")
                    .getMethod("getFuelCost", Modules.class, Planet.class, Planet.class);
            var origin = PlanetsData.getPlanet(SpaceBody.EARTH.surface());
            var destinations = new java.util.ArrayList<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>>();
            for (var body : SpaceBody.values()) {
                if (!body.installed()) continue;
                destinations.add(body.surface());
                if (body.orbit() != null) destinations.add(body.orbit());
            }
            for (var from : destinations) for (var to : destinations) {
                int tier = Math.max(1, Math.max(SpaceBody.of(from).tier(), SpaceBody.of(to).tier()));
                rocket.setRocketModules(new RocketModules(List.of(SpaceTravel.drive(tier))));
                int cost = (int) method.invoke(null, rocket.getRocketModules(), PlanetsData.getPlanet(from),
                        PlanetsData.getPlanet(to));
                if (from == to ? cost != 0 : cost <= 0 || cost > rocket.getTankCapacity())
                    throw new IllegalStateException("Route " + from + " to " + to + " cost " + cost);
            }
            for (var body : SpaceBody.values()) {
                if (!body.installed() || body == SpaceBody.EARTH) continue;
                rocket.setRocketModules(new RocketModules(List.of(SpaceTravel.drive(body.tier()))));
                int cost = (int) method.invoke(null, rocket.getRocketModules(), origin, PlanetsData.getPlanet(body.surface()));
                if (cost <= 0 || cost > rocket.getTankCapacity())
                    throw new IllegalStateException("Fuel cost for " + body + " is " + cost);
                rocket.getFuelTank().setFuelAmount(cost + 1);
                RocketEntity.class.getMethod("useFuel", int.class).invoke(rocket, cost);
                if (rocket.getFuel() != 1) throw new IllegalStateException("Wrong debit for " + body);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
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
        var recipes = level.recipeAccess().recipeMap().byType(GTORecipeTypes.SATELLITE_LAUNCH_RECIPES.get());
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
        if (!SpaceTravel.HAS_STATS) return;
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
