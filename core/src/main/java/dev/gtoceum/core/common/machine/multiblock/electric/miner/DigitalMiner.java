// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/miner/DigitalMiner.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the native ore miner with framework-limited power and range and no drilling fluid.
package dev.gtoceum.core.common.machine.multiblock.electric.miner;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import net.minecraft.world.item.ItemStack;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.LargeMinerMachine;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.gregtechceu.gtceu.utils.GTUtil;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import net.minecraft.world.InteractionResult;

public final class DigitalMiner extends LargeMinerMachine implements DigitalMining {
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

    @Override public int batchSize() { return 4 << getEnergyTier(); }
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
    private final TierCasings framework = new TierCasings(GTORecipeDataKeys.INTEGRAL_FRAMEWORK_TIER);
    private int radius = 8;

    public DigitalMiner(BlockEntityCreationInfo info) {
        super(info, GTValues.LV, 40, 16, 0, 0);
    }

    @Override public void formStructure(String name) {
        super.formStructure(name);
        framework.read(getPatternState(name));
        radius = 8 << Math.min(4, getEnergyTier());
        getRecipeLogic().setVoltageTier(getEnergyTier());
        if (getRecipeLogic().getCurrentRadius() > radius) getRecipeLogic().setCurrentRadius(radius);
    }

    @Override public int getEnergyTier() {
        if (energyContainer == null || framework == null) return 0;
        return Math.min(framework.getTier(GTORecipeDataKeys.INTEGRAL_FRAMEWORK_TIER),
                GTUtil.getFloorTierByVoltage(energyContainer.getInputVoltage()));
    }

    @Override public InteractionResult onScrewdriverClick(ExtendedUseOnContext context) {
        var result = super.onScrewdriverClick(context);
        if (getRecipeLogic().getCurrentRadius() > radius) getRecipeLogic().setCurrentRadius(radius);
        return result;
    }

    @Override public boolean drainInput(boolean simulate) {
        if (energyContainer == null || !isFormed()) return false;
        long stored = energyContainer.getEnergyStored();
        long cost = getRecipeLogic().resolveEnchantmentCost(GTValues.VA[getEnergyTier()], stored);
        if (cost <= 0 || stored < cost) return false;
        if (!simulate) energyContainer.changeEnergy(-cost);
        return true;
    }
}
