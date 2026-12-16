// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import appeng.api.upgrades.TransferSpeed;
import appeng.blockentity.storage.IOPortBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** ExtendedAE 1.1.1 calculates its own long budget immediately before fetching the grid. */
@Pseudo
@Mixin(targets = "com.glodblock.github.extendedae.common.tileentities.TileExIOPort", remap = false)
abstract class ExtendedIOPortMixin {
    @ModifyVariable(method = "tickingRequest", ordinal = 0, at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/IManagedGridNode;getGrid()Lappeng/api/networking/IGrid;"))
    private long gtoceum$transferBudget(long original) {
        var speed = TransferSpeed.of(((IOPortBlockEntity) (Object) this).getUpgrades());
        return speed.operations(cards -> cards == 0 ? 2048L : 2048L << (2 * cards - 1));
    }
}
