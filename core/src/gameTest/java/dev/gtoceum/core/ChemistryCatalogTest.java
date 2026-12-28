// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.chemistry.machine.ProcessMachines;
import cc.aoii.chemistry.machine.VesselCondition;
import cc.aoii.chemistry.reaction.Equation;
import cc.aoii.chemistry.reaction.ReactionCatalog.Equipment;
import cc.aoii.chemistry.reaction.ReactionCatalog.Group;
import cc.aoii.chemistry.reaction.ReactionCatalog.Plan;
import cc.aoii.chemistry.reaction.Reactions;
import cc.aoii.chemistry.reaction.Species;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Check actual GT recipes after replacement, including both kinds of native derivative. */
final class ChemistryCatalogTest {
    private ChemistryCatalogTest() {}

    static void check(GameTestHelper h) {
        for (var plan : Reactions.CATALOG.plans()) {
            checkRoute(h, plan, plan.route().equipment());
            if (plan.route().equipment() == Equipment.REACTOR) checkRoute(h, plan, Equipment.LARGE_REACTOR);
            for (var cut : plan.distilleryCuts()) {
                var still = GTRecipeTypes.DISTILLERY_RECIPES;
                var product = BuiltInRegistries.FLUID.getKey(fluid(cut.fluid()).getFluid());
                var key = still.get().id.withSuffix("/" + plan.route().path() + "_to_" + product.getPath());
                var job = recipe(h, still, key);
                var inlet = RecipeHelper.getInputFluids(job);
                int full = cut.batch().inputs().values().iterator().next();
                h.assertTrue(inlet.size() == 1 && inlet.getFirst().getAmount() > 0
                                && full % inlet.getFirst().getAmount() == 0, "Invalid distillery feed " + key);
                // GT chooses a different scale for each cut. Compare like volumes, including solid recovery.
                checkBatch(h, job, cut.batch(), cut.circuit(), full / inlet.getFirst().getAmount());
            }
        }
    }

    private static GTRecipe recipe(GameTestHelper h, GTRecipeTypeEntry type, Identifier key) {
        var entry = h.getLevel().recipeAccess().recipeMap().byKey(ResourceKey.create(Registries.RECIPE, key));
        h.assertTrue(entry != null && entry.value() instanceof GTRecipe recipe && recipe.getType() == type.get(),
                "Missing or replaced Chemistry program " + key);
        return (GTRecipe) entry.value();
    }

    private static void checkRoute(GameTestHelper h, Plan plan, Equipment vessel) {
        GTRecipeTypeEntry type = switch (vessel) {
            case REACTOR -> GTRecipeTypes.CHEMICAL_RECIPES;
            case LARGE_REACTOR -> GTRecipeTypes.LARGE_CHEMICAL_RECIPES;
            case MIXER -> GTRecipeTypes.MIXER_RECIPES;
            case CENTRIFUGE -> GTRecipeTypes.CENTRIFUGE_RECIPES;
            case ELECTROLYZER -> GTRecipeTypes.ELECTROLYZER_RECIPES;
            case DISTILLATION -> GTRecipeTypes.DISTILLATION_RECIPES;
            case BLAST_FURNACE -> GTRecipeTypes.BLAST_RECIPES;
            case REACTION_FURNACE -> GTORecipeTypes.REACTION_FURNACE_RECIPES;
            case GAS_COMPRESSOR -> GTORecipeTypes.GAS_COMPRESSOR_RECIPES;
            case RETORT -> ProcessMachines.RETORT;
            case EVAPORATOR -> ProcessMachines.EVAPORATOR;
            case FILTER_PRESS -> ProcessMachines.FILTER_PRESS;
            case VACUUM_FREEZER -> GTRecipeTypes.VACUUM_RECIPES;
            case FLUID_HEATER -> GTRecipeTypes.FLUID_HEATER_RECIPES;
            case DISTILLERY -> GTRecipeTypes.DISTILLERY_RECIPES;
            case DEHYDRATOR -> GTORecipeTypes.DEHYDRATOR_RECIPES;
            case EVAPORATION_PLANT -> GTORecipeTypes.EVAPORATION_RECIPES;
        };
        var typeId = type.get().id;
        var key = plan.route().group() == Group.BASE ? typeId.withSuffix("/" + plan.route().path())
                : GtoceumCore.id(typeId.getPath() + "/" + plan.route().path());
        var job = recipe(h, type, key);
        var route = plan.route();
        h.assertTrue(plan.reaction().equals(job.data.getStringOr("chemistry_reaction", ""))
                        && route.direction().name().toLowerCase(Locale.ROOT)
                        .equals(job.data.getStringOr("chemistry_direction", ""))
                        && route.cost().ticks() == job.duration && route.cost().euPerTick() == job.getInputEUt().voltage()
                        && route.coilKelvin() == job.data.getIntOr("ebf_temp", 0)
                        && route.equipment().controlled() == job.conditions.stream().anyMatch(VesselCondition.class::isInstance),
                "Wrong direction, cost or conditions for " + key);
        checkBatch(h, job, plan.equation(), route.circuit(), 1);
    }

    private static void checkBatch(GameTestHelper h, GTRecipe job, Equation equation, int circuit, int factor) {
        checkFluids(h, job.id, equation.inputs(), RecipeHelper.getInputFluids(job), factor);
        checkFluids(h, job.id, equation.outputs(), RecipeHelper.getOutputFluids(job), factor);
        var items = job.getInputContents(ItemRecipeCapability.CAP);
        int in = 0;
        if (circuit != 0) {
            var selector = items.get(in++);
            h.assertTrue(selector.chance() == 0 &&
                    ItemRecipeCapability.CAP.of(selector.content()).test(IntCircuitBehaviour.stack(circuit)),
                    "Wrong reusable circuit for " + job.id);
        }
        for (var entry : equation.inputs().entrySet()) {
            var substance = entry.getKey();
            if (substance.form() != Species.Form.DUST) continue;
            var dust = GTRegistries.MATERIALS.getValue(Identifier.parse(substance.id()));
            var stack = ChemicalHelper.get(TagPrefix.dust, dust, entry.getValue());
            var feed = ItemRecipeCapability.CAP.of(items.get(in++).content());
            h.assertTrue(!stack.isEmpty() && feed.test(stack) && feed.count() * factor == entry.getValue(),
                    "Wrong dust input " + substance.id() + " in " + job.id);
        }
        var solids = RecipeHelper.getOutputItems(job);
        int out = 0;
        for (var entry : equation.outputs().entrySet()) {
            var substance = entry.getKey();
            if (substance.form() != Species.Form.DUST) continue;
            var dust = GTRegistries.MATERIALS.getValue(Identifier.parse(substance.id()));
            var product = solids.get(out++);
            h.assertTrue(product.is(ChemicalHelper.get(TagPrefix.dust, dust).getItem())
                            && product.getCount() * factor == entry.getValue(),
                    "Wrong dust output " + substance.id() + " in " + job.id);
        }
        h.assertTrue(in == items.size() && out == solids.size(), "Unexpected item slots in " + job.id);
    }

    private static void checkFluids(GameTestHelper h, Identifier key, Map<Species, Integer> expected,
                                    List<FluidStack> actual, int factor) {
        int tank = 0;
        for (var entry : expected.entrySet()) {
            var substance = entry.getKey();
            if (substance.form() == Species.Form.DUST) continue;
            var stack = actual.get(tank++);
            h.assertTrue(stack.getFluid() == fluid(substance).getFluid() && stack.getAmount() * factor == entry.getValue(),
                    "Wrong fluid, phase, slot or amount for " + substance.id() + " in " + key);
        }
        h.assertTrue(tank == actual.size(), "Unexpected fluids in " + key);
    }

    private static FluidStack fluid(Species substance) {
        var phase = substance.form() == Species.Form.GAS ? FluidStorageKeys.GAS : FluidStorageKeys.LIQUID;
        return GTRegistries.MATERIALS.getValue(Identifier.parse(substance.id())).getFluid(phase, 1);
    }
}
