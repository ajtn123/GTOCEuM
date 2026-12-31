// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/maintenance/ACMHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's configurable maintenance hatch, made
//   fully automatic as GregTech's auto maintenance hatch is. GregTech applies the multiplier after the recipe
//   modifiers, where GTOCore applied it before overclocking, and rounds the duration where GTOCore truncated it.
// - The screen is a ModularUI page with the multiplier field and the hatch's readouts; the tooltips are left out.
// - Sneak-placing to start at the minimum is done in ConfigurableMaintenanceHandler, as GregTech Modern 8 has no
//   placement hook on machines.
package dev.gtoceum.core.common.machine.multiblock.part.maintenance;

import dev.gtoceum.core.config.GTORules;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ManaRecipeCapability;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanel;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.machine.multiblock.part.MaintenanceHatchPartMachine;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.utils.Alignment;
import brachy.modularui.value.sync.FloatSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/**
 * A load regulating auto maintenance hatch: fully automatic, with a recipe duration multiplier between the difficulty
 * rules' limits.
 */
public class ACMHatchPartMachine extends MaintenanceHatchPartMachine {

    public static final String DURATION = "gtoceum_core.machine.maintenance_hatch.duration_multiplier";
    public static final String DURATION_TOOLTIP = "gtoceum_core.machine.maintenance_hatch.duration_multiplier.tooltip";
    protected static final String READ_CLEANROOM = "gtoceum_core.machine.maintenance_hatch.read.cleanroom";
    protected static final String READ_GRAVITY = "gtoceum_core.machine.maintenance_hatch.read.gravity";
    protected static final String READ_VACUUM = "gtoceum_core.machine.maintenance_hatch.read.vacuum";

    public ACMHatchPartMachine(BlockEntityCreationInfo info) {
        super(info, GTValues.IV, true);
    }

    public static float minMultiplier() {
        return (float) GTORules.CONFIGURABLE_MAINTENANCE_MIN.get();
    }

    public static float maxMultiplier() {
        return (float) GTORules.CONFIGURABLE_MAINTENANCE_MAX.get();
    }

    @Override
    public void setDurationMultiplier(float durationMultiplier) {
        super.setDurationMultiplier(Mth.clamp(durationMultiplier, minMultiplier(), maxMultiplier()));
    }

    @Override
    protected NotifiableItemStackHandler createInventory() {
        return new NotifiableItemStackHandler(0, IO.NONE, IO.NONE);
    }

    @Override
    public void setTaped(boolean ignored) {}

    @Override
    public boolean isTaped() {
        return false;
    }

    @Override
    public boolean isFullAuto() {
        return true;
    }

    @Override
    public byte startProblems() {
        return NO_PROBLEMS;
    }

    @Override
    public byte getMaintenanceProblems() {
        return NO_PROBLEMS;
    }

    @Override
    public void setMaintenanceProblems(byte problems) {}

    @Override
    public int getTimeActive() {
        return 0;
    }

    @Override
    public void setTimeActive(int time) {}

    /** The multiplier applies whether or not GregTech's maintenance is on, as in GTOCore. */
    @Override
    public @Nullable GTRecipe modifyRecipe(GTRecipe recipe) {
        float multiplier = getDurationMultiplier();
        if (multiplier != 1 && !ManaRecipeCapability.hasTickMana(recipe)) {
            recipe = recipe.copy();
            recipe.duration = Math.max(1, Math.round(recipe.duration * multiplier));
        }
        return recipe;
    }

    @Override
    public void buildMainUI(ParentWidget<?> mainWidget, PosGuiData guiData, PanelSyncManager syncManager,
                            UISettings settings) {
        var duration = new FloatSyncValue(this::getDurationMultiplier, this::setDurationMultiplier);
        duration.allowC2S();
        var time = new FloatSyncValue(this::getTimeMultiplier);
        syncManager.syncValue("timeMultiplier", time);
        var column = Flow.column()
                .coverChildren(MachineUIPanel.DEFAULT_CONTENT_WIDTH, MachineUIPanel.DEFAULT_CONTENT_HEIGHT)
                .crossAxisAlignment(Alignment.CrossAxis.START)
                .padding(5)
                .childPadding(4)
                .child(new TextWidget<>(Text.lang("gtceu.top.maintenance_fixed")))
                .child(Flow.row()
                        .coverChildren()
                        .childPadding(5)
                        .child(new TextWidget<>(Text.lang(DURATION)))
                        .child(new TextFieldWidget()
                                .setNumbersDouble(ACMHatchPartMachine::minMultiplier,
                                        ACMHatchPartMachine::maxMultiplier)
                                .setDefaultNumber(1)
                                .value(duration)
                                .addTooltipElement(Text.lang(DURATION_TOOLTIP))))
                .child(new TextWidget<>(Text.dynamic(() -> Component.translatable(
                        "gtceu.maintenance.configurable_time", formatNumbers(time.getValue())))));
        addReadouts(column, syncManager);
        mainWidget.child(column);
    }

    /** Adds this hatch's own lines to its screen. */
    protected void addReadouts(Flow column, PanelSyncManager syncManager) {}

    protected static TextWidget<?> readout(String label, Supplier<Component> value) {
        return new TextWidget<>(Text.dynamic(() -> FormattingUtil.labeled(label, value.get())));
    }
}
