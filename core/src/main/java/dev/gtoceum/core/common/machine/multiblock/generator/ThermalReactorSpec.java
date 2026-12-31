// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.generator;

import com.gregtechceu.gtceu.utils.FormattingUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * What a thermal reactor loses and how it keeps that down. GTOCore's reactors and their specification are in GTOLib,
 * which is not available, so this is written from the numbers in its machine definitions and from its tooltips. They
 * leave out where the curve starts to climb and how far a reactor can be overdriven, so those are the port's own.
 *
 * @param passiveLoss the share of the energy lost without a coolant. A reactor's multiplier is one over its loss
 * @param basePeak    the efficiency at the best core heat without confinement
 * @param coolants    the coolants, from the weakest to the strongest
 * @param boosters    the confinement plasmas, from the weakest to the strongest
 */
public record ThermalReactorSpec(double passiveLoss, double basePeak, CoolantSpec[] coolants, BoosterSpec[] boosters) {
    public static final double PREHEAT_END = 0.4, SWEET_START = 0.7, SWEET_PEAK = 0.8, SWEET_END = 0.9, TARGET_HEAT = 0.85;
    /** How far a multiplier cap can drive the reactor past its rated multiplier. */
    public static final double OVERDRIVE = 1.25;
    private static final double COLD_EFFICIENCY = 0.6;

    /**
     * @param result what the coolant comes back as, if anything
     * @param flow   the most the reactor takes, in mB every 20 ticks
     */
    public record CoolantSpec(Supplier<? extends Fluid> fluid, @Nullable Supplier<? extends Fluid> result, double loss, int flow) {}

    /**
     * @param fuelRate  the EU/t of the only fuel the plasma confines, or 0 for any
     * @param reduction the share of the remaining loss that the plasma stops
     * @param loadPerMb the multiplier that 1 mB of plasma confines for a cycle
     */
    public record BoosterSpec(long fuelRate, Supplier<? extends Fluid> plasma, double reduction, double peak, int loadPerMb) {
        public boolean confines(long rate) { return fuelRate == 0 || fuelRate == rate; }
    }

    /** The multiplier at full cooling. Either index is -1 for none. */
    public double rated(int coolant, int booster) {
        double loss = coolant < 0 ? passiveLoss : coolants[coolant].loss();
        return 1 / (booster < 0 ? loss : loss * (1 - boosters[booster].reduction()));
    }

    /** The share of the multiplier that a core at this heat turns into energy. */
    public double efficiency(double heat, int booster) {
        double peak = booster < 0 ? basePeak : boosters[booster].peak();
        if (heat < PREHEAT_END) return COLD_EFFICIENCY + (1 - COLD_EFFICIENCY) * heat / PREHEAT_END;
        if (heat <= SWEET_START) return 1;
        if (heat < SWEET_PEAK) return 1 + (peak - 1) * (heat - SWEET_START) / (SWEET_PEAK - SWEET_START);
        if (heat <= SWEET_END) return peak;
        return peak - (peak - 1) * Math.min(1, (heat - SWEET_END) / (1 - SWEET_END));
    }

    /** The heat a core settles at when it runs at this share of its rated multiplier. */
    public static double equilibrium(double share) { return Math.min(1, TARGET_HEAT * share); }

    /** The state of a core at this heat, for the display. */
    public static Component zone(double heat) {
        var name = heat < PREHEAT_END ? "preheating" : heat <= SWEET_START ? "stable" : heat <= SWEET_END ? "optimal" : "overheated";
        return Component.translatable("gtoceum_core.thermal_reactor.zone." + name);
    }

    /** An amount of the fluid. Registrate's fluid entries give the flowing one, which no recipe takes. */
    static FluidStack stack(Supplier<? extends Fluid> fluid, int amount) {
        return new FluidStack(fluid.get() instanceof FlowingFluid flowing ? flowing.getSource() : fluid.get(), amount);
    }

    public static Component name(Supplier<? extends Fluid> fluid) { return stack(fluid, 1).getHoverName(); }

    static String number(double value) {
        return value == Math.rint(value) ? String.format(Locale.ROOT, "%,.0f", value) : String.format(Locale.ROOT, "%,.1f", value);
    }

    private static String percent(double share) { return Math.round(share * 100) + "%"; }

    private static MutableComponent line(String key, Object... args) {
        return Component.translatable("gtoceum_core.thermal_reactor.tooltip." + key, args).withStyle(ChatFormatting.GRAY);
    }

    public List<Component> tooltip() {
        var lines = new ArrayList<Component>();
        lines.add(line("loss", number(rated(-1, -1))));
        for (var coolant : coolants) {
            String multiplier = number(1 / coolant.loss()), flow = FormattingUtil.formatNumbers(coolant.flow() / 20.0);
            lines.add(coolant.result() == null ? line("coolant", name(coolant.fluid()), multiplier, flow) :
                    line("coolant_return", name(coolant.fluid()), multiplier, flow, name(coolant.result())));
        }
        if (boosters.length > 0 && boosters[0].fuelRate() > 0) {
            var names = Component.empty();
            for (var booster : boosters) {
                FormattingUtil.combineComponents(names, name(booster.plasma()));
            }
            var booster = boosters[0];
            lines.add(line("matched", number(1 / (1 - booster.reduction())), percent(booster.peak()),
                    FormattingUtil.formatNumbers(booster.loadPerMb())));
            lines.add(line("matched_plasmas", names));
        } else for (var booster : boosters) {
            lines.add(line("plasma", name(booster.plasma()), number(1 / (1 - booster.reduction())), percent(booster.peak()),
                    FormattingUtil.formatNumbers(booster.loadPerMb())));
        }
        lines.add(line("heat", percent(SWEET_START), percent(SWEET_END), percent(basePeak)));
        lines.add(line("cap"));
        lines.add(line("safe"));
        return lines;
    }
}
