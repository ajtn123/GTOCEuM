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

/** The same silica sol workload fits both generations of Chemical Plant. Timing is diagnostic only. */
public final class ChemistryLoadTest {
    private static final int BATCHES = 16;
    private static final int EMPTY_SEARCHES = 256;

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
        sizes("idle", plant);
        start = Sample.now();
        // Time actual empty searches. The idle controller normally sleeps between notifications.
        for (int i = 0; i < EMPTY_SEARCHES; i++) logic.findAndHandleRecipe();
        start.report("empty_search", EMPTY_SEARCHES, 0);
        FactoryLines.checkProducts(plant, 1 + BATCHES);
        test.assertTrue(!logic.isWorking(), "No charge may start from a stale match");
        test.succeed();
    }

    static void sizes(String state, WorkableElectricMultiblockMachine host) {
        var lookup = host.getLevel().registryAccess();
        try (var sink = new DataOutputStream(OutputStream.nullOutputStream())) {
            NbtIo.write(host.saveWithoutMetadata(lookup), sink);
            var update = host.getUpdateTag(lookup).getByteArray("data").orElseThrow();
            GtoceumCore.LOGGER.info("Chemistry {} saveBytes={} initialSyncBytes={}", state, sink.size(), update.length);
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
