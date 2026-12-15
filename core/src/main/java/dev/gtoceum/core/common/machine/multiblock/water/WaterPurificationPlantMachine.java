// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/water/WaterPurificationPlantMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's electric multiblock with its custom recipe
//   logic. GTOLib's wireless interactor is replaced by a search of the formed units within 32 blocks whose owner is
//   the plant's or in its team.
// - The bound unit lines, the link range button and the scanner lines are left out.
package dev.gtoceum.core.common.machine.multiblock.water;

import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.common.data.GTOMaterials;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluid;

import it.unimi.dsi.fastutil.objects.Object2BooleanRBTreeMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanSortedMap;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.Objects;

/**
 * The Water Purification Plant: every 2 minutes it runs a cycle that powers the purification units linked to it. Each
 * idle unit prepares a recipe from its hatches, the most demanding units first, while the plant's voltage lasts; the
 * plant draws their energy together and finishes their recipes with its cycle.
 */
public final class WaterPurificationPlantMachine extends ElectricMultiblockMachine
                                                 implements CustomRecipeLogic.Holder, IOwnRecipeModifier {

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

    /** The energy, in EU/t, left for the units while a cycle is prepared. */
    long availableEu;

    /** The linked units, the most demanding first, and whether each runs this cycle. */
    final Object2BooleanSortedMap<WaterPurificationUnitMachine> units = new Object2BooleanRBTreeMap<>(
            Comparator.<WaterPurificationUnitMachine>comparingLong(unit -> -unit.multiple)
                    .thenComparingLong(unit -> unit.getBlockPos().asLong()));

    public WaterPurificationPlantMachine(BlockEntityCreationInfo info) {
        super(info, new CustomRecipeLogic(), m -> 1);
    }

    private boolean canLink(WaterPurificationUnitMachine unit) {
        if (unit.isRemoved() || !unit.isFormed() || unit.getLevel() != getLevel() ||
                Math.sqrt(unit.getBlockPos().distSqr(getBlockPos())) >= LINK_RANGE) {
            return false;
        }
        if (Objects.equals(unit.getOwnerUUID(), getOwnerUUID())) return true;
        var owner = getOwner();
        return owner != null && unit.getOwnerUUID() != null && owner.isPlayerInTeam(unit.getOwnerUUID());
    }

    /** Links the formed units in range, keeping those that run this cycle. */
    public void linkUnits() {
        units.keySet().removeIf(unit -> !canLink(unit));
        for (var unit : WaterPurificationUnitMachine.FORMED) {
            if (!units.containsKey(unit) && canLink(unit)) units.put(unit, false);
        }
    }

    /** The units linked to the plant. */
    public java.util.Set<WaterPurificationUnitMachine> getUnits() {
        return units.keySet();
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
