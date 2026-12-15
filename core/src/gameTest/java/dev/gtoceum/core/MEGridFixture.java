// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.api.networking.*;
import appeng.core.definitions.AEBlocks;
import appeng.me.Grid;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import net.minecraft.server.level.ServerLevel;

/** Synchronous fixtures advance the real AE pathing and energy services before exercising GT logic. */
public final class MEGridFixture {
    public static IGridNode node(IGridConnectedMachine machine) {
        var managed = machine.getMainNode();
        if (!managed.isReady()) managed.create(machine.self().getLevel(), machine.self().getBlockPos());
        return managed.getNode();
    }

    public static void boot(IGridNode node) {
        var grid = (Grid) node.getGrid();
        for (int i = 0; i < 100; i++) {
            grid.onServerStartTick();
            grid.onServerEndTick();
        }
    }

    public static IGridNode power(ServerLevel level, IGridConnectedMachine machine) {
        var node = node(machine);
        var pos = machine.self().getBlockPos();
        var block = AEBlocks.CREATIVE_ENERGY_CELL.block();
        var cell = (appeng.blockentity.networking.CreativeEnergyCellBlockEntity)
                block.newBlockEntity(pos, block.defaultBlockState());
        var supply = GridHelper.createManagedNode(cell, (owner, changed) -> {})
                .addService(appeng.api.networking.energy.IAEPowerStorage.class, cell);
        supply.create(level, pos);
        GridHelper.createConnection(node, supply.getNode());
        boot(node);
        if (!node.isActive()) throw new IllegalStateException("ME test grid did not boot");
        return node;
    }

    public static IGridConnection join(IGridNode root, IGridConnectedMachine machine) {
        var other = node(machine);
        var link = other.getGrid() == root.getGrid() ? null : GridHelper.createConnection(root, other);
        boot(root);
        return link;
    }
}
