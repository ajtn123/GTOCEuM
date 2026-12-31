// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.generator;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.value.sync.DoubleSyncValue;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.textfield.TextFieldWidget;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.ingredient.EnergyStack;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.RecoverableRecipeLogic;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.fluids.FluidStack;

import static dev.gtoceum.core.common.machine.multiblock.generator.ThermalReactorSpec.stack;

import java.util.ArrayList;
import java.util.List;

/**
 * A reactor whose output is its fuel's, times one over the energy it loses. Coolant and confinement plasma keep the
 * loss down, and the core works best at a high heat that it has to build up. GTOCore's is in GTOLib, so this is
 * written from its tooltips. See {@link ThermalReactorSpec}.
 */
public final class ThermalReactorMachine extends ElectricMultiblockMachine implements IOwnRecipeModifier {
    private static final String KEY = "gtoceum_core.thermal_reactor.", RATE = "fuel_rate", BOOSTER = "confinement";
    private static final int SECOND = 20, MAX_CAP = 1_000_000;
    /** The share of the way to its equilibrium that the core goes in a second, and that an idle core cools. */
    private static final double HEATING = 0.05, COOLING = 0.02;

    private final ThermalReactorSpec spec;
    @SaveField private double heat;
    /** The highest multiplier the player allows, or 0 to run at the rated one. */
    @SaveField private int cap;
    /** The ticks of work left that the coolant was taken for. */
    @SaveField private int cooled;
    private int coolant = -1;
    private double load;

    private record Quote(double load, double share, long power) {}

    public ThermalReactorMachine(BlockEntityCreationInfo info, ThermalReactorSpec spec) {
        super(info, new Logic(), machine -> 1);
        this.spec = spec;
    }

    public static MachineInstanceFactory<ThermalReactorMachine> factory(ThermalReactorSpec spec) {
        return info -> new ThermalReactorMachine(info, spec);
    }

    public double heat() { return heat; }
    public double load() { return load; }
    /** The coolant in use, by its place in the specification, or -1. */
    public int coolant() { return coolant; }
    public int cap() { return cap; }

    public void setHeat(double heat) {
        this.heat = Math.clamp(heat, 0, 1);
        setChanged();
    }

    public void setCap(int cap) {
        this.cap = Math.clamp(cap, 0, MAX_CAP);
        setChanged();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (heat == 0 || getRecipeLogic().isWorking() || getOffsetTimer() % SECOND != 0) return;
            heat = heat < 0.001 ? 0 : heat * (1 - COOLING);
            load = 0;
            setChanged();
        });
    }

    // Cooling

    private static GTRecipe input(FluidStack fluid) { return GTRecipeBuilder.ofRaw().inputFluids(fluid).build(); }

    /** The strongest coolant with a full second's worth in the hatches, or -1. */
    private int findCoolant() {
        for (int i = spec.coolants().length - 1; i >= 0; i--) {
            var choice = spec.coolants()[i];
            if (RecipeHelper.matchRecipe(this, input(stack(choice.fluid(), choice.flow()))).isSuccess()) return i;
        }
        return -1;
    }

    private Quote quote(long rate, int coolant, int booster) {
        double rated = spec.rated(coolant, booster), efficiency = spec.efficiency(heat, booster);
        double load = cap == 0 ? rated : Math.min(cap, rated * ThermalReactorSpec.OVERDRIVE);
        // The hatch sets the limit, and a reactor held back by it needs less coolant.
        long limit = getDisplayGeneratorPower();
        load = Math.min(load, limit / (rate * efficiency));
        return new Quote(load, load / rated, Math.clamp((long) (rate * load * efficiency), 1, Math.max(1, limit)));
    }

    /** Takes the coolant for the next second and sets the power to what the core gives now. */
    private void nextSecond(Logic logic) {
        var job = logic.getLastRecipe();
        if (cooled > 0 || job == null) return;
        long rate = job.data.getLongOr(RATE, 0);
        int booster = Math.min(job.data.getIntOr(BOOSTER, -1), spec.boosters().length - 1);
        if (rate <= 0) return;
        coolant = findCoolant();
        var quote = quote(rate, coolant, booster);
        if (coolant >= 0 && !cool(spec.coolants()[coolant], quote.share())) {
            coolant = -1;
            quote = quote(rate, coolant, booster);
        }
        load = quote.load();
        heat += (ThermalReactorSpec.equilibrium(quote.share()) - heat) * HEATING;
        cooled = SECOND;
        logic.setPower(quote.power());
        setChanged();
    }

    private boolean cool(ThermalReactorSpec.CoolantSpec choice, double share) {
        // Past its rated multiplier the reactor takes no more coolant, so the core overheats.
        int amount = Math.max(1, (int) Math.ceil(choice.flow() * Math.min(1, share) - 1e-9));
        var caches = getRecipeLogic().getChanceCaches();
        if (!RecipeHelper.handleRecipeIO(this, input(stack(choice.fluid(), amount)), IO.IN, caches).isSuccess())
            return false;
        if (choice.result() != null) {
            // Without an output hatch, or with a full one, the spent coolant is vented.
            var spent = GTRecipeBuilder.ofRaw().outputFluids(stack(choice.result(), amount)).build();
            if (RecipeHelper.matchRecipe(this, spent).isSuccess()) RecipeHelper.handleRecipeIO(this, spent, IO.OUT, caches);
        }
        return true;
    }

    // Recipes

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        long rate = recipe.getOutputEUt().getTotalEU();
        if (!isFormed() || rate <= 0 || rate > getDisplayGeneratorPower()) return ModifierFunction.NULL;
        int coolant = findCoolant();
        return job -> {
            for (int i = spec.boosters().length - 1; i >= 0; i--) {
                var booster = spec.boosters()[i];
                if (!booster.confines(rate)) continue;
                var quote = quote(rate, coolant, i);
                var result = start(job, rate, i, quote);
                int plasma = (int) Math.ceil(quote.load() / booster.loadPerMb());
                var inputs = new ArrayList<>(result.getInputContents(FluidRecipeCapability.CAP));
                inputs.addAll(input(stack(booster.plasma(), plasma)).getInputContents(FluidRecipeCapability.CAP));
                result.inputs.put(FluidRecipeCapability.CAP, inputs);
                if (RecipeHelper.matchRecipe(this, result).isSuccess()) return result;
            }
            return start(job, rate, -1, quote(rate, coolant, -1));
        };
    }

    private static GTRecipe start(GTRecipe job, long rate, int booster, Quote quote) {
        var result = job.copy();
        result.data = result.data.copy();
        result.data.putLong(RATE, rate);
        result.data.putInt(BOOSTER, booster);
        EURecipeCapability.putEUContent(result.tickOutputs, new EnergyStack(quote.power()));
        return result;
    }

    @Override
    public boolean onWorking() {
        if (cooled > 0) cooled--;
        return super.onWorking();
    }

    private static final class Logic extends RecoverableRecipeLogic {
        @Override
        public ActionResult handleTickRecipe(GTRecipe recipe) {
            ((ThermalReactorMachine) getMachine()).nextSecond(this);
            return super.handleTickRecipe(lastRecipe);
        }

        /** Replaces the running recipe, because the tick's contents are kept for as long as it stays the same. */
        private void setPower(long power) {
            if (lastRecipe.getOutputEUt().getTotalEU() == power) return;
            lastRecipe = lastRecipe.copy();
            EURecipeCapability.putEUContent(lastRecipe.tickOutputs, new EnergyStack(power));
            lastUnrolledRecipe = lastRecipe.copy();
            getSyncDataHolder().markClientSyncFieldDirty("lastUnrolledRecipe");
        }
    }

    // Display

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager sync) {
        var widgets = super.getWidgetsForDisplay(sync);
        var heat = new DoubleSyncValue(this::heat);
        var load = new DoubleSyncValue(this::load);
        var coolant = new IntSyncValue(this::coolant);
        sync.syncValue("reactorHeat", heat);
        sync.syncValue("reactorLoad", load);
        sync.syncValue("reactorCoolant", coolant);
        widgets.add(Text.dynamic(() -> Component.translatable(KEY + "heat",
                FormattingUtil.formatNumbers(Math.round(heat.getDoubleValue() * 1000) / 10.0),
                ThermalReactorSpec.zone(heat.getDoubleValue()))).asWidget());
        widgets.add(Text.dynamic(() -> Component.translatable(KEY + "multiplier", FormattingUtil.formatNumbers(load.getDoubleValue()))).asWidget());
        widgets.add(Text.dynamic(() -> Component.translatable(KEY + "coolant", coolant.getIntValue() < 0 ?
                Component.translatable(KEY + "passive") :
                ThermalReactorSpec.name(spec.coolants()[coolant.getIntValue()].fluid()))).asWidget());
        widgets.add(Flow.row().coverChildren().childPadding(5)
                .child(new TextWidget<>(Text.lang(KEY + "cap")).addTooltipElement(Text.lang(KEY + "cap.tip")))
                .child(new TextFieldWidget().setNumbers(0, MAX_CAP).setDefaultNumber(0)
                        .value(new IntSyncValue(this::cap, this::setCap).allowC2S()).size(60, 14)));
        return widgets;
    }
}
