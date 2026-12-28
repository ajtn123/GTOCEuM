// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.chemistry;

import cc.aoii.chemistry.machine.ChamberPressure;
import cc.aoii.chemistry.machine.ChamberProgram;
import cc.aoii.chemistry.machine.ChamberRecipeLogic;
import cc.aoii.chemistry.machine.VesselCondition;
import cc.aoii.chemistry.reaction.OperatingWindow.Limit;
import cc.aoii.chemistry.reaction.OperatingWindow.Point;
import cc.aoii.chemistry.reaction.ReactionCatalog.Direction;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The recipe viewer assumes the best coils. A formed plant uses its actual rating and the next targets. */
public final class ChamberInformation {
    private static final String KEY = "gtoceum_core.chamber.";

    private ChamberInformation() {}

    public static List<Component> guide(GTRecipe recipe) {
        var program = ChamberRecipeLogic.program(recipe);
        if (program == null) return List.of();
        var range = program.window();
        var best = range.fastest(ChamberProgram.rating(ChamberProgram.MAX_KELVIN));
        return List.of(Component.translatable(KEY + "plant", direction(program)),
                VesselCondition.range(range, null), fastest(best), extraNitrogen(best),
                Component.translatable(KEY + "plant_hint"));
    }

    static List<Component> preview(ChamberRecipeLogic logic, int slot) {
        var next = logic.preview(slot);
        if (next == null) return List.of();
        var program = next.program();
        var range = program.window();
        var best = range.fastest(logic.rating());
        boolean supported = range.limit(logic.rating(), best) == Limit.NONE;
        var rows = new ArrayList<Component>(6);
        rows.add(Component.translatable(KEY + "next", direction(program), next.point().kelvin(), next.point().kpa()));
        rows.add(VesselCondition.range(range, supported ? logic.rating() : null));
        if (next.limit() == Limit.NONE) {
            rows.add(Component.translatable("gregtech_chemistry.vessel.preview", next.cost().ticks(),
                    next.cost().euPerTick()));
            int parallels = logic.requested(slot);
            rows.add(parallels == 1 ? extraNitrogen(next.point()) : Component.translatable(KEY + "gas_target",
                    parallels, ChamberPressure.required(next.point().kpa(), parallels)));
        } else {
            rows.add(problem(next.limit()));
        }
        if (!supported) rows.add(Component.translatable(KEY + "coil", logic.heatLimit(), range.minKelvin()));
        else if (!best.equals(next.point())) rows.add(fastest(best));
        var source = logic.nextTemplate(slot);
        // Never imply a random yield is guaranteed or expose a future roll.
        if (source.outputs.values().stream().noneMatch(group -> group.stream().anyMatch(c -> c.isChanced()))) {
            var products = outputs(source);
            if (products != null) rows.add(Component.translatable(KEY + "yield", products));
        }
        return rows;
    }

    static Component outputs(GTRecipe job) {
        if (job == null) return null;
        var line = Component.empty();
        for (var item : RecipeHelper.getOutputItems(job)) {
            if (!line.getSiblings().isEmpty()) line.append(", ");
            line.append(Component.translatable(KEY + "items", item.getCount(), item.getHoverName()));
        }
        for (var fluid : RecipeHelper.getOutputFluids(job)) {
            if (!line.getSiblings().isEmpty()) line.append(", ");
            line.append(Component.translatable(KEY + "fluid", fluid.getAmount(), fluid.getHoverName()));
        }
        return line.getSiblings().isEmpty() ? null : line;
    }

    private static Component direction(ChamberProgram program) {
        return Component.translatable(KEY + (program.direction() == Direction.REVERSE ? "reverse" : "forward"));
    }

    private static Component fastest(Point point) {
        return Component.translatable(KEY + "fastest", point.kelvin(), point.kpa());
    }

    private static Component extraNitrogen(Point point) {
        return Component.translatable(KEY + "gas_extra", ChamberPressure.perExtraBatch(point.kpa()));
    }

    static Component problem(Limit limit) {
        if (limit == Limit.VOLTAGE) return Component.translatable("gtceu.recipe_modifier.insufficient_voltage");
        return Component.translatable("gregtech_chemistry.vessel." + limit.name().toLowerCase(Locale.ROOT));
    }
}
