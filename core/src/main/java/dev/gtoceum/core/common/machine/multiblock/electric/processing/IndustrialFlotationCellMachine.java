// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/processing/IndustrialFlotationCellMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on the core's cross-recipe multiblock for GregTech Modern 8,
//   with its overclock factor of 0.25 as GregTech's perfect overclock after the hatch parallel.
// - The flotation extension enables eight concurrent recipes. A screwdriver toggles duplicate jobs.
// - Count roof cells and the aerator on formation. Hold paid batches during repairs.
package dev.gtoceum.core.common.machine.multiblock.electric.processing;

import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.PanelSyncManager;
import cc.aoii.chemistry.machine.FlotationLine;
import cc.aoii.chemistry.machine.ProcessTanks;
import cc.aoii.chemistry.machine.structure.PlantParts.Hatch;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import dev.gtoceum.core.api.machine.multiblock.CrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.FittedRecipeLogic;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;
import dev.gtoceum.core.api.machine.multiblock.SyncedText;
import dev.gtoceum.core.api.machine.multiblock.ThreadedRecipeLogic;
import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.pattern.StructureModules;
import dev.gtoceum.core.common.chemistry.ProcessFitting;
import dev.gtoceum.core.common.data.GTOBlocks;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** The roof adds jobs, while the aerator also increases the parallel capacity of each job. */
public final class IndustrialFlotationCellMachine extends CrossRecipeMultiblockMachine
        implements IOwnRecipeModifier, ThreadedRecipeLogic.ThreadPolicy {
    public static final ParamKey EXTENSION = ParamKey.of("gtoceum_core.multiblock.industrial_flotation_cell.extension",
            "gtoceum_core.multiblock.industrial_flotation_cell.extension.desc");
    @SaveField private boolean repeated = true;
    private static final String CELLS = "gtoceum_flotation_cells";
    private static final String AERATOR = "gtoceum_flotation_aerator";
    private static final String SIDE = "gtoceum_flotation_side";
    private FlotationLine line = FlotationLine.BARE;

    @Override public int threadLimit() { return line == null ? 1 : line.jobs(); }
    @Override public boolean allowRepeatedRecipes() { return repeated && threadLimit() > 1; }

    @Override
    protected InteractionResult onScrewdriverClick(ExtendedUseOnContext context) {
        if (threadLimit() == 1) return super.onScrewdriverClick(context);
        if (!isRemote() && context.getPlayer() != null) {
            repeated = !repeated;
            setChanged();
            getRecipeLogic().updateTickSubscription();
            context.getPlayer().sendOverlayMessage(Component.translatable("gtoceum_core.flotation.repeat",
                    Component.translatable(repeated ? "gtoceum_core.flotation.on" : "gtoceum_core.flotation.off")));
        }
        return InteractionResult.SUCCESS;
    }

    public IndustrialFlotationCellMachine(BlockEntityCreationInfo info) {
        super(info, new FittedRecipeLogic(), machine ->
                ((IndustrialFlotationCellMachine) machine).line.parallels(machine.getHatchParallel()));
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        if (!isFormed() || isRemote()) return;
        // Only the five roof positions count. Both the main tower and optional extension have fixed cells.
        int cells = 0;
        for (int left = -1; left <= 1; left++) {
            for (int back = 2; back <= 4; back++) {
                if (left != 0 && back != 3) continue;
                var pos = RelativeDirection.offsetPos(getBlockPos(), getFrontFacing(), getUpwardsFacing(),
                        isFlipped(), 7, left, -back);
                if (getLevel().getBlockState(pos).is(GTOBlocks.FLOTATION_CELL.get())) cells++;
            }
        }
        boolean aerator = getParts().stream().anyMatch(part ->
                part instanceof ProcessFitting fitting && fitting.type() == Hatch.FLOTATION_AERATOR);
        line = new FlotationLine(cells, aerator, StructureModules.has(this, EXTENSION.nameKey()));
    }

    @Override
    public void invalidateStructure(String name) {
        line = FlotationLine.BARE;
        super.invalidateStructure(name);
    }

    @Override
    public @Nullable GTRecipe doModifyRecipe(GTRecipe source) {
        var job = super.doModifyRecipe(source);
        if (job == null || line.equals(FlotationLine.BARE)) return job;
        job = FittedRecipeLogic.privateData(source, job);
        job.data.putInt(CELLS, line.cells());
        job.data.putBoolean(AERATOR, line.aerator());
        job.data.putBoolean(SIDE, line.extension());
        return job;
    }

    @Override
    public @Nullable Component rejectRecipe(GTRecipe recipe) {
        int cells = recipe.data.getIntOr(CELLS, 0);
        return switch (line.missing(cells, recipe.data.getBooleanOr(AERATOR, false), recipe.data.getBooleanOr(SIDE, false))) {
            case NONE -> null;
            case CELLS -> Component.translatable("gtoceum_core.flotation.need.cells", cells);
            case AERATOR -> Component.translatable("gtoceum_core.flotation.need.aerator");
            case EXTENSION -> Component.translatable("gtoceum_core.flotation.need.extension");
        };
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager sync) {
        var lines = super.getWidgetsForDisplay(sync);
        lines.add(0, SyncedText.line(sync, "flotation_roof", () -> !isFormed() ? null : Component.translatable(
                line.aerator() ? "gtoceum_core.flotation.aerated" : "gtoceum_core.flotation.roof",
                line.cells(), FlotationLine.MAX_CELLS)));
        lines.add(1, SyncedText.line(sync, "flotation_capacity", () -> !isFormed() ? null :
                Component.translatable("gtoceum_core.flotation.capacity", threadLimit(),
                        formatNumbers(getParallelLimit()),
                        Component.translatable(repeated ? "gtoceum_core.flotation.on" : "gtoceum_core.flotation.off"))));
        return lines;
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return ProcessTanks.flotation(this, IParallelMachine.PARALLEL_OR_HATCH);
    }
}
