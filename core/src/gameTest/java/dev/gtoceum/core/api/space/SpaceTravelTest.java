// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.api.machine.WorkableTieredMachine;
import com.gregtechceu.gtceu.common.machine.trait.ProgrammableCircuitSlotTrait;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.item.Items;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import com.gregtechceu.gtceu.common.data.GTItemModules;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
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
import dev.architectury.fluid.FluidStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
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
import org.exodusstudio.stellaris.common.fluid.FluidUtil;
import org.exodusstudio.stellaris.common.modules.Modules;
import org.exodusstudio.stellaris.common.modules.rocket.RocketModule;
import org.exodusstudio.stellaris.common.modules.rocket.RocketModules;
import org.exodusstudio.stellaris.common.modules.space_suit.SpaceSuitModules;
import org.exodusstudio.stellaris.common.registries.DataComponentsRegistry;
import org.exodusstudio.stellaris.common.registries.ModulesRegistry;
import org.exodusstudio.stellaris.common.utils.TeleportUtil;

import java.util.List;
import java.util.UUID;

final class SpaceTravelTest {
    static void flight(ServerLevel earth, ServerLevel moon) {
        checkShelter(earth.getServer().getLevel(SpaceBody.SATURN_RING.surface()));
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
        LaunchEquipment.check(helper);
        var pos = new BlockPos(10, 2, 10);
        helper.setBlock(pos, GTMachines.SCANNER[GTValues.HV].get().getBlock());
        helper.runAfterDelay(2, () -> checkScanner(helper, pos));
    }

    /** Exercise the real oxygen distributor in a disposable chunk of the ring. */
    static net.minecraft.network.chat.Component checkShelter(ServerLevel level) {
        var pos = new net.minecraft.core.BlockPos(8, level.getMaxY() - 12, 8);
        // Floating terrain can otherwise shelter the test room even when its own ceiling is removed.
        for (int y = pos.getY() + 4; y <= level.getMaxY(); y++)
            level.setBlockAndUpdate(pos.atY(y), Blocks.AIR.defaultBlockState());
        var ring = SpaceHazards.Exposure.RING;
        if (SpaceHazards.exposure(level, pos) != ring) throw new IllegalStateException("Unprotected ring");
        for (var p : net.minecraft.core.BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 3, 2))) {
            boolean wall = Math.abs(p.getX() - pos.getX()) == 2 || Math.abs(p.getZ() - pos.getZ()) == 2
                    || p.getY() == pos.getY() - 1 || p.getY() == pos.getY() + 3;
            level.setBlockAndUpdate(p, (wall ? Blocks.IRON_BLOCK : Blocks.AIR).defaultBlockState());
        }
        if (SpaceHazards.exposure(level, pos) != ring) throw new IllegalStateException("Unpressurized roof");
        var supply = pos.east();
        var state = BuiltInRegistries.BLOCK.getValue(Identifier.parse("stellaris:oxygen_distributor")).defaultBlockState();
        level.setBlockAndUpdate(supply, state);
        var distributor = (org.exodusstudio.stellaris.common.blocks.entities.machines.OxygenDistributorBlockEntity)
                level.getBlockEntity(supply);
        distributor.getEnergy(null).setEnergyStored(10000);
        var oxygen = BuiltInRegistries.FLUID.getValue(Identifier.parse("stellaris:oxygen"));
        distributor.getOxygenTank().fillWithoutLimits(FluidStack.create(oxygen, 1000), false);
        for (int i = 0; i < 100 && !distributor.isOxygenated(pos); i++) distributor.tick(level, state);
        if (SpaceHazards.exposure(level, pos) != SpaceHazards.Exposure.NONE ||
                SpaceHazards.exposure(level, pos.west(3)) != ring)
            throw new IllegalStateException("Pressurized shelter boundary");
        var occupant = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "Shelter-Test"),
                net.minecraft.server.level.ClientInformation.createDefault()) {
            net.minecraft.network.chat.Component warning;
            @Override public void sendOverlayMessage(net.minecraft.network.chat.Component message) {
                warning = message;
            }
        };
        occupant.connection = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Shelter-Sink")).connection;
        occupant.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
        occupant.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        float healthy = occupant.getHealth();
        SpaceHazards.apply(occupant);
        if (occupant.warning != null || occupant.getHealth() != healthy)
            throw new IllegalStateException("Sealed shelter harmed its occupant");
        level.setBlockAndUpdate(pos.above(3), Blocks.AIR.defaultBlockState());
        if (SpaceHazards.exposure(level, pos) != ring)
            throw new IllegalStateException("Breached roof at " + pos + " height " +
                    level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()));
        SpaceHazards.apply(occupant);
        if (occupant.getHealth() >= healthy || !net.minecraft.network.chat.Component.translatable(
                "gtoceum_core.space.hazard_ring").equals(occupant.warning))
            throw new IllegalStateException("Expected ring damage and warning after roof breach " + occupant.warning);
        // The hazard returns immediately. The distributor drops the room at its next update.
        for (int i = 0; i < 200 && distributor.isOxygenated(pos); i++) distributor.tick(level, state);
        if (distributor.isOxygenated(pos)) throw new IllegalStateException("Oxygen survived a sky leak");
        GtoceumCore.LOGGER.info("Saturn Ring shelter and roof breach verified");
        return occupant.warning;
    }

    private static final BlockPos WORKSHOP = new BlockPos(6, 250, 6);

    static void placeWorkshop(ServerLevel level) {
        level.setBlockAndUpdate(WORKSHOP, GTMachines.ELECTROLYZER[GTValues.MV].get().getBlock().defaultBlockState());
        level.setBlockAndUpdate(WORKSHOP.east(2), GTMachines.MIXER[GTValues.MV].get().getBlock().defaultBlockState());
    }

    // Use natural water in this disposable Overworld. The workshop, power and empty buckets are fixtures.
    private static FluidStack produceOxygen(ServerLevel level, ServerPlayer player, net.minecraft.world.level.material.Fluid oxygen) {
        var spawn = level.getRespawnData().pos();
        int buckets = 0;
        search:
        for (int r = 0; r <= 10; r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            var chunk = level.getChunk((spawn.getX() >> 4) + dx, (spawn.getZ() >> 4) + dz);
            var sections = chunk.getSections();
            for (int i = sections.length - 1; i >= 0; i--) {
                var section = sections[i];
                if (!section.maybeHas(s -> s.is(Blocks.WATER))) continue;
                for (int n = 0; n < 4096; n++) {
                    var state = section.getBlockState(n & 15, n >> 8, n >> 4 & 15);
                    if (!state.is(Blocks.WATER) || !state.getFluidState().isSource()) continue;
                    var at = chunk.getPos().getBlockAt(n & 15, (chunk.getSectionYFromSectionIndex(i) << 4) + (n >> 8), n >> 4 & 15);
                    if (((BucketPickup) state.getBlock()).pickupBlock(player, level, at, state).is(Items.WATER_BUCKET)
                            && ++buckets == 2) break search;
                }
            }
        }
        if (buckets != 2) throw new IllegalStateException("No two natural water sources near spawn");
        var splitter = (WorkableTieredMachine) MetaMachine.getMachine(level, WORKSHOP);
        var mixer = (WorkableTieredMachine) MetaMachine.getMachine(level, WORKSHOP.east(2));
        mixer.getTrait(ProgrammableCircuitSlotTrait.class).setCurrentCircuit(1);
        if (splitter.importFluids.fill(GTMaterials.Water.getFluid(1000 * buckets), EXECUTE) != 2000)
            throw new IllegalStateException("Water import failed");
        runBatches(splitter, GTMaterials.Oxygen.getFluid(2000));
        var gas = splitter.exportFluids.drain(GTMaterials.Oxygen.getFluid(2000), EXECUTE);
        if (mixer.importFluids.fill(gas, EXECUTE) != 2000) throw new IllegalStateException("Oxygen transfer failed");
        var breathable = new net.neoforged.neoforge.fluids.FluidStack(oxygen, 2000);
        runBatches(mixer, breathable);
        var output = mixer.exportFluids.drain(breathable, EXECUTE);
        if (output.getAmount() != 2000) throw new IllegalStateException("Life support output missing");
        GtoceumCore.LOGGER.info("Two natural water buckets yielded 2000 mB of life support oxygen");
        return FluidStack.create(output.getFluid(), output.getAmount());
    }

    private static void runBatches(WorkableTieredMachine machine, net.neoforged.neoforge.fluids.FluidStack target) {
        var logic = machine.getRecipeLogic();
        var power = machine.energyContainer;
        power.changeEnergy(power.getEnergyCapacity());
        for (int tick = 0; tick < 3200; tick++) {
            if (logic.isIdle()) {
                if (machine.importFluids.isEmpty()) break;
                logic.findAndHandleRecipe();
                if (!logic.isWorking()) break;
            }
            power.changeEnergy(power.getEnergyCapacity() - power.getEnergyStored());
            logic.serverTick();
        }
        if (machine.exportFluids.drain(target, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE)
                .getAmount() != target.getAmount()) throw new IllegalStateException("Missing " + target + " from " +
                machine.getDefinition().getId() + " input " + machine.importFluids.getContents() + " output " +
                machine.exportFluids.getContents() + " status " + logic.getStatus() + " " + logic.getBestFailureReason());
    }

    static void verifySuit(ServerLevel level) {
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Suit-Test"));
        var solar = level.getServer().getLevel(SpaceBody.SOLAR_SURFACE.surface());
        // Use a survival player with the fixture's packet sink for the health check.
        var exposed = new ServerPlayer(solar.getServer(), solar, new GameProfile(UUID.randomUUID(), "Exposure-Test"),
                net.minecraft.server.level.ClientInformation.createDefault());
        exposed.connection = player.connection;
        // Vanilla protects a survival player until the connection acknowledges level loading.
        exposed.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
        if (!exposed.connection.hasClientLoaded()) throw new IllegalStateException("Exposure fixture is still loading");
        exposed.setPos(8.5, 200, 8.5);
        float start = exposed.getHealth();
        SpaceHazards.apply(exposed);
        if (exposed.getHealth() >= start) throw new IllegalStateException("Unprotected solar exposure caused no damage " +
                SpaceHazards.exposure(solar, exposed.blockPosition()) + " invulnerable=" + exposed.isInvulnerable() +
                " mode=" + exposed.gameMode.getGameModeForPlayer());
        player.setItemSlot(EquipmentSlot.HEAD, BuiltInRegistries.ITEM.getValue(
                Identifier.parse("stellaris:space_suit_helmet")).getDefaultInstance());
        player.setItemSlot(EquipmentSlot.CHEST, GTItems.NANO_CHESTPLATE.asStack());
        player.setItemSlot(EquipmentSlot.LEGS, GTItems.QUANTUM_LEGGINGS.asStack());
        if (Utils.isLivingInSpaceSuit(player)) throw new IllegalStateException("Missing boots sealed the suit");
        player.setItemSlot(EquipmentSlot.FEET, GTItems.QUANTUM_BOOTS.asStack());
        if (!Utils.isLivingInSpaceSuit(player)) throw new IllegalStateException("GT suit seal");
        if (!SpaceHazards.protect(player, SpaceHazards.Exposure.COLD) ||
                !SpaceHazards.protect(player, SpaceHazards.Exposure.HEAT) ||
                SpaceHazards.protect(player, SpaceHazards.Exposure.SOLAR))
            throw new IllegalStateException("Thermal seal or solar protection");
        for (var body : List.of(SpaceBody.SATURN_RING, SpaceBody.SOLAR_SURFACE)) {
            var destination = level.getServer().getLevel(body.surface());
            var risk = SpaceHazards.exposure(destination, new BlockPos(8, 200, 8));
            boolean solarBody = body == SpaceBody.SOLAR_SURFACE;
            if (risk != (solarBody ? SpaceHazards.Exposure.SOLAR : SpaceHazards.Exposure.RING))
                throw new IllegalStateException("Wrong exposure on " + body);
            var chest = solarBody ? GTItems.QUANTUM_CHESTPLATE.asStack() : GTItems.NANO_CHESTPLATE.asStack();
            var modular = GTCapabilityHelper.getModularItem(chest);
            if (modular.attach(GTItemModules.BATTERY.get(), GTItems.BATTERY_HV_LITHIUM.asStack(), false) == null)
                throw new IllegalStateException("Cannot install suit battery");
            player.setItemSlot(EquipmentSlot.CHEST, chest);
            var battery = GTCapabilityHelper.getElectricItem(player.getItemBySlot(EquipmentSlot.CHEST));
            battery.charge(risk.cost, battery.getTier(), true, false);
            if (!SpaceHazards.safeArrival(player, destination, new BlockPos(8, 200, 8)) || battery.getCharge() != risk.cost)
                throw new IllegalStateException("Checking an endpoint must not consume suit energy");
            if (!SpaceHazards.protect(player, risk) || battery.getCharge() != 0 || SpaceHazards.protect(player, risk))
                throw new IllegalStateException("Invalid hazard charge debit " + risk);
            if (solarBody && SpaceHazards.exposure(level.getServer().getLevel(body.orbit()), new BlockPos(8, 180, 8)) != risk)
                throw new IllegalStateException("Solar orbit hazard");
        }
        player.setItemSlot(EquipmentSlot.HEAD, GTItems.QUANTUM_HELMET.asStack());
        if (Utils.isLivingInSpaceSuit(player)) throw new IllegalStateException("Missing oxygen helmet");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        var oxygen = level.recipeAccess().recipeMap().byType(GTORecipeTypes.MIXER_RECIPES.get()).stream()
                .map(h -> h.value()).filter(r -> r.id.getPath().endsWith("life_support_oxygen")).findFirst().orElseThrow();
        var fluid = RecipeHelper.getOutputFluids(oxygen).getFirst();
        if (fluid.isEmpty() || fluid.getAmount() != 1000 || !BuiltInRegistries.FLUID.getKey(fluid.getFluid())
                .equals(Identifier.parse("stellaris:oxygen"))) throw new IllegalStateException("Life support oxygen");

        // Verify the first available module can be fitted, charged with the produced fluid, used, and topped up.
        var helmet = BuiltInRegistries.ITEM.getValue(Identifier.parse("stellaris:space_suit_helmet")).getDefaultInstance();
        helmet.set(DataComponentsRegistry.SPACE_SUIT_MODULES.get(),
                new SpaceSuitModules(List.of(ModulesRegistry.OXYGEN_MODULE_T1.get())));
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        if (!Utils.isLivingInSpaceSuit(player)) throw new IllegalStateException("Tier 1 oxygen module did not seal helmet");
        var tank = FluidUtil.getItemFluidStorage(helmet);
        var supply = produceOxygen(level, player, fluid.getFluid());
        if (tank == null || tank.getTanks() < 1 || tank.getTankCapacity(0) != 1200 ||
                tank.fill(supply, true) != 1200 || !tank.getFluidInTank(0).isEmpty())
            throw new IllegalStateException("Tier 1 oxygen capacity or simulated fill changed");
        long filled = tank.fill(supply, false);
        var reserve = supply.copyWithAmount(supply.getAmount() - filled);
        if (filled != 1200 || tank.getFluidInTank(0).getAmount() != filled || reserve.getAmount() != 800)
            throw new IllegalStateException("Tier 1 oxygen module did not fill from two batches");
        var used = tank.drain(supply.copyWithAmount(250), false);
        if (used.getAmount() != 250 || tank.getFluidInTank(0).getAmount() != filled - 250 ||
                tank.fill(reserve, false) != 250 || tank.getFluidInTank(0).getAmount() != filled)
            throw new IllegalStateException("Tier 1 oxygen module use/refill cycle");
    }

    private static void verifyCost(RocketEntity rocket) {
        if (SpaceBody.MARS.installed() && !SpaceTravel.HAS_STATS)
            throw new IllegalStateException("Missing 2.1 rocket stats");
        if (!SpaceTravel.HAS_STATS) return;
        try {
            var method = Class.forName("org.exodusstudio.stellaris.common.travel.PlanetAccess")
                    .getMethod("getFuelCost", Modules.class, Planet.class, Planet.class);
            var origin = PlanetsData.getPlanet(SpaceBody.EARTH.surface());
            var orbit = Planet.class.getMethod("orbit");
            var distance = method.getDeclaringClass().getMethod("getDistance", Planet.class, Planet.class);
            var destinations = new java.util.ArrayList<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>>();
            for (var body : SpaceBody.values()) {
                if (!body.installed()) continue;
                destinations.add(body.surface());
                if (body.orbit() != null) destinations.add(body.orbit());
            }
            for (var key : destinations) {
                if (!key.identifier().getNamespace().equals("stellaris_far_orbits")) continue;
                var planet = PlanetsData.getPlanet(key);
                var record = ((java.util.Optional<?>) orbit.invoke(planet)).orElseThrow();
                var parent = record.getClass().getMethod("around").invoke(record);
                var body = SpaceBody.of(key);
                var expected = key == body.surface() ? Identifier.parse("stellaris:sun") : body.surface().identifier();
                if (!expected.equals(parent)) throw new IllegalStateException("Wrong orbit parent " + key);
                if (key == body.orbit() && (double) distance.invoke(null, PlanetsData.getPlanet(body.surface()), planet) != 1)
                    throw new IllegalStateException("Wrong orbit distance " + key);
            }
            if ((double) distance.invoke(null, origin, PlanetsData.getPlanet(SpaceBody.PLUTO.surface())) != 3850)
                throw new IllegalStateException("Missing native Pluto route");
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
