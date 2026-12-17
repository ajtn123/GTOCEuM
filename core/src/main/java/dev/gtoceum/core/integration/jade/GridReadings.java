// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/integration/jade/provider/AEGridProvider.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Check ownership and live controller access. Measure device callbacks on demand and count storage mounts per network.
package dev.gtoceum.core.integration.jade;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridNode;
import appeng.me.storage.NetworkStorage;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import dev.gtoceum.core.ae.CoreAE;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

public final class GridReadings {
    private GridReadings() {}

    public static CompoundTag read(ServerPlayer viewer, BlockPos pos, Direction side) {
        var data = new CompoundTag();
        var level = viewer.level();
        if (!level.hasChunkAt(pos)) return data;
        IGridNode node;
        if (level.getBlockEntity(pos) instanceof MetaMachine machine) {
            node = WirelessGrid.inspect(machine, viewer);
        } else {
            var host = GridHelper.getNodeHost(level, pos);
            if (host == null) return data;
            node = host.getGridNode(side);
            if (node == null) {
                // A terminal's front face can be closed to cable connections.
                for (var candidate : Direction.values()) {
                    node = host.getGridNode(candidate);
                    if (node != null) break;
                }
            }
            if (node == null || !node.isActive()) return data;
            var owner = node.getOwningPlayerProfileId();
            if (owner == null) return data;
            if (!viewer.getUUID().equals(owner)) {
                var team = TeamResearch.team(owner);
                if (team == null || !team.equals(TeamResearch.team(viewer.getUUID()))) return data;
            }
            if (!CoreAE.permitsRemoteAccess(node.getGrid(), viewer)) return data;
            data.putInt("nodes", node.getGrid().size());
        }
        if (node == null) return data;
        if (node.getGrid().getStorageService().getInventory() instanceof NetworkStorage storage) {
            data.putInt("mounts", storage.getMountCount());
            data.putLong("changes", storage.getRecentMountChanges());
        }
        long nanos = WirelessGrid.sampleDeviceTime(node);
        if (nanos >= 0) data.putLong("nanos", nanos);
        return data;
    }
}
