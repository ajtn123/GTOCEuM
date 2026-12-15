// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/miner/SingleDigitalMiner.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Run the tiered area through native mining, inventory and tool handling.
package dev.gtoceum.core.common.machine.multiblock.electric.miner;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import net.minecraft.world.item.ItemStack;
import com.gregtechceu.gtceu.common.machine.electric.MinerMachine;

public final class SingleDigitalMiner extends MinerMachine implements DigitalMining {
    @SaveField private int fluidMode;
    @SaveField private ItemStack fluidFilter = ItemStack.EMPTY;
    @SaveField private final NotifiableFluidTank harvested = attachTrait(new NotifiableFluidTank(4, 64000, IO.OUT));

    @Override public int fluidMode() { return fluidMode; }
    @Override public ItemStack fluidFilter() { return fluidFilter; }
    @Override public NotifiableFluidTank harvested() { return harvested; }
    @Override public void configureFluid(int mode, ItemStack filterStack) {
        fluidMode = mode;
        fluidFilter = filterStack;
        getRecipeLogic().resetArea(false);
        setChanged();
    }

    @com.gregtechceu.gtceu.api.sync_system.annotations.SaveField
    @com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient
    private net.minecraft.world.item.ItemStack filter = net.minecraft.world.item.ItemStack.EMPTY;

    @Override public int batchSize() { return 1 << (getTier() - 1); }
    @Override public net.minecraft.world.item.ItemStack miningFilter() { return filter; }
    @Override public void miningFilter(net.minecraft.world.item.ItemStack stack) {
        filter = stack;
        getSyncDataHolder().markClientSyncFieldDirty("filter");
        getRecipeLogic().resetArea(false);
        setChanged();
    }

    @Override public net.minecraft.world.InteractionResult onUse(com.gregtechceu.gtceu.utils.ExtendedUseOnContext context) {
        var result = exchangeFilter(context);
        return result == net.minecraft.world.InteractionResult.PASS ? super.onUse(context) : result;
    }

    @Override public void modifyDrops(java.util.List<net.minecraft.world.item.ItemStack> drops) {
        super.modifyDrops(drops);
        if (!filter.isEmpty()) drops.add(filter.copy());
        if (!fluidFilter.isEmpty()) drops.add(fluidFilter.copy());
    }
    public SingleDigitalMiner(BlockEntityCreationInfo info, int tier) {
        super(info, tier, 20, 8 << tier, 0);
    }
}
