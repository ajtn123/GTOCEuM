// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.sun.management.ThreadMXBean;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtIo;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;
import java.util.Arrays;

/** The same silica sol workload fits both generations of Chemical Plant. Timing is diagnostic only. */
public final class ChemistryLoadTest {
    private static final int BATCHES = 16;
    private static final int EMPTY_SEARCHES = 256;
    private static final int TICKS = 100;
    private static final int EU_PER_TICK = 8000;
    private static final int ROUNDS = 4;

    public static void check(GameTestHelper test) {
        var factory = new FactoryLines(test.getLevel());
        WorkableElectricMultiblockMachine plant = factory.startPlant(test.absolutePos(new BlockPos(8, 4, 8)));
        var logic = plant.getRecipeLogic();
        var power = plant.getEnergyContainer();
        sizes("paid", plant);
        // Warm up the energy, inventory, condition and delivery paths on one real charge.
        for (int i = 0; i < 150; i++) {
            power.changeEnergy(power.getEnergyCapacity());
            logic.serverTick();
        }
        FactoryLines.checkProducts(plant, 1);

        var start = Sample.now();
        long energy = 0;
        int ticks = 0;
        for (int batch = 1; batch <= BATCHES; batch++) {
            FactoryLines.supply(plant);
            logic.findAndHandleRecipe();
            test.assertTrue(logic.isWorking(), "The next silica sol charge should start from the supplied feed");
            long charge = 0;
            int tick = 0;
            do {
                power.changeEnergy(power.getEnergyCapacity());
                long before = power.getEnergyStored();
                logic.serverTick();
                charge += before - power.getEnergyStored();
                tick++;
            } while (logic.isWorking() && tick < 150);
            test.assertTrue(!logic.isWorking(), "A paid silica sol charge should finish within 150 ticks");
            FactoryLines.checkProducts(plant, 1 + batch);
            test.assertTrue(charge > 0, "Each additional charge must draw power");
            energy += charge;
            ticks += tick;
        }
        start.report("silica_sol", ticks, energy);
        test.assertTrue(ticks == BATCHES * TICKS && energy == (long) ticks * EU_PER_TICK,
                "The silica sol workload changed time or power");
        sizes("idle", plant);
        start = Sample.now();
        // Time actual empty searches. The idle controller normally sleeps between notifications.
        for (int i = 0; i < EMPTY_SEARCHES; i++) logic.findAndHandleRecipe();
        start.report("empty_search", EMPTY_SEARCHES, 0);
        FactoryLines.checkProducts(plant, 1 + BATCHES);
        test.assertTrue(!logic.isWorking(), "No charge may start from a stale match");
        factoryLoad(test, factory);
        test.succeed();
    }

    /** Two floors of sixteen 5×5×5 Plants. Time only the server thread running the supplied controllers. */
    private static void factoryLoad(GameTestHelper test, FactoryLines factory) {
        var plants = new WorkableElectricMultiblockMachine[32];
        for (int i = 0; i < plants.length; i++) {
            var pos = new BlockPos(5 + 7 * (i % 4), 12 + 8 * (i / 16), 5 + 7 * (i / 4 % 4));
            plants[i] = factory.startPlant(test.absolutePos(pos));
        }
        sizes("factory_paid", plants);
        // The already-paid charge warms every controller. Each measured round then starts with empty feeds.
        var wall = new long[TICKS * ROUNDS];
        long energy = 0;
        Sample start = null;
        for (int round = 0; round <= ROUNDS; round++) {
            if (round == 1) start = Sample.now();
            if (round != 0) {
                for (var plant : plants) {
                    FactoryLines.supply(plant);
                    plant.getRecipeLogic().findAndHandleRecipe();
                }
            }
            for (int tick = 0; tick < TICKS; tick++) {
                long at = System.nanoTime();
                for (var plant : plants) {
                    var power = plant.getEnergyContainer();
                    power.changeEnergy(power.getEnergyCapacity());
                    long before = power.getEnergyStored();
                    plant.getRecipeLogic().serverTick();
                    long spent = before - power.getEnergyStored();
                    if (spent != EU_PER_TICK) test.fail("Plant at " + plant.getBlockPos() + " drew " + spent +
                            " EU on tick " + tick + " of round " + round);
                    if (round != 0) energy += spent;
                }
                if (round != 0) wall[(round - 1) * TICKS + tick] = System.nanoTime() - at;
            }
            for (var plant : plants) {
                FactoryLines.checkProducts(plant, round + 1);
                test.assertTrue(!plant.getRecipeLogic().isWorking(), "An empty Plant retained a finished charge");
            }
        }
        start.report("factory_32", wall.length * plants.length, energy);
        Arrays.sort(wall);
        GtoceumCore.LOGGER.info("Chemistry 32-Plant steps={} medianNs={} p95Ns={} maxNs={}",
                wall.length, (wall[wall.length / 2 - 1] + wall[wall.length / 2]) / 2,
                wall[wall.length * 95 / 100 - 1], wall[wall.length - 1]);
        sizes("factory_idle", plants);
        start = Sample.now();
        for (int tick = 0; tick < TICKS; tick++) {
            for (var plant : plants) {
                var power = plant.getEnergyContainer();
                long before = power.getEnergyStored();
                plant.getRecipeLogic().serverTick();
                if (power.getEnergyStored() != before) test.fail("An idle controller drew power");
            }
        }
        start.report("factory_idle", TICKS * plants.length, 0);
        for (var plant : plants) FactoryLines.checkProducts(plant, 1 + ROUNDS);
    }

    static void sizes(String state, WorkableElectricMultiblockMachine... hosts) {
        var lookup = hosts[0].getLevel().registryAccess();
        try (var sink = new DataOutputStream(OutputStream.nullOutputStream())) {
            long sync = 0;
            for (var host : hosts) {
                NbtIo.write(host.saveWithoutMetadata(lookup), sink);
                sync += host.getUpdateTag(lookup).getByteArray("data").orElseThrow().length;
            }
            GtoceumCore.LOGGER.info("Chemistry {} saveBytes={} initialSyncBytes={}", state, sink.size(), sync);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The optional HotSpot counters are per server thread. Unsupported counters are reported as -1. */
    record Sample(long wall, long cpu, long allocated) {
        private static final java.lang.management.ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();

        static Sample now() {
            long cpu = THREADS.isCurrentThreadCpuTimeSupported() && THREADS.isThreadCpuTimeEnabled()
                    ? THREADS.getCurrentThreadCpuTime() : -1;
            long allocated = THREADS instanceof ThreadMXBean bean && bean.isThreadAllocatedMemorySupported()
                    && bean.isThreadAllocatedMemoryEnabled() ? bean.getCurrentThreadAllocatedBytes() : -1;
            return new Sample(System.nanoTime(), cpu, allocated);
        }

        void report(String operation, int calls, long energy) {
            var end = now();
            GtoceumCore.LOGGER.info("Chemistry {} calls={} EU={} wallNs={} cpuNs={} allocatedBytes={}",
                    operation, calls, energy, end.wall - wall, cpu < 0 ? -1 : end.cpu - cpu,
                    allocated < 0 ? -1 : end.allocated - allocated);
        }
    }
}
