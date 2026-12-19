// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6:
// src/main/java/com/gtocore/common/forge/ForgeCommonEvent.java (the raw vacuum tube on a vacuum machine)
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core into a handler of its own.
package dev.gtoceum.core.common.forge;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.machine.feature.IVacuumMachine;
import dev.gtoceum.core.common.data.GTOItems;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.data.GTItems;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Sneak-using a raw vacuum tube on a machine that gives a vacuum seals it into a vacuum tube. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class RawVacuumTubeHandler {

    private RawVacuumTubeHandler() {}

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        var stack = event.getItemStack();
        if (!stack.is(GTOItems.RAW_VACUUM_TUBE.get()) || !player.isShiftKeyDown()) return;
        var level = event.getLevel();
        var pos = event.getPos();
        if (!(MetaMachine.getMachine(level, pos) instanceof IVacuumMachine vacuum) || vacuum.getVacuumTier() <= 0) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!level.isClientSide()) {
            stack.shrink(1);
            level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5,
                     GTItems.VACUUM_TUBE.asStack()));
        }
    }
}
