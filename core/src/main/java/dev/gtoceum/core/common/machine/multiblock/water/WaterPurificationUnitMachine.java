// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/water/WaterPurificationUnitMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's workable multiblock. GTOLib's
//   wireless interactor is replaced by a list of formed units that the plant searches, with the same 32-block range
//   and owner check. The unit keeps the position of its plant.
// - A unit's recipe takes from and gives to all its hatches, where GTOLib's handled one group of hatches at a time.
// - The parallel limit is a field among the unit's display lines, and starts at its most. The cooling sound is left
//   out.
package dev.gtoceum.core.common.machine.multiblock.water;

import cc.aoii.chemistry.machine.water.Purification;
import cc.aoii.chemistry.machine.water.TreatmentUnit;
import dev.gtoceum.core.api.machine.multiblock.IDisplayWindow;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.SyncedText;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.feature.IDataInfoProvider;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.item.behavior.PortableScannerBehavior;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * A purification unit of the Water Purification Plant. It does nothing by itself: a formed plant within 32 blocks,
 * of the same owner, asks it every cycle to prepare a recipe from the water in its hatches, pays its energy, and
 * runs it alongside its own cycle. Each unit purifies one grade of water into the next, with its own mechanic deciding
 * whether the run succeeds.
 */
public abstract class WaterPurificationUnitMachine extends TreatmentUnit
                                                   implements IOwnRecipeModifier, IDisplayWindow, IDataInfoProvider {

    public static final String SUCCESS_CHANCE = "gtoceum_core.machine.water_purification_unit.success_chance";
    public static final String PARALLEL = "gtoceum_core.machine.water_purification_unit.parallel";
    public static final String PARALLEL_TIP = "gtoceum_core.machine.water_purification_unit.parallel_tip";
    private static final int MAX_READOUTS = 4;

    /** The formed units on the server, which plants link. */
    static final Set<WaterPurificationUnitMachine> FORMED = Collections.newSetFromMap(new WeakHashMap<>());

    /** The plant that runs this unit. Others leave the unit alone for as long as this one stands and reaches it. */
    @SaveField
    @Nullable
    BlockPos plant;

    protected WaterPurificationUnitMachine(BlockEntityCreationInfo info, Purification.Stage stage) {
        super(info, stage);
    }

    /** Adds what this unit measures or wants during a cycle. */
    protected void addReadouts(List<Component> lines) {}

    /** The state of the running cycle, for the unit's window and the portable scanner; empty without one. */
    public final List<Component> getReadouts() {
        if (isRemote() || !isRunning()) return List.of();
        List<Component> lines = new ArrayList<>();
        addReadouts(lines);
        lines.add(Component.translatable(SUCCESS_CHANCE, chanceText()).withStyle(ChatFormatting.YELLOW));
        return lines;
    }

    String chanceText() {
        return FormattingUtil.formatNumber2Places(Math.min(getSuccessChance(), 100));
    }

    @Override
    public @NotNull List<Component> getDataInfo(PortableScannerBehavior.DisplayMode mode) {
        return showsMachineInfo(mode) ? getReadouts() : List.of();
    }

    static boolean showsMachineInfo(PortableScannerBehavior.DisplayMode mode) {
        return mode == PortableScannerBehavior.DisplayMode.SHOW_ALL ||
                mode == PortableScannerBehavior.DisplayMode.SHOW_MACHINE_INFO;
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager syncManager) {
        var widgets = super.getWidgetsForDisplay(syncManager);
        widgets.addAll(SyncedText.lines(syncManager, "purification", MAX_READOUTS, this::getReadouts));
        widgets.add(Flow.row().coverChildren().childPadding(5)
                .child(new TextWidget<>(Text.lang(PARALLEL)).addTooltipElement(Text.lang(PARALLEL_TIP)))
                .child(new TextFieldWidget().setNumbers(1, MAX_UNIT_PARALLEL).setDefaultNumber(MAX_UNIT_PARALLEL)
                        .value(new IntSyncValue(this::getUnitParallel, this::setUnitParallel).allowC2S())
                        .size(60, 14)));
        return widgets;
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return ModifierFunction.IDENTITY;
    }

    @Override
    public void formStructure(String substructureName) {
        super.formStructure(substructureName);
        if (!isRemote()) FORMED.add(this);
    }

    @Override
    public void invalidateStructure(String name) {
        // The unit still has its parts here, so a cycle that is broken off can clear their signals.
        getRecipeLogic().resetRecipeLogic();
        super.invalidateStructure(name);
        FORMED.remove(this);
    }

    @Override
    public void onUnload() {
        super.onUnload();
        FORMED.remove(this);
    }
}
