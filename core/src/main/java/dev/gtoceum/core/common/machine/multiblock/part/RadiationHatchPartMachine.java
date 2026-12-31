// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/part/RadiationHatchPartMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's multiblock part, with a ModularUI
//   screen of the same slot, field and lines in place of GTOCore's machine display page. It finds its source among
//   the radiation hatch recipes itself, and its slot is not a recipe input of its multiblock.
// - Jade's tick time monitor and GTOLib's part sharing are not ported.
// - The hatch looks for the redstone signal at itself instead of at the neighbor that changed.
package dev.gtoceum.core.common.machine.multiblock.part;

import dev.gtoceum.core.api.machine.part.IRadiationHatch;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.data.GTORecipeTypes;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanel;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeHandlerList;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.utils.Alignment;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.slot.ItemSlot;
import brachy.modularui.widgets.slot.ModularSlot;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/**
 * A radiation hatch: a radioactive rod in its slot gives its multiblock a dose for a while, less the inhibition set,
 * and more the more rods there are. Without a rod the dose falls off, and a redstone pulse clears it.
 */
public final class RadiationHatchPartMachine extends MultiblockPartMachine implements IRadiationHatch, IMuiMachine {

    private static final String SOURCE = "gtoceum_core.machine.radiation_hatch.source";
    private static final String INHIBITION = "gtoceum_core.machine.radiation_hatch.inhibition";
    private static final String INHIBITION_DOSE = "gtoceum_core.machine.radiation_hatch.inhibition_dose";
    private static final String DOSE = "gtoceum_core.recipe.radioactivity";
    private static final String TIME = "gtoceum_core.machine.radiation_hatch.time";

    @SaveField
    public final NotifiableItemStackHandler inventory;
    @SaveField
    private int radioactivity;
    @SaveField
    private int initialRadioactivity;
    @SaveField
    private int count;
    @SaveField
    private int time;
    @SaveField
    private int inhibitionDose;
    @SaveField
    private int initialTime;
    @SaveField
    private boolean signalPowered;
    @Nullable
    private TickableSubscription radiationSubs;

    public RadiationHatchPartMachine(BlockEntityCreationInfo info) {
        super(info);
        inventory = attachTrait(new NotifiableItemStackHandler(1, IO.IN, IO.BOTH));
    }

    @Override
    public int getRadioactivity() {
        return radioactivity;
    }

    public int getInhibitionDose() {
        return inhibitionDose;
    }

    public void setInhibitionDose(int inhibitionDose) {
        this.inhibitionDose = Math.clamp(inhibitionDose, 0, 40);
    }

    public int getTime() {
        return time;
    }

    /** The slot holds the radiation source; it is not an input of the multiblock's recipes. */
    @Override
    public List<RecipeHandlerList> getRecipeHandlers() {
        return List.of();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (getLevel() instanceof ServerLevel) radiationSubs = subscribeServerTick(this::checkRadiation);
    }

    @Override
    public void onUnload() {
        super.onUnload();
        if (radiationSubs != null) {
            radiationSubs.unsubscribe();
            radiationSubs = null;
        }
    }

    /** Ticks the dose down, or every second without one, starts a source from the slot. */
    public void checkRadiation() {
        if (time > 0) {
            if (count < 1) {
                radioactivity = initialRadioactivity * (initialTime + time) / (initialTime << 1);
            }
            time--;
        } else if (getOffsetTimer() % 20 == 0) {
            radioactivity = 0;
            startSource();
        }
    }

    private void startSource() {
        if (!(getLevel() instanceof ServerLevel level)) return;
        ItemStack stack = inventory.storage.getStackInSlot(0);
        if (stack.isEmpty()) return;
        for (var holder : level.recipeAccess().recipeMap().byType(GTORecipeTypes.RADIATION_HATCH_RECIPES.get())) {
            GTRecipe recipe = holder.value();
            var inputs = recipe.getInputContents(ItemRecipeCapability.CAP);
            if (inputs.size() != 1) continue;
            var ingredient = ItemRecipeCapability.CAP.of(inputs.getFirst().content());
            if (!ingredient.ingredient().test(stack) || stack.getCount() < ingredient.count()) continue;
            inventory.storage.extractItem(0, ingredient.count(), false);
            count = inventory.storage.getStackInSlot(0).getCount();
            initialRadioactivity = (int) ((recipe.data.getIntOr(GTORecipeDataKeys.RADIOACTIVITY, 0) - inhibitionDose) *
                    (1 + (double) count / 64));
            initialTime = recipe.duration * (inhibitionDose + 200) / 200;
            time = initialTime;
            radioactivity = initialRadioactivity;
            return;
        }
    }

    @Override
    public boolean canConnectRedstone(@Nullable Direction side) {
        return true;
    }

    @Override
    public void onNeighborChanged(Block neighborBlock, BlockPos neighborPos, boolean isMoving) {
        super.onNeighborChanged(neighborBlock, neighborPos, isMoving);
        boolean powered = getLevel().hasNeighborSignal(getBlockPos());
        if (powered && !signalPowered) {
            initialRadioactivity = 0;
            time = 0;
            radioactivity = 0;
        }
        signalPowered = powered;
    }

    @Override
    public void buildMainUI(ParentWidget<?> mainWidget, PosGuiData guiData, PanelSyncManager syncManager,
                            UISettings settings) {
        var inhibition = new IntSyncValue(this::getInhibitionDose, this::setInhibitionDose).allowC2S();
        var dose = new IntSyncValue(this::getRadioactivity);
        var remaining = new IntSyncValue(this::getTime);
        var total = new IntSyncValue(() -> initialTime);
        syncManager.syncValue("radioactivity", dose);
        syncManager.syncValue("time", remaining);
        syncManager.syncValue("initialTime", total);
        mainWidget.child(Flow.column()
                .coverChildren(MachineUIPanel.DEFAULT_CONTENT_WIDTH, MachineUIPanel.DEFAULT_CONTENT_HEIGHT)
                .crossAxisAlignment(Alignment.CrossAxis.START)
                .padding(5)
                .childPadding(4)
                .child(Flow.row()
                        .coverChildren()
                        .childPadding(5)
                        .child(new TextWidget<>(Text.lang(SOURCE)))
                        .child(new ItemSlot().slot(new ModularSlot(inventory.storage, 0))))
                .child(Flow.row()
                        .coverChildren()
                        .childPadding(5)
                        .child(new TextWidget<>(Text.lang(INHIBITION)))
                        .child(new TextFieldWidget()
                                .setNumbers(0, 40)
                                .setDefaultNumber(0)
                                .value(inhibition)))
                .child(new TextWidget<>(Text.dynamic(() -> Component.translatable(INHIBITION_DOSE,
                        formatNumbers(inhibition.getIntValue())))))
                .child(new TextWidget<>(Text.dynamic(() -> Component.translatable(DOSE,
                        formatNumbers(dose.getIntValue())))))
                .child(new TextWidget<>(Text.dynamic(() -> Component.translatable(TIME,
                        formatNumbers(remaining.getIntValue()),
                        formatNumbers(total.getIntValue()))))));
    }
}
