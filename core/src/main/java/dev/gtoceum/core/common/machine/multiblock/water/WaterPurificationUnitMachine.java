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
import dev.gtoceum.core.api.machine.multiblock.IDisplayWindow;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.SyncedText;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.feature.IDataInfoProvider;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.item.behavior.PortableScannerBehavior;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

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
public abstract class WaterPurificationUnitMachine extends WorkableMultiblockMachine
                                                   implements IOwnRecipeModifier, IDisplayWindow, IDataInfoProvider {

    public static final String SUCCESS_CHANCE = "gtoceum_core.machine.water_purification_unit.success_chance";
    public static final String PARALLEL = "gtoceum_core.machine.water_purification_unit.parallel";
    public static final String PARALLEL_TIP = "gtoceum_core.machine.water_purification_unit.parallel_tip";
    /** One parallel is this much water a cycle. */
    public static final int MB_PER_PARALLEL = Purification.BATCH_MB;
    public static final int MAX_UNIT_PARALLEL = Integer.MAX_VALUE / MB_PER_PARALLEL;
    private static final int MAX_READOUTS = 4;

    /** The formed units on the server, which plants link. */
    static final Set<WaterPurificationUnitMachine> FORMED = Collections.newSetFromMap(new WeakHashMap<>());

    /** The energy, in EU/t, a unit needs for each 2 mB a cycle per {@link #multiple}. */
    public final long multiple;

    @SaveField
    long eut;
    @SaveField
    private int unitParallel = MAX_UNIT_PARALLEL;
    /** The plant that runs this unit. Others leave the unit alone for as long as this one stands and reaches it. */
    @SaveField
    @Nullable
    BlockPos plant;
    @Nullable
    GTRecipe recipe;
    /** The plant's energy, in EU/t, left for this unit while the cycle is prepared. */
    private long budget;

    protected WaterPurificationUnitMachine(BlockEntityCreationInfo info, long multiple) {
        super(info, new UnitLogic());
        this.multiple = multiple;
    }

    /**
     * Prepares this cycle's recipe from the hatches, sets {@link #recipe}, and returns its energy in EU/t, or 0 if the
     * unit cannot run.
     */
    abstract long prepareRecipe();

    /** The chance, 0 to 100, that this cycle makes the next grade. */
    public abstract double getSuccessChance();

    /**
     * Prepares this cycle's recipe with {@code budget} EU/t of the plant's energy left, and returns its energy in
     * EU/t, or 0 if the unit cannot run.
     */
    public long prepare(long budget) {
        this.budget = budget;
        recipe = null;
        eut = 0;
        long eu = prepareRecipe();
        return recipe == null ? 0 : eu;
    }

    /** The recipe this cycle prepared, if any. */
    public @Nullable GTRecipe getPreparedRecipe() {
        return recipe;
    }

    /** The water a cycle may take, in mB: what the plant's remaining energy pays for, up to the unit's parallel. */
    protected long parallel() {
        return Purification.throughput(budget, multiple, unitParallel);
    }

    /** The most water a cycle takes, in buckets. */
    public int getUnitParallel() {
        return unitParallel;
    }

    public void setUnitParallel(int parallel) {
        unitParallel = Math.clamp(parallel, 1, MAX_UNIT_PARALLEL);
        setChanged();
    }

    // Readouts

    /** Whether a cycle runs in this unit. */
    boolean isRunning() {
        return isFormed() && (getRecipeLogic().isWorking() || getRecipeLogic().isWaiting());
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

    protected void calculateVoltage(long input) {
        eut = Purification.power(input, multiple);
    }

    /** Whether the hatches can run the recipe. */
    protected boolean matchRecipe(GTRecipe recipe) {
        return RecipeHelper.matchContents(this, recipe).isSuccess();
    }

    /** A recipe of the plant's cycle that takes the fluid. */
    protected static GTRecipeBuilder cycle() {
        return GTRecipeBuilder.ofRaw().duration(WaterPurificationPlantMachine.DURATION);
    }

    protected static FluidStack stack(Fluid fluid, long amount) {
        return new FluidStack(fluid, (int) Math.min(Integer.MAX_VALUE, amount));
    }

    /** The amount of the fluid in the input hatches, in mB. */
    protected long fluidAmount(Fluid fluid) {
        long amount = 0;
        for (var handler : getCapabilitiesFlat(IO.IN, FluidRecipeCapability.CAP)) {
            for (Object content : handler.getContents()) {
                if (content instanceof FluidStack stack && stack.getFluid() == fluid) amount += stack.getAmount();
            }
        }
        return amount;
    }

    /** The number of the item in the input buses. */
    protected long itemAmount(Item item) {
        long amount = 0;
        for (var handler : getCapabilitiesFlat(IO.IN, ItemRecipeCapability.CAP)) {
            for (Object content : handler.getContents()) {
                if (content instanceof ItemStack stack && stack.is(item)) amount += stack.getCount();
            }
        }
        return amount;
    }

    private boolean handle(GTRecipe recipe, IO io) {
        return RecipeHelper.matchContents(this, recipe).isSuccess() &&
                RecipeHelper.handleRecipeIO(this, recipe, io, getRecipeLogic().getChanceCaches()).isSuccess();
    }

    /**
     * Adds boosting water to the fluids of the cycle if the hatches hold it along with them. As an input of the recipe
     * it is taken only when the cycle starts.
     */
    protected boolean addBoost(List<FluidStack> inputs, Fluid water, long amount) {
        if (amount <= 0) return false;
        inputs.add(stack(water, amount));
        if (matchRecipe(cycle().inputFluids(inputs.toArray(FluidStack[]::new)).build())) return true;
        inputs.removeLast();
        return false;
    }

    /** Takes the fluid from the input hatches if they hold that much; nothing for an amount of 0. */
    protected boolean inputFluid(Fluid fluid, long amount) {
        return amount > 0 && handle(GTRecipeBuilder.ofRaw().inputFluids(stack(fluid, amount)).build(), IO.IN);
    }

    /** Takes the items from the input buses if they hold that many; nothing for an amount of 0. */
    protected boolean inputItem(Item item, int amount) {
        return amount > 0 && handle(GTRecipeBuilder.ofRaw().inputItems(new ItemStack(item, amount)).build(), IO.IN);
    }

    /** Gives the fluid to the output hatches if they have room. */
    protected boolean outputFluid(Fluid fluid, long amount) {
        return amount <= 0 || handle(GTRecipeBuilder.ofRaw().outputFluids(stack(fluid, amount)).build(), IO.OUT);
    }

    /** Whether the output buses have room for the items. */
    protected boolean canOutputItem(Item item, int amount) {
        return amount <= 0 || matchRecipe(GTRecipeBuilder.ofRaw().outputItems(new ItemStack(item, amount)).build());
    }

    /** Gives the items to the output buses if they have room. */
    protected boolean outputItem(Item item, int amount) {
        return amount <= 0 || handle(GTRecipeBuilder.ofRaw().outputItems(new ItemStack(item, amount)).build(), IO.OUT);
    }

    /** Removes the controller and explodes, as GTOCore's explosive machines do. */
    protected void doExplosion(float power) {
        var level = getLevel();
        if (level == null) return;
        var pos = getBlockPos();
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        GTUtil.doExplosion(level, pos, power);
    }

    /** Called every tick the plant runs this unit's recipe. */
    void onCycleTick() {}

    /** Called when the unit's recipe logic is reset: before a cycle starts, and when one is broken off. */
    void onLogicReset() {}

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

    /** The unit's recipe logic: the plant starts, advances and finishes its recipes; it never looks for one. */
    static final class UnitLogic extends RecipeLogic {

        @Override
        public void serverTick() {}

        @Override
        public void findAndHandleRecipe() {}

        @Override
        public void resetRecipeLogic() {
            super.resetRecipeLogic();
            if (getMachine() instanceof WaterPurificationUnitMachine unit) unit.onLogicReset();
        }

        @Override
        public void onRecipeFinish() {
            getRLMachine().afterWorking();
            if (lastRecipe != null) {
                handleRecipeIO(lastRecipe, IO.OUT);
                lastRecipe = null;
            }
            if (suspendAfterFinish) {
                setStatus(Status.SUSPEND);
                suspendAfterFinish = false;
            } else {
                setStatus(Status.IDLE);
            }
            progress = 0;
            duration = 0;
            isActive = false;
        }
    }
}
