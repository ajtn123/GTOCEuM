// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/item/DroneBehavior.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Simulate deployment around the carrier using loaded chunks and team-owned maintenance hatches.
package dev.gtoceum.core.common.item;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.item.component.ElectricStats;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.MaintenanceHatchPartMachine;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

public final class MaintenanceDrone extends ElectricStats {
    private static final String ACTIVE = "gtoceum_deployed";
    private final int range;

    public MaintenanceDrone(int tier) {
        super(100000L << (tier * 2), tier, true, false);
        range = switch (tier) {
            case GTValues.HV -> 32;
            case GTValues.EV -> 96;
            case GTValues.IV -> 288;
            default -> throw new IllegalArgumentException("Drone tier " + tier);
        };
    }

    private static boolean deployed(ItemStack drone) {
        return drone.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr(ACTIVE, false);
    }

    @Override public InteractionResult use(ItemStack stack, Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            boolean launch = !deployed(stack);
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                if (launch) tag.putBoolean(ACTIVE, true);
                else tag.remove(ACTIVE);
            });
            player.sendOverlayMessage(Component.translatable(launch ? "gtoceum_core.drone.launch" :
                    "gtoceum_core.drone.recall", range));
        }
        return InteractionResult.SUCCESS;
    }

    @Override public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        if (!(entity instanceof ServerPlayer player) || player.isSpectator() || !player.isAlive() || !deployed(stack)) return;
        var battery = GTCapabilityHelper.getElectricItem(stack);
        long cost = GTValues.VA[tier];
        if (battery == null || !battery.canUse(cost)) return;
        var origin = player.blockPosition();
        int radius = range / 16, side = radius * 2 + 1;
        int index = (int) Math.floorMod(level.getGameTime(), side * side);
        var chunk = level.getChunkSource().getChunkNow((origin.getX() >> 4) + index % side - radius,
                (origin.getZ() >> 4) + index / side - radius);
        if (chunk == null) return;
        var team = TeamResearch.team(player.getUUID());
        if (team == null) return;
        for (var pos : chunk.getBlockEntities().keySet()) {
            if (origin.distSqr(pos) > range * range ||
                    !(MetaMachine.getMachine(level, pos) instanceof MaintenanceHatchPartMachine hatch) ||
                    !hatch.hasMaintenanceProblems() || !team.equals(TeamResearch.team(hatch.getOwnerUUID()))) continue;
            if (battery.discharge(cost, tier, true, false, false) != cost) return;
            hatch.setMaintenanceProblems((byte) 63);
            hatch.setChanged();
            return;
        }
    }
}
