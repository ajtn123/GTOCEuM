// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import cc.aoii.mineralogy.Reservoirs;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.block.OreBlock;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.data.worldgen.bedrockfluid.BedrockFluidVeinSavedData;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.FluidDrillMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.MaterialLootTest;
import dev.gtoceum.core.ae.QuantumRouteTest;
import dev.gtoceum.core.ae.EarlyStorageTest;
import dev.gtoceum.core.ae.ConnectorTest;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.util.ArrayList;

@EventBusSubscriber(modid = GtoceumCore.ID)
public final class SpaceWorldVerification {
    @SubscribeEvent
    public static void verify(ServerStartedEvent event) {
        if (!Boolean.getBoolean("gtoceum.verify.space")) return;
        var server = event.getServer();
        // Submit one chunk at a time so generation can span multiple server ticks.
        Thread.ofPlatform().daemon().name("Space world checks").start(() -> {
            var failures = new ArrayList<String>();
            try {
                boolean restart = Boolean.getBoolean("gtoceum.verify.restart");
                var bridge = server.submit(() -> new QuantumRouteTest(server.overworld(), restart)).join();
                if (restart) {
                    server.submit(() -> FactoryRestart.load(server.overworld())).join();
                    waitForGrid(server);
                    server.submit(bridge::connected).join();
                    server.submit(() -> FactoryRestart.verify(server.overworld(), true)).join();
                    waitForGrid(server);
                    server.submit(() -> dev.gtoceum.core.ae.AssemblerTest.verifyDelivery(server.overworld())).join();
                    GtoceumCore.LOGGER.info("Factory restart passed");
                    return;
                }
                // Let the new workshop's GT handlers attach before feeding water.
                var earth = server.overworld();
                boolean forced = server.submit(() -> earth.setChunkForced(0, 0, true)).join();
                try {
                    server.submit(() -> SpaceTravelTest.placeWorkshop(earth)).join();
                    waitForGrid(server);
                    server.submit(() -> SpaceTravelTest.verifySuit(earth)).join();
                } finally {
                    if (forced) server.submit(() -> earth.setChunkForced(0, 0, false)).join();
                }
                // GameTestServer does not load the custom level stems that these trips need.
                server.submit(() -> {
                    dev.gtoceum.core.common.wireless.energy.EndpointTest.dimensions(server.overworld());
                    if (net.neoforged.fml.ModList.get().isLoaded("ftbessentials"))
                        dev.gtoceum.core.CommandTravelTest.dimensions(server.overworld());
                }).join();
                if (net.neoforged.fml.ModList.get().isLoaded("masterfulbotany"))
                    server.submit(() -> dev.gtoceum.core.integration.magic.AlfheimTest.worlds(server)).join();
                var earlyStorage = EarlyStorageTest.prepare(server);
                server.submit(() -> FactoryRestart.place(server.overworld())).join();
                server.submit(() -> new dev.gtoceum.core.api.pattern.FactoryLines(server.overworld()).check()).join();
                waitForGrid(server);
                server.submit(earlyStorage).join();
                server.submit(bridge::pair).join();
                verifyRing(server);
                int checked = 0;
                for (var body : SpaceBody.values()) {
                    if (body == SpaceBody.EARTH || body == SpaceBody.SATURN_RING || !body.installed()) continue;
                    var level = server.submit(() -> server.getLevel(body.surface())).join();
                    if (level == null) {
                        failures.add("Missing dimension " + body);
                        continue;
                    }
                    if (body == SpaceBody.MOON && SpaceBody.IO.installed()) verifyMoonCheese(level);
                    String fluid = server.submit(() -> fluid(level)).join();
                    String ore = null;
                    int grid = ConfigHolder.INSTANCE.worldgen.oreVeins.oreVeinGridSize;
                    for (int i = 0; i < 16 && ore == null; i++) {
                        int x = (i % 4) * grid, z = (i / 4) * grid;
                        ore = server.submit(() -> ore(level, body, x, z)).join();
                    }
                    GtoceumCore.LOGGER.info("Space sample {} ore={} fluid={}", body, ore, fluid);
                    if (ore == null || fluid == null) failures.add(body + " ore=" + ore + " fluid=" + fluid);
                    checked++;
                }
                if (net.neoforged.fml.ModList.get().isLoaded("masterfulbotany")) {
                    var alfheim = server.submit(() -> server.getLevel(velrondevs.masterfulbotany.common.world.alfheim.Alfheim.DIMENSION)).join();
                    var prefix = PlanetaryOres.prefix(alfheim.dimension());
                    String ore = null;
                    int grid = ConfigHolder.INSTANCE.worldgen.oreVeins.oreVeinGridSize;
                    for (int i = 0; i < 64 && ore == null; i++) {
                        int x = (i % 8) * grid, z = (i / 8) * grid;
                        ore = server.submit(() -> ore(alfheim, x, z, found -> found.tagPrefix == prefix)).join();
                    }
                    GtoceumCore.LOGGER.info("Alfheim sample ore={}", ore);
                    if (ore == null) failures.add("No natural ore in Alfheim");
                }
                if (checked != 13) failures.add("Checked " + checked + " worlds");
                server.submit(bridge::revokeAndDisconnect).join();
                server.submit(() -> SpaceTravelTest.flight(server.overworld(), server.getLevel(SpaceBody.MOON.surface()))).join();
                server.submit(() -> StationTest.verify(server.overworld(), server.getLevel(SpaceBody.EARTH.orbit()))).join();
                var orbit = server.submit(() -> server.getLevel(SpaceBody.EARTH.orbit())).join();
                var optics = server.submit(() -> OrbitalResearchTest.optics(orbit, java.util.UUID.randomUUID())).join();
                waitForGrid(server);
                server.submit(bridge::reconnect).join();
                server.submit(optics).join();
                var moon = server.submit(() -> server.getLevel(SpaceBody.MOON.surface())).join();
                // Allow AE2 to discover the drive, power its grid and tick the bus.
                try {
                    var check = server.submit(() -> StationTest.connectDrive(moon)).join();
                    waitForGrid(server);
                    server.submit(check).join();
                    server.submit(bridge::depart).join();
                    waitForGrid(server);
                    server.submit(bridge::arrived).join();
                    server.submit(() -> StationTest.verifyRecovery(moon)).join();
                } finally {
                    server.submit(() -> moon.setChunkForced(0, 0, false)).join();
                }
                verifyChunkCycles(server);
                server.submit(() -> FactoryRestart.verify(server.overworld(), false)).join();
                if (failures.isEmpty()) ScheduledBackup.await(server);
                if (failures.isEmpty()) GtoceumCore.LOGGER.info("Space worlds passed");
                else GtoceumCore.LOGGER.error("Space worlds failed {}", failures);
            } catch (RuntimeException ex) {
                GtoceumCore.LOGGER.error("Space worlds failed", ex);
            } finally {
                server.halt(false);
            }
        });
    }

    private static void verifyRing(net.minecraft.server.MinecraftServer server) {
        var level = server.submit(() -> server.getLevel(SpaceBody.SATURN_RING.surface())).join();
        if (level == null) throw new IllegalStateException("Missing Saturn Ring");
        for (int i = 0; i < 64; i++) {
            int x = i % 8, z = i / 8;
            var sample = server.submit(() -> {
                var chunk = level.getChunk(x, z);
                var counts = new java.util.HashMap<String, Integer>();
                for (var section : chunk.getSections()) {
                    if (section.hasOnlyAir()) continue;
                    section.getStates().count((state, count) -> {
                        if (state.isAir()) return;
                        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                        if (!id.getNamespace().equals("stellaris_far_orbits") &&
                                !state.is(net.minecraft.world.level.block.Blocks.BEDROCK))
                            counts.merge(id.toString(), count, Integer::sum);
                    });
                }
                return counts;
            }).join();
            // Require a varied cluster, not an isolated decoration in the native stone.
            if (sample.values().stream().filter(n -> n >= 4).count() >= 3) {
                GtoceumCore.LOGGER.info("Natural Saturn Ring meteorite at chunk {},{} {}", x, z, sample);
                return;
            }
        }
        throw new IllegalStateException("No natural Saturn Ring meteorite in 64 chunks");
    }

    private static void verifyChunkCycles(net.minecraft.server.MinecraftServer server) {
        var level = server.overworld();
        var pos = new BlockPos(1608, 244, 1608);
        var owner = java.util.UUID.randomUUID();
        boolean connectors = net.neoforged.fml.ModList.get().isLoaded("extendedae");
        var original = server.submit(() -> DysonSphere.get(level).state(level)).join();
        try {
            for (int cycle = 0; cycle < 3; cycle++) {
                int round = cycle;
                server.submit(() -> {
                    level.setChunkForced(100, 100, true);
                    level.getChunk(100, 100);
                    if (round == 0 && connectors) ConnectorTest.prepare(level);
                }).join();
                // Initial block placement needs a ticking chunk so AE runs the cell's first-tick callback.
                long readyBy = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(30);
                while (!server.submit(() -> level.isPositionEntityTicking(pos)
                        && (!connectors || ConnectorTest.ticking(level))).join()) {
                    if (System.nanoTime() > readyBy) throw new IllegalStateException("Tower chunk never started ticking");
                    java.util.concurrent.locks.LockSupport.parkNanos(50_000_000);
                }
                server.submit(() -> {
                    if (round == 0 && connectors) ConnectorTest.place(level);
                    if (round == 0 && !MachinePortTest.buildTower(level, pos, owner).isFormed())
                        throw new IllegalStateException("Chunk test tower");
                    if (round == 0) level.setBlockAndUpdate(pos.below(),
                            appeng.core.definitions.AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
                }).join();
                waitForGrid(server);
                if (connectors) ConnectorTest.throughput(level, round);
                var remote = server.submit(() -> connectors ? ConnectorTest.remote(level) : null).join();
                var node = server.submit(() -> ((com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine)
                        com.gregtechceu.gtceu.api.machine.MetaMachine.getMachine(level, pos)).getMainNode().getNode()).join();
                server.submit(() -> {
                    long now = level.getGameTime();
                    long withdrawn = round == 0 ? 0 : WirelessGrid.transfer(node, GTValues.LV, 1024, false, now);
                    long disconnected = WirelessGrid.transfer(null, GTValues.LV, 1, false, now);
                    long deposited = WirelessGrid.transfer(node, GTValues.LV, 1024, true, now);
                    if (withdrawn != (round == 0 ? 0 : 1024) || disconnected != 0 || deposited != 1024) {
                        var tower = (com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine)
                                com.gregtechceu.gtceu.api.machine.MetaMachine.getMachine(level, pos);
                        throw new IllegalStateException("Tower reconnect " + round + " draw=" + withdrawn +
                                " disconnected=" + disconnected + " deposit=" + deposited + " formed=" + tower.isFormed() +
                                " node=" + (node == null ? "missing" : "active=" + node.isActive() + " powered=" + node.isPowered() +
                                " connections=" + node.getConnections().size()) +
                                " exposed=" + appeng.api.networking.GridHelper.getExposedNode(level, pos, net.minecraft.core.Direction.DOWN) +
                                " supply=" + appeng.api.networking.GridHelper.getExposedNode(level, pos.below(), net.minecraft.core.Direction.UP) +
                                " block=" + level.getBlockState(pos.below()) + " tick=" + now);
                    }
                    var data = DysonSphere.get(level);
                    var state = round == 0 ? new DysonSphere.State(DysonSphere.LIMIT, 0) : data.state(level);
                    if (state.launches() != DysonSphere.LIMIT || state.damage() != 0)
                        throw new IllegalStateException("Sphere changed while unloaded");
                    for (int i = 0; i < 10000; i++) {
                        state = state.wear(0.5f);
                        if (state.acceptsLaunch()) state = state.launch(1);
                        if (state.launches() != DysonSphere.LIMIT || state.power() <= 0)
                            throw new IllegalStateException("Repair failed at " + i);
                    }
                    while (!state.acceptsLaunch()) state = state.wear(0.5f);
                    data.update(level, state.launch(1));
                    level.setChunkForced(100, 100, false);
                }).join();
                long until = System.nanoTime() + 30_000_000_000L;
                // getChunkNow can go null before NeoForge calls onChunkUnloaded on the block entities.
                while (server.submit(() -> level.getChunkSource().getChunkNow(100, 100) != null
                        || remote != null && remote.isReady()).join()) {
                    if (System.nanoTime() > until) throw new IllegalStateException("Tower chunk stayed loaded");
                    java.util.concurrent.locks.LockSupport.parkNanos(100_000_000);
                }
                server.submit(() -> {
                    if (connectors) ConnectorTest.disconnected(level);
                    if (WirelessGrid.transfer(node, GTValues.LV, 1, false, level.getGameTime()) != 0)
                        throw new IllegalStateException("Unloaded tower still available");
                }).join();
            }
            GtoceumCore.LOGGER.info("Three tower unload cycles and 30000 sphere maintenance cycles passed");
            if (connectors) GtoceumCore.LOGGER.info("ExtendedAE connector passed: 4096 items per tick over three unload cycles");
        } finally {
            server.submit(() -> {
                if (connectors) level.setChunkForced(95, 100, false);
                level.setChunkForced(100, 100, false);
                DysonSphere.get(level).update(level, original);
            }).join();
        }
    }

    private static void waitForGrid(net.minecraft.server.MinecraftServer server) {
        int end = server.submit(server::getTickCount).join() + 100;
        while (server.submit(server::getTickCount).join() < end)
            java.util.concurrent.locks.LockSupport.parkNanos(100_000_000);
    }

    private static String fluid(ServerLevel level) {
        return fluid(level, new BlockPos(8, level.getMaxY() - 16, 8));
    }

    /** Drill the field directly beneath this controller. The caller owns the test site. */
    public static String fluid(ServerLevel level, BlockPos pos) {
        var data = BedrockFluidVeinSavedData.getOrCreate(level);
        int x = pos.getX() >> 4, z = pos.getZ() >> 4;
        var deposit = data.getFluidVeinWorldEntry(x, z);
        var definition = GTMultiMachines.FLUID_DRILLING_RIG[GTValues.MV].get();
        level.setBlockAndUpdate(pos, definition.getBlock().defaultBlockState());
        var rig = (FluidDrillMachine) MachinePortTest.formPlaced(level, definition, pos, false);
        if (!rig.isFormed()) throw new IllegalStateException("Unformed fluid rig in " + level.dimension());
        var input = rig.getParts().stream().filter(EnergyHatchPartMachine.class::isInstance)
                .map(EnergyHatchPartMachine.class::cast).findFirst().orElseThrow().energyContainer;
        var output = rig.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).findFirst().orElseThrow().tank;
        long cost = 20L * GTValues.VA[GTValues.MV];
        input.changeEnergy(cost);
        var logic = rig.getRecipeLogic();
        logic.findAndHandleRecipe();
        // Mineralogy has no Glacio deposit. Check that other worlds' definitions do not leak in.
        if (level.dimension() == SpaceBody.GLACIO.surface()) {
            if (logic.isWorking() || !output.isEmpty()) throw new IllegalStateException("Glacio rig found fluid");
            return deposit == null || deposit.getDefinition() == null ? "n/a" : null;
        }
        if (deposit == null || deposit.getDefinition() == null) return null;
        var def = deposit.getDefinition().value();
        int yield = data.getFluidYield(x, z);
        if (!def.dimensionFilter.contains(level.dimension()) || yield < def.getMinimumYield() ||
                yield > def.getMaximumYield() || data.getFluidInChunk(x, z) != def.getStoredFluid()) return null;
        if (!logic.isWorking()) throw new IllegalStateException("Idle fluid rig in " + level.dimension());
        for (int tick = 0; tick < 20; tick++) logic.serverTick();
        var fluid = output.getFluidInTank(0);
        if (fluid.getFluid() != def.getStoredFluid() || fluid.getAmount() != yield || input.getEnergyStored() != 0)
            throw new IllegalStateException("Fluid rig in " + level.dimension() + " produced " + fluid +
                    " expected " + yield + " with remaining EU " + input.getEnergyStored());
        int maximum = BedrockFluidVeinSavedData.MAXIMUM_VEIN_OPERATIONS;
        boolean infinite = ConfigHolder.INSTANCE.worldgen.oreVeins.infiniteBedrockOresFluids;
        if (deposit.getOperationsRemaining() != (infinite ? maximum : maximum - 1))
            throw new IllegalStateException("Unexpected first depletion in " + level.dimension());
        // Skip the middle of the vein in this disposable world, then run the real rig across exhaustion.
        for (int remaining : new int[] { maximum / 2, 1, 0 }) {
            logic.interruptRecipe();
            data.depleteVein(x, z, deposit.getOperationsRemaining() - remaining, true);
            int expected = Math.max(def.getDepletedYield(), yield * (infinite ? maximum : remaining) / maximum);
            var sample = Reservoirs.sample(level, pos).orElseThrow();
            if (sample.fluid() != def.getStoredFluid() || sample.yieldPerOperation() != expected ||
                    sample.operations() != (infinite ? maximum : remaining))
                throw new IllegalStateException("Wrong reservoir sample at " + remaining + " operations in " +
                        level.dimension() + ": " + sample);
            int before = output.getFluidInTank(0).getAmount();
            input.changeEnergy(cost);
            logic.findAndHandleRecipe();
            if (logic.getFluidToProduce() != expected) throw new IllegalStateException("Wrong depleted yield");
            for (int tick = 0; tick < 20; tick++) logic.serverTick();
            if (output.getFluidInTank(0).getFluid() != sample.fluid() ||
                    output.getFluidInTank(0).getAmount() - before != expected || input.getEnergyStored() != 0 ||
                    deposit.getOperationsRemaining() != (infinite ? maximum : Math.max(0, remaining - 1)))
                throw new IllegalStateException("Drilling at " + remaining + " operations in " + level.dimension());
        }
        return BuiltInRegistries.FLUID.getKey(def.getStoredFluid()) + "@" + yield;
    }

    // Only visit chunks whose regular GregTech world generation selects the cheese dike.
    // Inspect natural placements in the finished chunk, without placing any sample blocks.
    private static void verifyMoonCheese(ServerLevel level) {
        var server = level.getServer();
        var id = SpaceProgressionTest.CHEESE_VEIN;
        var generator = new com.gregtechceu.gtceu.api.data.worldgen.ores.OreGenerator();
        int grid = ConfigHolder.INSTANCE.worldgen.oreVeins.oreVeinGridSize;
        var found = new java.util.HashSet<String>();
        var counts = new java.util.TreeMap<String, Integer>();
        for (int i = 0; i < 400 && found.size() < 2; i++) {
            var pos = new net.minecraft.world.level.ChunkPos(i % 20 * grid, i / 20 * grid);
            server.submit(() -> {
                var candidates = generator.generateMetadata(level, level.getChunkSource().getGenerator(), pos);
                for (var vein : candidates) {
                    if (!vein.definition().getKey().identifier().equals(id)) continue;
                    var center = net.minecraft.world.level.ChunkPos.containing(vein.center());
                    var chunk = level.getChunk(center.x(), center.z());
                    for (int y = 84; y <= 94; y++) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                        var at = center.getBlockAt(x, y, z);
                        var placed = chunk.getBlockState(at).getBlock();
                        var block = BuiltInRegistries.BLOCK.getKey(placed);
                        counts.merge(block.toString(), 1, Integer::sum);
                        if (!block.equals(SpaceProgressionTest.CHEESE_ORE) && !block.equals(SpaceProgressionTest.CHEESE_BLOCK))
                            continue;
                        if (!found.add(block.getPath())) continue;
                        if (block.equals(SpaceProgressionTest.CHEESE_ORE)) {
                            if (!(placed instanceof OreBlock ore) || ore.tagPrefix != PlanetaryOres.prefix(SpaceBody.MOON))
                                throw new IllegalStateException("Wrong Moon stone ore at " + at);
                            var cheese = BuiltInRegistries.ITEM.getOptional(SpaceProgressionTest.CHEESE).orElseThrow();
                            mineMoonOre(level, at, cheese);
                        }
                        GtoceumCore.LOGGER.info("Natural lunar {} at {}", block, at);
                    }
                }
            }).join();
        }
        if (found.size() != 2) throw new IllegalStateException("Incomplete natural Moon Cheese Vein " + found + " sampled " + counts);
    }

    private static void mineMoonOre(ServerLevel level, BlockPos at, net.minecraft.world.item.Item drop) {
        var miner = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Moon-Miner"));
        miner.setPos(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
        miner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                net.minecraft.world.item.Items.DIAMOND_PICKAXE.getDefaultInstance());
        if (miner.isCreative() || !miner.gameMode.destroyBlock(at) || !level.getBlockState(at).isAir())
            throw new IllegalStateException("Could not mine lunar ore at " + at);
        for (var entity : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(at).inflate(1))) {
            if (entity.getItem().is(drop)) {
                entity.setNoPickUpDelay();
                entity.playerTouch(miner);
            }
        }
        if (miner.getInventory().countItem(drop) < 1)
            throw new IllegalStateException("No lunar ore in survival inventory at " + at + ", expected " + drop);
        GtoceumCore.LOGGER.info("Lunar mining collected {} at {}", drop, at);
    }

    private static String ore(ServerLevel level, SpaceBody body, int x, int z) {
        var solarOre = body == SpaceBody.SOLAR_SURFACE ?
                ChemicalHelper.getBlockOrThrow(TagPrefix.ore, GTOMaterials.Tartarite) : null;
        return ore(level, x, z, ore -> solarOre != null ? ore == solarOre :
                body == SpaceBody.BARNARDA_C ? ore.tagPrefix == TagPrefix.ore.get() :
                ore.tagPrefix == PlanetaryOres.prefix(body) ||
                body == SpaceBody.GLACIO && ore.tagPrefix == TagPrefix.oreDeepslate.get());
    }

    private static String ore(ServerLevel level, int x, int z, java.util.function.Predicate<OreBlock> wanted) {
        var chunk = level.getChunk(x, z);
        var sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            var section = sections[index];
            if (!section.maybeHas(state -> state.getBlock() instanceof OreBlock)) continue;
            for (int i = 0; i < 4096; i++) {
                var block = section.getBlockState(i & 15, i >> 8, (i >> 4) & 15).getBlock();
                if (!(block instanceof OreBlock ore)) continue;
                if (wanted.test(ore)) {
                    var at = new BlockPos((x << 4) + (i & 15), (chunk.getSectionYFromSectionIndex(index) << 4) + (i >> 8),
                            (z << 4) + (i >> 4 & 15));
                    var drop = MaterialLootTest.primaryDrop(level, at, ore);
                    if (level.dimension().equals(SpaceBody.MOON.surface())) mineMoonOre(level, at, drop);
                    return BuiltInRegistries.BLOCK.getKey(block) + " -> " +
                            BuiltInRegistries.ITEM.getKey(drop) + "@" + x + "," + z;
                }
            }
        }
        return null;
    }
}
