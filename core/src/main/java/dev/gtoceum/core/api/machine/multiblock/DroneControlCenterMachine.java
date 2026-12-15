// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.MaintenanceHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.MufflerPartMachine;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.machine.multiblock.part.DroneHatchPartMachine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Sweep loaded chunks incrementally, charging the drone only for a completed service. */
public final class DroneControlCenterMachine extends ElectricMultiblockMachine {
    private int cursor;
    private long nextDispatch;

    public DroneControlCenterMachine(BlockEntityCreationInfo info) { super(info); }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (isFormed() && isWorkingEnabled() && getLevel().getGameTime() >= nextDispatch) dispatch();
        });
    }

    public void dispatch() {
        if (!(getLevel() instanceof ServerLevel level)) return;
        var team = TeamResearch.team(getOwnerUUID());
        if (team == null) return;
        DroneHatchPartMachine hangar = null;
        ItemBusPartMachine output = null;
        for (var part : getParts()) {
            if (part instanceof DroneHatchPartMachine hatch) hangar = hatch;
            else if (part instanceof ItemBusPartMachine bus) output = bus;
        }
        if (hangar == null) return;
        var storage = hangar.getInventory().storage;
        for (int i = 0; i < storage.getSlots(); i++) {
            ItemStack drone = storage.getStackInSlot(i);
            int range = drone.is(GTOItems.HV_DRONE.get()) ? 64 : drone.is(GTOItems.EV_DRONE.get()) ? 256 :
                    drone.is(GTOItems.IV_DRONE.get()) ? 512 : 0;
            if (range == 0) continue;
            var battery = GTCapabilityHelper.getElectricItem(drone);
            if (battery == null || battery.getTier() > hangar.getTier()) continue;
            int tier = battery.getTier();
            long cost = GTValues.VA[tier];
            if (battery.discharge(cost, tier, true, false, true) != cost) continue;
            int radius = range / 16;
            int side = 2 * radius + 1;
            var origin = getBlockPos();
            for (int n = 0; n < 1 << (tier - GTValues.HV); n++) {
                int index = Math.floorMod(cursor++, side * side);
                var chunk = level.getChunkSource().getChunkNow((origin.getX() >> 4) + index % side - radius,
                        (origin.getZ() >> 4) + index / side - radius);
                if (chunk == null) continue;
                for (var pos : chunk.getBlockEntities().keySet()) {
                    if (origin.distSqr(pos) > range * range) continue;
                    var machine = MetaMachine.getMachine(level, pos);
                    if (machine == null || !team.equals(TeamResearch.team(machine.getOwnerUUID()))) continue;
                    if (machine instanceof MaintenanceHatchPartMachine hatch && hatch.hasMaintenanceProblems()) {
                        hatch.setMaintenanceProblems((byte) 63);
                    } else if (machine instanceof MufflerPartMachine muffler && output != null) {
                        var source = muffler.getInventory();
                        int slot = 0;
                        while (slot < source.getSlots() && source.getStackInSlot(slot).isEmpty()) slot++;
                        if (slot == source.getSlots()) continue;
                        var stack = source.extractItem(slot, 64, true);
                        var target = output.getInventory().storage;
                        if (stack.isEmpty() || !ItemHandlerHelper.insertItemStacked(target, stack, true).isEmpty()) continue;
                        ItemHandlerHelper.insertItemStacked(target, source.extractItem(slot, stack.getCount(), false), false);
                        muffler.setChanged();
                    } else continue;
                    battery.discharge(cost, tier, true, false, false);
                    hangar.setChanged();
                    machine.setChanged();
                    nextDispatch = level.getGameTime() + (80 >> (tier - GTValues.HV));
                    return;
                }
            }
            return;
        }
    }
}
