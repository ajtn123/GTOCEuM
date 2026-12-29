// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.chemistry;

import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.PanelSyncManager;
import cc.aoii.chemistry.machine.ChamberLayout;
import cc.aoii.chemistry.machine.ChamberPressure;
import cc.aoii.chemistry.machine.ChamberRecipeLogic;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeHandlerList;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine;
import dev.gtoceum.core.common.machine.multiblock.part.ThreadPartMachine;
import dev.gtoceum.core.common.recipe.condition.VacuumCondition;

import java.util.List;
import java.util.Map;

/** The pack keeps its coil and recipe modifiers. Chemistry owns the chamber jobs and port selection. */
public final class ChemicalPlantMachine extends CoilMultiblockMachine
        implements ChamberPressure.VacuumSource, ParallelLogic.OrderedInputs {
    private final ChamberRecipeLogic chambers;

    public ChemicalPlantMachine(BlockEntityCreationInfo info) {
        this(info, new ChamberRecipeLogic());
    }

    public static ChemicalPlantMachine complex(BlockEntityCreationInfo info) {
        return new ChemicalPlantMachine(info, new ChamberRecipeLogic(ChamberLayout.COMPLEX));
    }

    private ChemicalPlantMachine(BlockEntityCreationInfo info, ChamberRecipeLogic chambers) {
        super(info, chambers, machine -> chambers.parallelLimit());
        this.chambers = chambers;
    }

    public ChamberRecipeLogic chambers() { return chambers; }

    /** The sealed chambers only see the connected pump. The outside atmosphere cannot change an order. */
    @Override public int vacuumTier() { return VacuumCondition.suppliedTier(this); }

    @Override public void formStructure(String name) {
        super.formStructure(name);
        if (isRemote() || !isFormed()) return;
        int threads = 0;
        for (var part : getParts()) {
            if (part instanceof ThreadPartMachine hatch) threads = Math.max(threads, hatch.threads());
        }
        chambers.form(name, threads, getCoilParallel());
    }

    @Override public GTRecipeType getRecipeType() {
        var current = chambers == null ? null : chambers.scopedType();
        return current == null ? super.getRecipeType() : current;
    }

    @Override public void invalidateStructure(String name) {
        chambers.detach();
        super.invalidateStructure(name);
    }

    @Override public void onPartUnload() {
        chambers.detach();
        super.onPartUnload();
    }

    @Override public Map<IO, List<RecipeHandlerList>> getCapabilitiesProxy() {
        var handlers = chambers == null ? null : chambers.scopedHandlers();
        return handlers == null ? super.getCapabilitiesProxy() : handlers.getCapabilitiesProxy();
    }

    @Override public int orderedRuns(GTRecipe recipe) {
        var handlers = chambers.scopedHandlers();
        if (handlers == null) return 0;
        int runs = 0;
        // Each distinct buffer must cover the whole charge. Proxies can refer to the same order.
        for (var list : handlers.getCapabilitiesForIO(IO.IN)) runs = Math.max(runs, list.orderedRuns(recipe));
        return runs;
    }

    @Override public Map<IO, Map<RecipeCapability<?>, List<IRecipeHandler<?>>>> getCapabilitiesFlat() {
        var handlers = chambers == null ? null : chambers.scopedHandlers();
        return handlers == null ? super.getCapabilitiesFlat() : handlers.getCapabilitiesFlat();
    }

    @Override public long getOverclockVoltage() {
        long voltage = super.getOverclockVoltage();
        return chambers == null ? voltage : Math.min(voltage, chambers.voltageLimit());
    }

    @Override public long getRecipeEUt() {
        return chambers == null ? 0 : chambers.usedPower();
    }

    // A full destination keeps its paid products in the chamber, including byproducts.
    @Override public boolean canVoidRecipeOutputs(RecipeCapability<?> capability) { return false; }
    @Override public void setVoidingMode(VoidingMode mode) {}

    @Override public List<IWidget> getWidgetsForDisplay(PanelSyncManager sync) {
        var lines = ChamberPanel.overview(sync, chambers);
        lines.addAll(super.getWidgetsForDisplay(sync));
        return lines;
    }
}
