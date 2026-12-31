// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.chemistry;

import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.PanelSyncManager;
import cc.aoii.chemistry.machine.structure.PlantParts.Hatch;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.CoilCrossRecipeMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.FittedRecipeLogic;
import dev.gtoceum.core.api.machine.multiblock.SyncedText;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** Coils melt the charge. A precision cooling section lets several seeds grow in the same cycle. */
public final class CrystallizationMachine extends CoilCrossRecipeMultiblockMachine {
    private boolean cooling;

    public CrystallizationMachine(BlockEntityCreationInfo info) {
        super(info, new FittedRecipeLogic(), machine -> ((CrystallizationMachine) machine).capacity());
        checkTemperature(false);
    }

    private long capacity() {
        if (!cooling) return 1;
        return getParallelHatch().map(hatch -> (long) hatch.getCurrentParallel()).orElse(4L);
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        if (!isFormed() || isRemote()) return;
        cooling = getParts().stream().anyMatch(part ->
                part instanceof ProcessFitting fitting && fitting.type() == Hatch.PRECISION_COOLING);
    }

    @Override
    public void invalidateStructure(String name) {
        cooling = false;
        super.invalidateStructure(name);
    }

    @Override
    public @Nullable Component rejectRecipe(GTRecipe recipe) {
        var heat = super.rejectRecipe(recipe);
        if (heat != null) return heat;
        // GT records physical parallels separately from sub-tick overclocks and batch mode.
        if (recipe.parallels > getParallelLimit()) {
            return Component.translatable("gtoceum_core.crystal.need", formatNumbers(recipe.parallels));
        }
        return null;
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager sync) {
        var lines = super.getWidgetsForDisplay(sync);
        lines.addFirst(SyncedText.line(sync, "crystal_capacity", () -> !isFormed() ? null :
                Component.translatable(cooling ? "gtoceum_core.crystal.precision" : "gtoceum_core.crystal.basic",
                        formatNumbers(getTemperature()), formatNumbers(getParallelLimit()))));
        return lines;
    }
}
