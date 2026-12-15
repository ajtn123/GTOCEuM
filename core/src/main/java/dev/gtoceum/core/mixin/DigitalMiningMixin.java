// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import com.gregtechceu.gtceu.api.capability.IMiner;
import com.gregtechceu.gtceu.common.machine.trait.miner.MinerLogic;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.gtoceum.core.common.machine.multiblock.electric.miner.DigitalMining;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.LinkedList;

/** Only the two digital miners repeat GregTech's private queue operation. Leave loot and output simulation to GT. */
@Mixin(value = MinerLogic.class, remap = false)
abstract class DigitalMiningMixin {
    @Shadow @Final private LinkedList<BlockPos> blocksToMine;
    @Shadow public abstract IMiner getRLMachine();
    @Unique private boolean gtoceum$repeating;

    @WrapMethod(method = "serverTick")
    private void gtoceum$batch(Operation<Void> tick) {
        if (!(getRLMachine() instanceof DigitalMining miner)) {
            tick.call();
            return;
        }
        int remaining = miner.batchSize();
        try {
            do {
                var first = blocksToMine.peek();
                tick.call();
                // A scan, blocked output, pipe movement or incomplete cooldown ends this tick.
                if (first == null || blocksToMine.isEmpty() || first.equals(blocksToMine.peek()) ||
                        first.getY() != blocksToMine.getFirst().getY()) break;
                gtoceum$repeating = true;
            } while (--remaining > 0);
        } finally {
            gtoceum$repeating = false;
        }
    }

    @WrapOperation(method = {"serverTick", "checkCanMine"}, at = @At(value = "INVOKE",
            target = "Lcom/gregtechceu/gtceu/api/capability/IMiner;drainInput(Z)Z"))
    private boolean gtoceum$singleDebit(IMiner machine, boolean simulate, Operation<Boolean> original) {
        return gtoceum$repeating || original.call(machine, simulate);
    }

    @Inject(method = "mineAndInsertItems", at = @At("HEAD"), cancellable = true)
    private void gtoceum$checkOre(NonNullList<ItemStack> drops, ServerLevel level, CallbackInfo ci) {
        if (getRLMachine() instanceof DigitalMining miner &&
                !miner.acceptsOre(level.getBlockState(blocksToMine.getFirst()).getBlock().asItem().getDefaultInstance())) {
            blocksToMine.removeFirst();
            ci.cancel();
        }
    }
}
