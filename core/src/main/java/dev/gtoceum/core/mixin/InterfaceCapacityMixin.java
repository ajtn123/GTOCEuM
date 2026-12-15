// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.util.ConfigInventory;
import dev.gtoceum.core.ae.TieredInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ConfigInventory.class, remap = false)
abstract class InterfaceCapacityMixin implements TieredInterface.Capacity {
    @Unique private long gtoceum$scale;
    @Override public void gtoceum$setMultiplier(long multiplier) { gtoceum$scale = multiplier; }

    @Inject(method = "getMaxAmount", at = @At("HEAD"), cancellable = true)
    private void gtoceum$stock(AEKey key, CallbackInfoReturnable<Long> result) {
        if (gtoceum$scale > 0 && key instanceof AEItemKey item)
            result.setReturnValue(Math.min(((ConfigInventory) (Object) this).getCapacity(key.getType()),
                    item.getMaxStackSize() * gtoceum$scale));
    }
}
