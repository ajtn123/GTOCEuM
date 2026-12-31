// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/steam/BaseSteamMultiblockMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and written against GregTech Modern 8's steam multiblock, which keeps
//   its own steam handling and display.
// - GTOCore's recipe handling becomes a recipe modifier: recipes up to the machine's voltage run in parallel up to
//   its limit, with the duration multiplier of GTOCore's rules.
// - The overclock count is a field in the machine's window. It is held to what the hatch allows where it is used, so a
//   weaker hatch lowers it.
// - Let the Steam Cracker retain paid batches through hatch replacement.
package dev.gtoceum.core.common.machine.multiblock.steam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.steam.SteamEnergyRecipeHandler;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.machine.multiblock.steam.SteamParallelMultiblockMachine;

import net.minecraft.network.chat.Component;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;

import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.common.machine.multiblock.part.LargeSteamHatchPartMachine;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A steam multiblock. With a large steam hatch it runs on that hatch's steam, at its rate, and takes recipes of a
 * higher voltage. The large ones may also overclock: each overclock halves the time for four times the steam.
 */
public class BaseSteamMultiblockMachine extends SteamParallelMultiblockMachine implements IOwnRecipeModifier {

    public static final String OVERCLOCKS = "gtoceum_core.machine.steam_parallel_machine.oc_amount";
    public static final String OVERCLOCKS_TIP = "gtoceum_core.machine.steam_parallel_machine.oc";
    public static final String OVERCLOCKS_UNAVAILABLE = "gtoceum_core.machine.steam_parallel_machine.oc_unavailable";

    private final long eut;
    private final double durationMultiplier;
    private @Nullable LargeSteamHatchPartMachine largeHatch;
    @SaveField
    private int overclocks;

    public BaseSteamMultiblockMachine(BlockEntityCreationInfo info, int maxParallels, int eut,
                                      double durationMultiplier) {
        this(info, maxParallels, eut, durationMultiplier, new RecipeLogic());
    }

    protected BaseSteamMultiblockMachine(BlockEntityCreationInfo info, int maxParallels, int eut,
                                         double durationMultiplier, RecipeLogic logic) {
        super(info, maxParallels, logic);
        this.eut = eut;
        this.durationMultiplier = durationMultiplier;
    }

    BaseSteamMultiblockMachine(BlockEntityCreationInfo info, int maxParallels, double durationMultiplier) {
        this(info, maxParallels, 32, durationMultiplier);
    }

    /** Whether this machine can overclock at all. */
    protected boolean canOverclock() {
        return false;
    }

    /** How often the machine may overclock with its hatch. */
    public int getMaxOverclocks() {
        return canOverclock() && largeHatch != null ? largeHatch.o : 0;
    }

    public int getOverclocks() {
        return Math.min(overclocks, getMaxOverclocks());
    }

    public void setOverclocks(int overclocks) {
        this.overclocks = Math.clamp(overclocks, 0, getMaxOverclocks());
        getRecipeLogic().markLastRecipeDirty();
        setChanged();
    }

    /** The highest EU/t of a recipe the machine takes. */
    public long getMaxRecipeVoltage() {
        return largeHatch == null ? eut : eut << largeHatch.o;
    }

    @Override
    public double getConversionRate() {
        return largeHatch == null ? super.getConversionRate() : largeHatch.c;
    }

    @Override
    protected @Nullable SteamEnergyRecipeHandler createSteamEnergy(MultiblockPartMachine part,
                                                                   NotifiableFluidTank tank) {
        largeHatch = part instanceof LargeSteamHatchPartMachine hatch ? hatch : null;
        if (largeHatch == null) return super.createSteamEnergy(part, tank);
        return new SteamEnergyRecipeHandler(tank, largeHatch.c, largeHatch.f.getFluid());
    }

    @Override
    public void invalidateStructure(String name) {
        super.invalidateStructure(name);
        largeHatch = null;
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        if (recipe.getInputEUt().getTotalEU() > getMaxRecipeVoltage()) return ModifierFunction.NULL;
        int overclocks = getOverclocks();
        int parallels = ParallelLogic.getParallelAmount(this, recipe, getMaxParallels());
        return ModifierFunction.builder()
                .modifyAllContents(ContentModifier.multiplier(parallels))
                .eutMultiplier((double) parallels * (1 << 2 * overclocks))
                .durationMultiplier(durationMultiplier / (1 << overclocks))
                .parallels(parallels)
                .build();
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager syncManager) {
        var widgets = super.getWidgetsForDisplay(syncManager);
        if (!canOverclock()) return widgets;
        var available = new IntSyncValue(this::getMaxOverclocks);
        syncManager.syncValue("maxOverclocks", available);
        widgets.add(Flow.row().coverChildren().childPadding(5)
                .child(new TextWidget<>(Text.dynamic(() -> Component.translatable(OVERCLOCKS)
                        .append(Component.translatable("gtceu.universal.padded_parentheses", "0–" + available.getIntValue()))))
                        .addTooltipElement(Text.lang(OVERCLOCKS_TIP))
                        .addTooltipElement(Text.lang(OVERCLOCKS_UNAVAILABLE)))
                .child(new TextFieldWidget().setNumbers(() -> 0, available::getIntValue).setDefaultNumber(0)
                        .value(new IntSyncValue(this::getOverclocks, this::setOverclocks).allowC2S()).size(30, 14)));
        return widgets;
    }
}
