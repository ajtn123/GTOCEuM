// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/miner/DigitalMiner.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the native ore miner with framework-limited power and range and no drilling fluid.
// Show the actual work envelope in the range overlay.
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

    @SaveField
    @com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient
    private boolean showRange;
    /** The corner of the mining area with the lowest coordinates, and its width, while the range is shown. */
    @com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient
    private net.minecraft.core.BlockPos areaCorner = net.minecraft.core.BlockPos.ZERO;
    @com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient
    private int areaWidth;
    @com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient
    private int areaTop;

    public boolean isShowRange() { return showRange; }

    public void setShowRange(boolean show) {
        if (isRemote() || showRange == show) return;
        showRange = show;
        getSyncDataHolder().markClientSyncFieldDirty("showRange");
        updateArea();
        setChanged();
    }

    /** The blocks the miner works through, or null while the range is not shown. */
    @org.jetbrains.annotations.Nullable
    public net.minecraft.world.phys.AABB shownArea() {
        if (!showRange || areaWidth <= 0) return null;
        return new net.minecraft.world.phys.AABB(areaCorner.getX(), areaCorner.getY(), areaCorner.getZ(),
                areaCorner.getX() + areaWidth, areaTop, areaCorner.getZ() + areaWidth);
    }

    private void updateArea() {
        if (!showRange || !(getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return;
        var plan = dev.gtoceum.core.api.mining.PhysicalMining.footprint(level, getBlockPos());
        int width = plan == null ? 0 : plan.width();
        int bottom = plan == null ? 0 : Math.min(plan.y(), plan.yAt(plan.end() - 1));
        int top = plan == null ? 0 : bottom + plan.depth();
        var corner = plan == null ? net.minecraft.core.BlockPos.ZERO :
                new net.minecraft.core.BlockPos(plan.x() - plan.radius(), bottom, plan.z() - plan.radius());
        if (corner.equals(areaCorner) && width == areaWidth && top == areaTop) return;
        areaTop = top;
        getSyncDataHolder().markClientSyncFieldDirty("areaTop");
        areaCorner = corner;
        areaWidth = width;
        getSyncDataHolder().markClientSyncFieldDirty("areaCorner");
        getSyncDataHolder().markClientSyncFieldDirty("areaWidth");
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (showRange && getOffsetTimer() % 20 == 0) updateArea();
        });
    }

    @Override public brachy.modularui.screen.ModularPanel<?> buildUI(brachy.modularui.factory.PosGuiData data,
            brachy.modularui.value.sync.PanelSyncManager syncManager, brachy.modularui.screen.UISettings settings) {
        var panel = (com.gregtechceu.gtceu.api.machine.mui.MachineUIPanel) super.buildUI(data, syncManager, settings);
        var range = syncManager.getOrCreateSyncHandler("showRange", brachy.modularui.value.sync.BooleanSyncValue.class,
                () -> new brachy.modularui.value.sync.BooleanSyncValue(this::isShowRange, this::setShowRange).allowC2S());
        panel.getRightConfiguratorPanel().child(new brachy.modularui.widgets.ToggleButton()
                .value(range)
                .overlay(new brachy.modularui.drawable.ItemDrawable(net.minecraft.world.item.Items.SPYGLASS))
                .tooltipDynamic(r -> r.addLine(net.minecraft.network.chat.Component.translatable(
                        "gtoceum_core.miner.range." + (range.getBoolValue() ? "shown" : "hidden"))))
                .tooltipAutoUpdate(true));
        return panel;
    }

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
