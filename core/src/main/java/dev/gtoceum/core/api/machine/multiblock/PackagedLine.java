// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;
import appeng.crafting.pattern.AEProcessingPattern;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Resolve one concrete bill of materials for a deterministic sequence. Only earlier outputs can feed later inputs. */
public final class PackagedLine {
    private final Map<AEKey, Long> inputs = new LinkedHashMap<>();
    private final Map<AEKey, Long> outputs = new LinkedHashMap<>();
    private final Map<AEKey, Long> tools = new LinkedHashMap<>();
    private final List<GTRecipe> steps;
    private long ticks;
    private long cost;

    private PackagedLine(List<GTRecipe> steps) { this.steps = List.copyOf(steps); }

    public static PackagedLine build(List<GTRecipe> steps, long voltage) {
        if (steps.isEmpty() || steps.size() > 4) return null;
        var line = new PackagedLine(steps);
        try {
            for (var step : steps) {
                long rate = step.getInputEUt().getTotalEU();
                if (rate <= 0 || rate > voltage || step.duration < 1 || !step.tickOutputs.isEmpty() ||
                        step.tickInputs.keySet().stream().anyMatch(cap -> cap != EURecipeCapability.CAP) ||
                        !step.ingredientActions.isEmpty() || !line.collect(step, true) || !line.collect(step, false)) return null;
                line.ticks = Math.addExact(line.ticks, step.duration);
                line.cost = Math.addExact(line.cost, Math.multiplyExact(rate, step.duration));
            }
        } catch (ArithmeticException overflow) { return null; }
        if (line.ticks > Integer.MAX_VALUE || line.inputs.isEmpty() || line.outputs.isEmpty() ||
                line.inputs.size() + line.tools.size() > AEProcessingPattern.MAX_INPUT_SLOTS ||
                line.outputs.size() > AEProcessingPattern.MAX_OUTPUT_SLOTS ||
                line.tools.keySet().stream().anyMatch(line.inputs::containsKey)) return null;
        return line;
    }

    private boolean collect(GTRecipe step, boolean input) {
        var contents = input ? step.inputs : step.outputs;
        var required = new LinkedHashMap<AEKey, Long>();
        for (var entry : contents.entrySet()) {
            if (entry.getKey() != ItemRecipeCapability.CAP && entry.getKey() != FluidRecipeCapability.CAP) return false;
            for (var content : entry.getValue()) {
                if (content.chance() == 0 ? !input : content.isChanced()) return false;
                AEKey key;
                long amount;
                if (content.content() instanceof SizedIngredient item) {
                    var values = SizedIngredientExtensions.getItems(item);
                    if (values.length == 0 || values[0].isEmpty()) return false;
                    key = AEItemKey.of(values[0]);
                    amount = item.count();
                } else if (content.content() instanceof SizedFluidIngredient fluid) {
                    var values = SizedIngredientExtensions.getFluids(fluid);
                    if (values.length == 0 || values[0].isEmpty()) return false;
                    key = AEFluidKey.of(values[0]);
                    amount = fluid.amount();
                } else return false;
                if (amount <= 0) return false;
                if (content.chance() == 0) {
                    if (required.merge(key, amount, Math::addExact) > Integer.MAX_VALUE) return false;
                    continue;
                }
                if (input) {
                    long available = outputs.getOrDefault(key, 0L);
                    if (amount >= available) outputs.remove(key);
                    else outputs.put(key, available - amount);
                    amount -= Math.min(available, amount);
                }
                if (amount > 0 && (input ? inputs : outputs).merge(key, amount, Math::addExact) > Integer.MAX_VALUE)
                    return false;
            }
        }
        // A step needs all its catalysts at once. Later steps can reuse the same stock.
        required.forEach((key, count) -> tools.merge(key, count, Math::max));
        return true;
    }

    private static List<GenericStack> stacks(Map<AEKey, Long> map) {
        var list = new ArrayList<GenericStack>();
        map.forEach((key, count) -> list.add(new GenericStack(key, count)));
        return list;
    }

    public GTRecipe job(boolean encode) {
        var builder = GTORecipeTypes.ENCAPSULATED_JOB.recipeBuilder("packaged_line");
        if (encode) return builder.inputItems(AEItems.BLANK_PATTERN.asItem())
                .outputItems(PatternDetailsHelper.encodeProcessingPattern(stacks(inputs), stacks(outputs)))
                .duration(20).EUt(30).build();
        inputs.forEach((key, n) -> {
            if (key instanceof AEItemKey item) builder.inputItems(item.toStack(n.intValue()));
            else builder.inputFluids(((AEFluidKey) key).toStack(n.intValue()));
        });
        tools.forEach((key, n) -> {
            if (key instanceof AEItemKey item) builder.notConsumable(item.toStack(n.intValue()));
            else builder.notConsumableFluid(((AEFluidKey) key).toStack(n.intValue()));
        });
        outputs.forEach((key, n) -> {
            if (key instanceof AEItemKey item) builder.outputItems(item.toStack(n.intValue()));
            else builder.outputFluids(((AEFluidKey) key).toStack(n.intValue()));
        });
        for (var step : steps) step.conditions.forEach(builder::addCondition);
        return builder.duration((int) ticks).EUt(1 + (cost - 1) / ticks).build();
    }
}
