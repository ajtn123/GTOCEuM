// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/water/WaterPurificationPlantMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's electric multiblock with its custom recipe
//   logic. GTOLib's wireless interactor is replaced by a search of the formed units within 32 blocks whose owner is
//   the plant's or in its team. As there, a unit belongs to one plant.
// - The link range shows as a sphere around the plant until it is switched off.
package dev.gtoceum.core.common.machine.multiblock.water;

import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.SyncedText;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.common.data.GTOMaterials;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IDataInfoProvider;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanelBuilder;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.common.item.behavior.PortableScannerBehavior;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;

import brachy.modularui.api.widget.IWidget;
import brachy.modularui.drawable.ItemDrawable;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.BooleanSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.ToggleButton;
import it.unimi.dsi.fastutil.objects.Object2BooleanRBTreeMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanSortedMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * The Water Purification Plant: every 2 minutes it runs a cycle that powers the purification units linked to it. Each
 * idle unit prepares a recipe from its hatches, the most demanding units first, while the plant's voltage lasts; the
 * plant draws their energy together and finishes their recipes with its cycle.
 */
public final class WaterPurificationPlantMachine extends ElectricMultiblockMachine
                                                 implements CustomRecipeLogic.Holder, IOwnRecipeModifier,
                                                 IDataInfoProvider {

    public static final int DURATION = 2400;
    public static final double LINK_RANGE = 32;
    public static final String INSUFFICIENT_ENERGY_BUFFER = "gtoceum_core.idle_reason.insufficient_energy_buffer";

    /** The purified water grades, 1 to 8, as index 0 to 7. */
    public static Fluid grade(int grade) {
        return switch (grade) {
            case 1 -> GTOMaterials.FilteredSater.getFluid();
            case 2 -> GTOMaterials.OzoneWater.getFluid();
            case 3 -> GTOMaterials.FlocculentWater.getFluid();
            case 4 -> GTOMaterials.PHNeutralWater.getFluid();
            case 5 -> GTOMaterials.ExtremeTemperatureWater.getFluid();
            case 6 -> GTOMaterials.ElectricEquilibriumWater.getFluid();
            case 7 -> GTOMaterials.DegassedWater.getFluid();
            case 8 -> GTOMaterials.BaryonicPerfectionWater.getFluid();
            default -> throw new IllegalArgumentException("No purified water grade " + grade);
        };
    }

    private static final String KEY = "gtoceum_core.machine.water_purification_plant.";
    private static final int MAX_UNIT_LINES = 16;

    @SaveField
    @SyncToClient
    private boolean rangeShown;

    /** The energy, in EU/t, left for the units while a cycle is prepared. */
    long availableEu;

    /** The linked units, the most demanding first, and whether each runs this cycle. */
    final Object2BooleanSortedMap<WaterPurificationUnitMachine> units = new Object2BooleanRBTreeMap<>(
            Comparator.<WaterPurificationUnitMachine>comparingLong(unit -> -unit.multiple)
                    .thenComparingLong(unit -> unit.getBlockPos().asLong()));

    public WaterPurificationPlantMachine(BlockEntityCreationInfo info) {
        super(info, new CustomRecipeLogic(), m -> 1);
        // Water that arrives in a unit does not wake the plant.
        getRecipeLogic().setKeepSubscribing(true);
    }

    private static boolean inRange(WaterPurificationUnitMachine unit, BlockPos plant) {
        return Math.sqrt(unit.getBlockPos().distSqr(plant)) < LINK_RANGE;
    }

    /** Whether the unit is formed, in range and of the plant's owner or their team. */
    private boolean reaches(WaterPurificationUnitMachine unit) {
        if (unit.isRemoved() || !unit.isFormed() || unit.getLevel() != getLevel() || !inRange(unit, getBlockPos())) {
            return false;
        }
        if (Objects.equals(unit.getOwnerUUID(), getOwnerUUID())) return true;
        var owner = getOwner();
        return owner != null && unit.getOwnerUUID() != null && owner.isPlayerInTeam(unit.getOwnerUUID());
    }

    /** Whether another plant runs the unit. One that is not loaded keeps it, as it will go on with the unit's cycle. */
    private boolean isTaken(WaterPurificationUnitMachine unit) {
        var pos = unit.plant;
        if (pos == null || pos.equals(getBlockPos()) || !inRange(unit, pos)) return false;
        return !getLevel().isLoaded(pos) || MetaMachine.getMachine(getLevel(), pos) instanceof
                WaterPurificationPlantMachine other && other.isFormed() && other.reaches(unit);
    }

    private boolean canLink(WaterPurificationUnitMachine unit) {
        return reaches(unit) && !isTaken(unit);
    }

    /** Links the formed units in range that no other plant runs, keeping those that run this cycle. */
    public void linkUnits() {
        units.keySet().removeIf(unit -> !canLink(unit));
        for (var unit : WaterPurificationUnitMachine.FORMED) {
            if (!canLink(unit)) continue;
            boolean own = getBlockPos().equals(unit.plant);
            // After loading, a unit of this plant that is running goes on with the plant's cycle.
            units.putIfAbsent(unit, own && unit.isRunning());
            if (own) continue;
            unit.plant = getBlockPos();
            unit.setChanged();
        }
    }

    /** The units linked to the plant. */
    public java.util.Set<WaterPurificationUnitMachine> getUnits() {
        return units.keySet();
    }

    public boolean isRangeShown() {
        return rangeShown;
    }

    public void setRangeShown(boolean shown) {
        rangeShown = shown;
        syncDataHolder.markClientSyncFieldDirty("rangeShown");
        setChanged();
    }

    /** A line for each linked unit: what it uses and its chance of success, or that it is idle. */
    public List<Component> getUnitLines() {
        if (isRemote() || !isFormed()) return List.of();
        if (!isActive()) linkUnits();
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(KEY + (units.isEmpty() ? "no_units" : "units")));
        for (var entry : units.object2BooleanEntrySet()) {
            var unit = entry.getKey();
            var name = Component.translatable(unit.getDefinition().getDescriptionId());
            lines.add(entry.getBooleanValue() && unit.isRunning() ?
                    Component.translatable(KEY + "running", name, FormattingUtil.formatNumbers(unit.eut),
                            unit.chanceText()) :
                    Component.translatable(KEY + "idle", name));
        }
        return lines;
    }

    @Override
    public @NotNull List<Component> getDataInfo(PortableScannerBehavior.DisplayMode mode) {
        return WaterPurificationUnitMachine.showsMachineInfo(mode) ? getUnitLines() : List.of();
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager syncManager) {
        var widgets = super.getWidgetsForDisplay(syncManager);
        widgets.addAll(SyncedText.lines(syncManager, "purificationUnit", MAX_UNIT_LINES, this::getUnitLines));
        return widgets;
    }

    @Override
    public MachineUIPanelBuilder getPanelBuilder(PosGuiData data, PanelSyncManager syncManager, UISettings settings) {
        var shown = new BooleanSyncValue(this::isRangeShown, this::setRangeShown).allowC2S();
        return super.getPanelBuilder(data, syncManager, settings).rightConfigurators(flow -> flow.child(
                new ToggleButton().value(shown).overlay(new ItemDrawable(Items.SPYGLASS))
                        .tooltipDynamic(tip -> tip.addLine(Component.translatable(
                                KEY + (shown.getBoolValue() ? "range_shown" : "range_hidden"))))
                        .tooltipAutoUpdate(true)));
    }

    @Override
    public @Nullable GTRecipe createCustomRecipe() {
        if (getEnergyContainer().getEnergyStored() < 1000) {
            idle(Component.translatable(INSUFFICIENT_ENERGY_BUFFER));
            return null;
        }
        linkUnits();
        availableEu = getOverclockVoltage();
        long eut = 0;
        for (var entry : units.object2BooleanEntrySet()) {
            entry.setValue(false);
            var unit = entry.getKey();
            var logic = unit.getRecipeLogic();
            if (logic.isWorking() || logic.isWaiting()) {
                if (logic.getLastRecipe() != null) logic.onRecipeFinish();
                else logic.resetRecipeLogic();
            }
            if (logic.isIdle()) {
                long eu = unit.prepare(availableEu);
                if (eu > 0) {
                    entry.setValue(true);
                    availableEu -= eu;
                    eut += eu;
                }
            }
        }
        if (eut <= 0) return null;
        return GTRecipeBuilder.ofRaw().duration(DURATION).EUt(eut).build();
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return ModifierFunction.IDENTITY;
    }

    @Override
    public boolean beforeWorking(@Nullable GTRecipe recipe) {
        if (!super.beforeWorking(recipe)) return false;
        for (var entry : units.object2BooleanEntrySet()) {
            var unit = entry.getKey();
            if (entry.getBooleanValue() && unit.recipe != null) {
                var logic = unit.getRecipeLogic();
                logic.resetRecipeLogic();
                logic.setupRecipe(unit.recipe);
                entry.setValue(logic.isWorking());
            }
        }
        return true;
    }

    @Override
    public boolean onWorking() {
        if (getOffsetTimer() % 20 == 0) linkUnits();
        int progress = getRecipeLogic().getProgress();
        for (var entry : units.object2BooleanEntrySet()) {
            if (entry.getBooleanValue()) {
                entry.getKey().onCycleTick();
                entry.getKey().getRecipeLogic().setProgress(progress);
            }
        }
        return super.onWorking();
    }

    @Override
    public void onWaiting() {
        for (var entry : units.object2BooleanEntrySet()) {
            if (entry.getBooleanValue()) entry.getKey().getRecipeLogic().setWaiting(null);
        }
        super.onWaiting();
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        for (var entry : units.object2BooleanEntrySet()) {
            if (entry.getBooleanValue() && entry.getKey().getRecipeLogic().getLastRecipe() != null) {
                entry.getKey().getRecipeLogic().onRecipeFinish();
            }
            entry.setValue(false);
        }
    }

    @Override
    public void invalidateStructure(String name) {
        for (var entry : units.object2BooleanEntrySet()) {
            if (entry.getBooleanValue()) {
                entry.getKey().getRecipeLogic().resetRecipeLogic();
                entry.setValue(false);
            }
        }
        super.invalidateStructure(name);
    }

    @Override
    public int getOutputSignal(@Nullable Direction side) {
        int progress = getRecipeLogic().getProgress();
        return progress == 0 ? 0 : 15 * progress / DURATION;
    }
}
