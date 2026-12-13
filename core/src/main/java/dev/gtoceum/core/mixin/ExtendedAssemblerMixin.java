// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.util.inv.AppEngInternalInventory;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ExtendedAE 1.1.1 can accept an impossible job and sleep forever with a full crafting grid. */
@Pseudo
@Mixin(targets = "com.glodblock.github.extendedae.common.me.CraftingThread", remap = false)
abstract class ExtendedAssemblerMixin {
    @Shadow @Final protected AEBaseBlockEntity host;
    @Shadow @Final protected AppEngInternalInventory gridInv;
    @Shadow protected boolean forcePlan;
    @Shadow protected IMolecularAssemblerSupportedPattern myPlan;
    @Shadow protected abstract boolean hasMats();
    @Shadow protected abstract void reset();

    @Inject(method = "acceptJob", at = @At("HEAD"), cancellable = true)
    private void gtoceum$validateInputs(IPatternDetails details, KeyCounter[] inputs, Direction direction,
            CallbackInfoReturnable<Boolean> result) {
        if (!(details instanceof IMolecularAssemblerSupportedPattern pattern) || !gridInv.isEmpty()) return;
        // Simulate on detached counters. A failed push must leave the caller's inputs available to another machine.
        var copy = new KeyCounter[inputs.length];
        for (int i = 0; i < inputs.length; ++i) {
            copy[i] = new KeyCounter();
            copy[i].addAll(inputs[i]);
        }
        var slots = NonNullList.withSize(9, ItemStack.EMPTY);
        pattern.fillCraftingGrid(copy, slots::set);
        for (var counter : copy) {
            counter.removeZeros();
            if (!counter.isEmpty()) {
                result.setReturnValue(false);
                return;
            }
        }
        if (pattern.assemble(CraftingInput.of(3, 3, slots), host.getLevel()).isEmpty()) {
            result.setReturnValue(false);
        }
    }

    @WrapMethod(method = "recalculatePlan")
    private void gtoceum$recoverSavedJob(Operation<Void> original) {
        boolean restoring = forcePlan && myPlan == null && host.getLevel() != null;
        original.call();
        if (restoring && !gridInv.isEmpty() && (myPlan == null || !hasMats())) {
            // ExtendedAE's reset queues the held ingredients for ejection through its ordinary output.
            reset();
        }
    }
}
