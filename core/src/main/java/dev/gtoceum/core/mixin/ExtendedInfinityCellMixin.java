// SPDX-License-Identifier: MIT
package dev.gtoceum.core.mixin;

import appeng.api.stacks.AEKey;
import appeng.api.storage.cells.StorageCell;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/** ExtendedAE's fixed-resource cells predate the fork's I/O-port infinity guard. */
@Pseudo
@Mixin(targets = "com.glodblock.github.extendedae.common.inventory.InfinityCellInventory", remap = false)
abstract class ExtendedInfinityCellMixin implements StorageCell {
    @Shadow @Final private AEKey record;

    @Override public boolean isInfinite() { return true; }
    @Override public boolean isInfinite(AEKey what) { return record.equals(what); }
}
