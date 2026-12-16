// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import java.util.concurrent.Future;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.stacks.AEKey;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.helpers.WirelessTerminalMenuHost;
import appeng.items.tools.powered.WirelessTerminalItem;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.gtoceum.core.ae.CardJobs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// Apply after the optional card add-on merges its methods. Leave its filters, costs and submission rules intact.
@Pseudo
@Mixin(value = WirelessTerminalItem.class, priority = 1200, remap = false)
abstract class ExportCardMixin {
    private static final String REQUEST = "ae2ImportExportCard$requestCraftingIfPossible";
    private static final String JOB = "Lappeng/items/tools/powered/WirelessTerminalItem;ae2ImportExportCard$craftingJob:Ljava/util/concurrent/Future;";

    @WrapMethod(method = "ae2ImportExportCard$tickUpgradeCards")
    private void gtoceum$cardTick(ItemStack stack, ServerPlayer player, Level level, IGrid grid,
            WirelessTerminalMenuHost<?> host, Operation<Void> original) {
        CardJobs.tick(stack, player.getUUID(), grid, player.level().getServer().getTickCount(),
                () -> original.call(stack, player, level, grid, host));
    }

    // getRequestedAmount covers inputs a machine has already accepted. A job queued behind a busy
    // or unpowered machine has no such inputs yet, but its final output is already on order.
    @Redirect(method = REQUEST, at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/crafting/ICraftingService;getRequestedAmount(Lappeng/api/stacks/AEKey;)J"))
    private long gtoceum$includeQueuedOrders(ICraftingService crafting, AEKey key) {
        long waiting = crafting.getRequestedAmount(key);
        if (waiting > 0) return waiting;
        for (var cpu : crafting.getCpus()) {
            var job = cpu.getJobStatus();
            if (job != null && key.equals(job.crafting().what())) return job.crafting().amount();
        }
        return 0;
    }

    @Redirect(method = REQUEST, at = @At(value = "FIELD", target = JOB, opcode = Opcodes.GETFIELD))
    private Future<ICraftingPlan> gtoceum$pending(WirelessTerminalItem item, Level level, IGrid grid,
            AEKey key, int amount, IUpgradeInventory upgrades) {
        return CardJobs.get(grid, key, amount);
    }

    @Redirect(method = REQUEST, at = @At(value = "FIELD", target = JOB, opcode = Opcodes.PUTFIELD))
    private void gtoceum$setPending(WirelessTerminalItem item, Future<ICraftingPlan> job, Level level, IGrid grid,
            AEKey key, int amount, IUpgradeInventory upgrades) {
        CardJobs.set(grid, key, amount, job);
    }
}
