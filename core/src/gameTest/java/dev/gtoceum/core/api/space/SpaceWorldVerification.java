// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.block.OreBlock;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.data.worldgen.bedrockfluid.BedrockFluidVeinSavedData;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.FluidDrillMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.MachinePortTest;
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
                int checked = 0;
                for (var body : SpaceBody.values()) {
                    if (body == SpaceBody.EARTH || body == SpaceBody.SATURN_RING || !body.installed()) continue;
                    var level = server.submit(() -> server.getLevel(body.surface())).join();
                    if (level == null) {
                        failures.add("Missing dimension " + body);
                        continue;
                    }
                    String fluid = server.submit(() -> fluid(level)).join();
                    String ore = body == SpaceBody.SOLAR_SURFACE ? "n/a" : null;
                    int grid = ConfigHolder.INSTANCE.worldgen.oreVeins.oreVeinGridSize;
                    for (int i = 0; i < 16 && ore == null; i++) {
                        int x = (i % 4) * grid, z = (i / 4) * grid;
                        ore = server.submit(() -> ore(level, body, x, z)).join();
                    }
                    GtoceumCore.LOGGER.info("Space sample {} ore={} fluid={}", body, ore, fluid);
                    if (ore == null || fluid == null) failures.add(body + " ore=" + ore + " fluid=" + fluid);
                    checked++;
                }
                if (checked != (SpaceBody.MARS.installed() ? 13 : 12)) failures.add("Checked " + checked + " worlds");
                server.submit(() -> SpaceTravelTest.flight(server.overworld(), server.getLevel(SpaceBody.MOON.surface()))).join();
                server.submit(() -> StationTest.verify(server.overworld(), server.getLevel(SpaceBody.EARTH.orbit()))).join();
                var moon = server.submit(() -> server.getLevel(SpaceBody.MOON.surface())).join();
                // Allow AE2 to discover the drive, power its grid and tick the bus.
                try {
                    var check = server.submit(() -> StationTest.connectDrive(moon)).join();
                    int end = server.submit(server::getTickCount).join() + 100;
                    while (server.submit(server::getTickCount).join() < end) {
                        java.util.concurrent.locks.LockSupport.parkNanos(100_000_000);
                    }
                    server.submit(check).join();
                } finally {
                    server.submit(() -> moon.setChunkForced(0, 0, false)).join();
                }
                if (failures.isEmpty()) GtoceumCore.LOGGER.info("Space worlds passed");
                else GtoceumCore.LOGGER.error("Space worlds failed {}", failures);
            } catch (RuntimeException ex) {
                GtoceumCore.LOGGER.error("Space worlds failed", ex);
            } finally {
                server.halt(false);
            }
        });
    }

    private static String fluid(ServerLevel level) {
        var data = BedrockFluidVeinSavedData.getOrCreate(level);
        var deposit = data.getFluidVeinWorldEntry(0, 0);
        var pos = new BlockPos(8, level.getMaxY() - 16, 8);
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
        // GTOBedrockFluids has no Glacio deposit. Check that other worlds' definitions do not leak in.
        if (level.dimension() == SpaceBody.GLACIO.surface()) {
            if (logic.isWorking() || !output.isEmpty()) throw new IllegalStateException("Glacio rig found fluid");
            return deposit == null || deposit.getDefinition() == null ? "n/a" : null;
        }
        if (deposit == null || deposit.getDefinition() == null) return null;
        var def = deposit.getDefinition().value();
        int yield = data.getFluidYield(0, 0);
        if (!def.dimensionFilter.contains(level.dimension()) || yield < def.getMinimumYield() ||
                yield > def.getMaximumYield() || data.getFluidInChunk(0, 0) != def.getStoredFluid()) return null;
        if (!logic.isWorking()) throw new IllegalStateException("Idle fluid rig in " + level.dimension());
        for (int tick = 0; tick < 20; tick++) logic.serverTick();
        var fluid = output.getFluidInTank(0);
        if (fluid.getFluid() != def.getStoredFluid() || fluid.getAmount() != yield || input.getEnergyStored() != 0)
            throw new IllegalStateException("Fluid rig in " + level.dimension() + " produced " + fluid +
                    " expected " + yield + " with remaining EU " + input.getEnergyStored());
        return BuiltInRegistries.FLUID.getKey(fluid.getFluid()) + "@" + fluid.getAmount();
    }

    private static String ore(ServerLevel level, SpaceBody body, int x, int z) {
        var chunk = level.getChunk(x, z);
        for (var section : chunk.getSections()) {
            if (!section.maybeHas(state -> state.getBlock() instanceof OreBlock)) continue;
            for (int i = 0; i < 4096; i++) {
                var block = section.getBlockState(i & 15, i >> 8, (i >> 4) & 15).getBlock();
                if (!(block instanceof OreBlock ore)) continue;
                boolean matches = body == SpaceBody.BARNARDA_C ? ore.tagPrefix == TagPrefix.ore.get() :
                        ore.tagPrefix == PlanetaryOres.prefix(body) ||
                        body == SpaceBody.GLACIO && ore.tagPrefix == TagPrefix.oreDeepslate.get();
                if (matches) return BuiltInRegistries.BLOCK.getKey(block) + "@" + x + "," + z;
            }
        }
        return null;
    }
}
