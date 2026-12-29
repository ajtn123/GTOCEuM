// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEBlocks;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.VaultTest;
import dev.gtoceum.core.api.pattern.PlantRecoveryTest;
import dev.gtoceum.core.common.data.machines.MultiBlockG;
import dev.gtoceum.core.common.machine.multiblock.part.MEStorageHatch;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;

import java.util.UUID;

/** Open the same disposable save in a second JVM. Never replace the saved machines during verification. */
final class FactoryRestart {
    private static final UUID OWNER = UUID.fromString("f2151889-3ff4-4f66-b008-811c45f86ddb");
    private static final BlockPos TOWER = new BlockPos(517, 260, 518);
    private static final BlockPos VAULT = new BlockPos(524, 260, 518);
    private static final BlockPos PLANT = new BlockPos(616, 264, 616);

    static void load(ServerLevel level) {
        dev.gtoceum.core.ae.AssemblerTest.load(level);
        level.setChunkForced(32, 32, true);
        level.getChunk(32, 32);
        level.setChunkForced(38, 38, true);
        level.getChunk(38, 38);
    }

    static void place(ServerLevel level) {
        load(level);
        dev.gtoceum.core.ae.AssemblerTest.place(level);
        PlantRecoveryTest.prepare(level, PLANT);
        if (!MachinePortTest.buildTower(level, TOWER, OWNER).isFormed() ||
                !VaultTest.build(level, VAULT, MultiBlockG.GENERAL_VAULT.get()).isFormed())
            throw new IllegalStateException("Restart fixtures did not form");
        level.setBlockAndUpdate(TOWER.below(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        level.setBlockAndUpdate(VAULT.south(3), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
    }

    static void verify(ServerLevel level, boolean restart) {
        dev.gtoceum.core.integration.ftb.QuestPersistence.verify(level, restart);
        dev.gtoceum.core.ae.AssemblerTest.restart(level, restart);
        dev.gtoceum.core.ArrayTest.restart(level, restart);
        PlantRecoveryTest.verify(level, PLANT, restart);
        if (restart) level.setChunkForced(38, 38, false);
        var sphere = DysonSphere.get(level);
        var expectedSphere = new DysonSphere.State(257, 72);
        if (restart) {
            if (!sphere.state(level).equals(expectedSphere))
                throw new IllegalStateException("Dyson launches or damage changed across dedicated-server restart: " +
                        sphere.state(level));
            // Exercise the post-restart repair rule and confirm the restored sphere can produce power.
            var repaired = sphere.state(level).launch(1);
            if (!repaired.equals(new DysonSphere.State(257, 0)) || repaired.power() <= 0)
                throw new IllegalStateException("Restored Dyson sphere did not repair and resume production: " + repaired);
            sphere.update(level, repaired);
        } else {
            sphere.update(level, expectedSphere);
        }
        var node = ((com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine) MetaMachine.getMachine(level, TOWER)).getMainNode().getNode();
        long tick = level.getGameTime();
        if (WirelessGrid.transfer(node, GTValues.LV, 2176, !restart, tick) != 2176 ||
                restart && WirelessGrid.transfer(node, GTValues.LV, 1, false, tick + 1) != 0)
            throw new IllegalStateException("Tower ownership, charge or reconnection failed");
        var hatch = (MEStorageHatch) MetaMachine.getMachine(level, VAULT.south(2));
        if (hatch == null || !hatch.isOnline()) throw new IllegalStateException("Vault is offline");
        var store = hatch.getMainNode().getGrid().getStorageService().getInventory();
        var key = AEItemKey.of(Items.COPPER_INGOT);
        var water = AEFluidKey.of(Fluids.WATER);
        var mode = Actionable.MODULATE;
        var source = IActionSource.empty();
        if (restart) {
            if (store.extract(key, Long.MAX_VALUE, mode, source) != 19200 ||
                    store.extract(water, Long.MAX_VALUE, mode, source) != 800000)
                throw new IllegalStateException("Vault changed contents across restart");
            level.setChunkForced(32, 32, false);
        } else if (store.insert(key, 19200, mode, source) != 19200 ||
                store.insert(water, Long.MAX_VALUE, mode, source) != 800000)
            throw new IllegalStateException("Vault refused mixed payload");
    }
}
