// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/item/TravelStaffBehavior.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a saved travel anchor or a short line-of-sight jump. Charge for successful travel only.
package dev.gtoceum.core.common.item;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.item.component.ElectricStats;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import dev.gtoceum.core.common.machine.noenergy.TravelAnchorMachine;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public final class TravelStaffBehavior extends ElectricStats {
    private static final long COST = 128;
    public TravelStaffBehavior() { super(80000, GTValues.LV, true, false); }

    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown() ||
                !(MetaMachine.getMachine(context.getLevel(), context.getClickedPos()) instanceof TravelAnchorMachine anchor))
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) {
            boolean saved = TravelAnchorMachine.save(server, stack, anchor);
            player.sendOverlayMessage(Component.translatable("gtoceum_core.anchor." + (saved ? "recorded" : "failed")));
        }
        return InteractionResult.SUCCESS;
    }

    @Override public InteractionResult use(ItemStack stack, Level level, Player user, InteractionHand hand) {
        if (!(user instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
        var battery = GTCapabilityHelper.getElectricItem(stack);
        if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;
        if (battery == null || battery.discharge(COST, GTValues.LV, true, false, true) < COST) {
            player.sendOverlayMessage(Component.translatable("gtoceum_core.anchor.power"));
            return InteractionResult.FAIL;
        }
        boolean success;
        if (player.isShiftKeyDown()) {
            var hit = player.pick(24, 1, false);
            success = hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
                    && block.getDirection() == net.minecraft.core.Direction.UP
                    && TravelAnchorMachine.land(player, block.getBlockPos().above());
        } else success = TravelAnchorMachine.staffTrip(player, stack);
        if (!success) {
            player.sendOverlayMessage(Component.translatable("gtoceum_core.anchor.failed"));
            return InteractionResult.FAIL;
        }
        battery.discharge(COST, GTValues.LV, true, false, false);
        player.getCooldowns().addCooldown(stack, 5);
        return InteractionResult.SUCCESS;
    }
}
