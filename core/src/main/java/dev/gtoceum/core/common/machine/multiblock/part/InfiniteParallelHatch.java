// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.part;

import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ParallelHatchPartMachine;

/** Use the full positive range supported by Modern parallel recipes. */
public final class InfiniteParallelHatch extends ParallelHatchPartMachine {
    @SaveField private int limit = Integer.MAX_VALUE;

    public InfiniteParallelHatch(BlockEntityCreationInfo info) {
        super(info, GTValues.MAX);
    }

    @Override public int getCurrentParallel() { return limit; }

    @Override public void setCurrentParallel(int amount) {
        limit = Math.max(1, amount);
        setChanged();
        for (var controller : getControllers())
            if (controller instanceof IRecipeLogicMachine machine) machine.getRecipeLogic().markLastRecipeDirty();
    }

    @Override public void buildMainUI(ParentWidget<?> main, PosGuiData data, PanelSyncManager sync, UISettings settings) {
        var value = new IntSyncValue(this::getCurrentParallel, this::setCurrentParallel).allowC2S();
        main.child(new TextFieldWidget().setNumbers(1, Integer.MAX_VALUE).setDefaultNumber(Integer.MAX_VALUE)
                .value(value).size(120, 18));
    }
}
