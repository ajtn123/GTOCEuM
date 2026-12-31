// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.chemistry;

import cc.aoii.chemistry.machine.ChamberPressure;
import cc.aoii.chemistry.machine.ChamberProgram;
import cc.aoii.chemistry.machine.ChamberRecipeLogic;
import cc.aoii.chemistry.machine.LargeReactorMachine;
import cc.aoii.chemistry.machine.ReactorShell;
import cc.aoii.chemistry.machine.VesselCondition;
import cc.aoii.chemistry.reaction.OperatingWindow.Limit;
import cc.aoii.chemistry.reaction.OperatingWindow.Point;
import cc.aoii.chemistry.reaction.ReactionCatalog.Direction;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import net.minecraft.network.chat.Component;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** The recipe viewer assumes the best coils. A formed plant uses its actual rating and the next targets. */
public final class ChamberInformation {
    private static final String KEY = "gtoceum_core.chamber.";

    private ChamberInformation() {}

    public static List<Component> guide(GTRecipe recipe) {
        boolean large = recipe.recipeType == GTRecipeTypes.LARGE_CHEMICAL_RECIPES.get();
        var program = ChamberRecipeLogic.program(recipe);
        if (program == null) return large ? List.of(LargeReactorMachine.liningHint(recipe)) : List.of();
        var range = program.window();
        var best = range.fastest(ChamberProgram.rating(ChamberProgram.MAX_KELVIN));
        var rows = new ArrayList<Component>(6);
        if (large) rows.add(LargeReactorMachine.liningHint(recipe));
        rows.add(Component.translatable(KEY + "plant", direction(program)));
        rows.add(VesselCondition.range(range, null));
        rows.add(automatic(best));
        if (large && recipe.data.getBooleanOr("chemistry_steel", false)) {
            var steel = range.fastest(ReactorShell.STEEL_LIMIT);
            rows.add(Component.translatable(KEY + "steel", formatNumbers(steel.kelvin()), formatNumbers(steel.kpa())));
        }
        rows.add(service(program, best, 1));
        rows.add(Component.translatable(KEY + "plant_hint"));
        return rows;
    }

    static List<Component> preview(ChamberRecipeLogic logic, int slot) {
        var next = logic.preview(slot);
        if (next == null) return List.of();
        var program = next.program();
        var range = program.window();
        var best = range.fastest(logic.rating());
        boolean supported = range.limit(logic.rating(), best) == Limit.NONE;
        var rows = new ArrayList<Component>(6);
        rows.add(Component.translatable(KEY + "next", direction(program), formatNumbers(next.point().kelvin()),
                formatNumbers(next.point().kpa())));
        // The normal reactor range starts at atmospheric pressure. Plant settings can include a pump.
        if (program.vacuumAssist()) {
            int high = supported ? Math.min(logic.heatLimit(), range.maxKelvin()) : range.maxKelvin();
            rows.add(Component.translatable("gregtech_chemistry.vessel.window",
                    formatNumbers(range.minKelvin()), formatNumbers(high), formatNumbers(ChamberPressure.MIN_KPA),
                            formatNumbers(range.maxKpa())));
        } else {
            rows.add(VesselCondition.range(range, supported ? logic.rating() : null));
        }
        if (next.limit() == Limit.NONE) {
            rows.add(Component.translatable("gregtech_chemistry.vessel.preview", formatNumbers(next.cost().ticks()),
                    formatNumbers(next.cost().euPerTick())));
            rows.add(service(program, next.point(), logic.requested(slot)));
        } else {
            rows.add(problem(next.limit()));
        }
        if (!supported) rows.add(Component.translatable(KEY + "coil", formatNumbers(logic.heatLimit()),
                formatNumbers(range.minKelvin())));
        else if (!best.equals(next.point())) rows.add(automatic(best));
        return rows;
    }

    /** The next request is a base quote. Only the admitted job knows its final parallel count and overclocks. */
    public static Component requestedCost(ChamberRecipeLogic logic, int slot) {
        var recipe = logic.nextTemplate(slot);
        if (recipe == null) return null;
        var preview = logic.preview(slot);
        if (preview != null && preview.limit() != Limit.NONE) return null;
        int ticks = preview == null ? recipe.duration : preview.cost().ticks();
        int count = logic.requested(slot);
        var charge = recipe.getInputEUt();
        if (preview != null) charge = charge.withVoltage(preview.cost().euPerTick());
        var draw = BigInteger.valueOf(charge.getTotalEU()).multiply(BigInteger.valueOf(count));
        return Component.translatable(KEY + "requested_cost", formatNumbers(count), formatNumbers(ticks),
                formatNumbers(draw), formatNumbers(draw.multiply(BigInteger.valueOf(ticks))));
    }

    public static Component paidCost(GTRecipe job) {
        if (job == null) return null;
        var total = BigInteger.valueOf(job.getInputEUt().getTotalEU()).multiply(BigInteger.valueOf(job.duration));
        return Component.translatable(KEY + "job_cost", formatNumbers(job.parallels), formatNumbers(job.duration),
                formatNumbers(total));
    }

    static Component outputs(GTRecipe job) {
        if (job == null) return null;
        var line = Component.empty();
        for (var item : RecipeHelper.getOutputItems(job)) {
            FormattingUtil.combineComponents(line, Component.translatable(KEY + "items",
                    formatNumbers(item.getCount()), item.getHoverName()));
        }
        for (var fluid : RecipeHelper.getOutputFluids(job)) {
            FormattingUtil.combineComponents(line, Component.translatable(KEY + "fluid",
                    formatNumbers(fluid.getAmount()), fluid.getHoverName()));
        }
        return line.getSiblings().isEmpty() ? null : line;
    }

    private static Component direction(ChamberProgram program) {
        return Component.translatable(KEY + (program.direction() == Direction.REVERSE ? "reverse" : "forward"));
    }

    private static Component automatic(Point point) {
        return Component.translatable(KEY + "standard", formatNumbers(point.kelvin()), formatNumbers(point.kpa()));
    }

    private static Component service(ChamberProgram program, Point point, int parallels) {
        if (ChamberPressure.belowAtmosphere(point.kpa())) {
            return Component.translatable(KEY + "vacuum_target", formatNumbers(parallels),
                    formatNumbers(ChamberPressure.vacuumRequired(point.kpa(), parallels)));
        }
        if (program.vacuumAssist() && point.kpa() == ChamberPressure.ATMOSPHERE) {
            return Component.translatable(KEY + "vacuum_range", ChamberPressure.MIN_KPA,
                    ChamberPressure.ATMOSPHERE - 1, ChamberPressure.KPA_PER_TIER);
        }
        return parallels == 1 ? Component.translatable(KEY + "gas_extra",
                formatNumbers(ChamberPressure.perExtraBatch(point.kpa())))
                : Component.translatable(KEY + "gas_target", formatNumbers(parallels),
                formatNumbers(ChamberPressure.required(point.kpa(), parallels)));
    }

    static Component problem(Limit limit) {
        if (limit == Limit.VOLTAGE) return Component.translatable("gtceu.recipe_modifier.insufficient_voltage");
        return Component.translatable("gregtech_chemistry.vessel." + limit.name().toLowerCase(Locale.ROOT));
    }
}
