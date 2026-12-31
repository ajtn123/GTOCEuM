// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.chemistry;

import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.PanelSyncManager;
import cc.aoii.chemistry.machine.RefiningSections;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.data.GCYMBlocks;
import dev.gtoceum.core.api.machine.multiblock.CoilCrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.FittedRecipeLogic;
import dev.gtoceum.core.api.machine.multiblock.SyncedText;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** One bank admits all grades. The side extension can schedule different charges at the same time. */
public final class FuelRefineryMachine extends CoilCrossRecipeMultiblockMachine {
    private RefiningSections sections = RefiningSections.EMPTY;

    public FuelRefineryMachine(BlockEntityCreationInfo info) {
        super(info, new FittedRecipeLogic(), machine ->
                ((FuelRefineryMachine) machine).sections.capacity(machine.getCoilParallel()));
        checkTemperature(true);
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        if (!isFormed() || isRemote()) return;
        int cells = 0;
        var cell = GCYMBlocks.ELECTROLYTIC_CELL.get();
        for (var entry : getPatternState(name).getCache().values()) {
            if (entry.getBlockState().is(cell)) cells++;
        }
        sections = new RefiningSections(cells);
    }

    @Override
    public void invalidateStructure(String name) {
        sections = RefiningSections.EMPTY;
        super.invalidateStructure(name);
    }

    @Override
    public @Nullable Component rejectRecipe(GTRecipe recipe) {
        var heat = super.rejectRecipe(recipe);
        if (heat != null) return heat;
        if (recipe.parallels > sections.capacity(getCoilParallel()))
            return Component.translatable("gtoceum_core.refinery.need", formatNumbers(recipe.parallels));
        return null;
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager sync) {
        var lines = super.getWidgetsForDisplay(sync);
        lines.addFirst(SyncedText.line(sync, "refinery_banks", () -> !isFormed() ? null :
                Component.translatable("gtoceum_core.refinery.capacity", sections.cells(), RefiningSections.SLOTS,
                        sections.banks(), formatNumbers(getTemperature()), formatNumbers(getParallelLimit()))));
        return lines;
    }
}
