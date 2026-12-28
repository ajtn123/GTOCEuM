// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.chemistry.electrochemistry.HalfReaction;
import cc.aoii.chemistry.machine.ProcessMachines;
import cc.aoii.chemistry.machine.VesselCondition;
import cc.aoii.chemistry.material.InorganicCompounds;
import cc.aoii.chemistry.reaction.Equation;
import cc.aoii.chemistry.reaction.ReactionCatalog.Equipment;
import cc.aoii.chemistry.reaction.ReactionCatalog.Group;
import cc.aoii.chemistry.reaction.ReactionCatalog.Plan;
import cc.aoii.chemistry.reaction.Reactions;
import cc.aoii.chemistry.reaction.Species;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Check actual GT recipes after replacement, including both kinds of native derivative. */
final class ChemistryCatalogTest {
    private ChemistryCatalogTest() {}

    static void check(GameTestHelper h) {
        ChemistryCraftTest.check(h);
        for (var type : List.of(GTRecipeTypes.CHEMICAL_RECIPES, GTRecipeTypes.LARGE_CHEMICAL_RECIPES)) {
            var shortcut = type.get().id.withSuffix("/formic_acid");
            h.assertTrue(h.getLevel().recipeAccess().recipeMap().byKey(ResourceKey.create(Registries.RECIPE, shortcut)) == null,
                    "Unexpected CO2 and water shortcut in a Solvay reactor " + shortcut);
        }
        checkSpecials(h);
        checkElectrodes(h);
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

    private static void checkSpecials(GameTestHelper h) {
        var type = GTRecipeTypes.ELECTROLYZER_RECIPES;
        for (var program : Reactions.CATALOG.specials()) {
            var route = program.route();
            var key = route.group() == Group.BASE ? type.get().id.withSuffix("/" + route.path())
                    : GtoceumCore.id(type.get().id.getPath() + "/" + route.path());
            var job = recipe(h, type, key);
            h.assertTrue(program.reaction().equals(job.data.getStringOr("chemistry_reaction", ""))
                            && job.duration == route.cost().ticks() && job.getInputEUt().voltage() == route.cost().euPerTick(),
                    "Missing exception costs or metadata for " + key);
            switch (program) {
                case SPHALERITE -> {
                    checkSpecialItems(h, job, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Sphalerite, 2),
                            ChemicalHelper.get(TagPrefix.dust, GTMaterials.Zinc),
                            ChemicalHelper.get(TagPrefix.dust, GTMaterials.Sulfur),
                            ChemicalHelper.get(TagPrefix.dust, GTMaterials.Gallium));
                    h.assertTrue(job.getOutputContents(ItemRecipeCapability.CAP).getLast().chance() == 750,
                            "Expected a 7.5% gallium roll in " + key);
                }
                case SAND -> checkSpecialItems(h, job, new ItemStack(Items.SAND, 8),
                        ChemicalHelper.get(TagPrefix.dust, GTMaterials.SiliconDioxide));
                case BONE_MEAL -> checkSpecialItems(h, job, new ItemStack(Items.BONE_MEAL, 3),
                        ChemicalHelper.get(TagPrefix.dust, GTMaterials.Calcium));
                case TRINIUM_COMPOUND -> checkSpecialItems(h, job,
                        ChemicalHelper.get(TagPrefix.dust, GTOMaterials.TriniumCompound, 14),
                        ChemicalHelper.get(TagPrefix.dust, GTMaterials.Trinium, 3),
                        ChemicalHelper.get(TagPrefix.dust, GTMaterials.Actinium, 3),
                        ChemicalHelper.get(TagPrefix.dust, GTMaterials.Selenium, 4),
                        ChemicalHelper.get(TagPrefix.dust, GTMaterials.Astatine, 4));
                case RAW_ALUMINUM -> {
                    checkSpecialItems(h, job, ChemicalHelper.get(TagPrefix.dust, InorganicCompounds.Alumina, 10),
                            GTOItems.RAW_ALUMINUM.asStack(4),
                            ChemicalHelper.get(TagPrefix.dust, InorganicCompounds.SodiumFluoride, 6),
                            ChemicalHelper.get(TagPrefix.dust, InorganicCompounds.AluminiumTrifluoride, 4));
                    var bath = RecipeHelper.getInputFluids(job);
                    var gas = RecipeHelper.getOutputFluids(job);
                    h.assertTrue(bath.size() == 1 && bath.getFirst().is(InorganicCompounds.SodiumHexafluoroaluminate.getFluid())
                                    && bath.getFirst().getAmount() == 1000 && gas.size() == 1
                                    && gas.getFirst().is(GTMaterials.Oxygen.getFluid()) && gas.getFirst().getAmount() == 6000,
                            "Changed aluminum electrolyte or oxygen recovery in " + key);
                }
            }
        }
    }

    private static void checkSpecialItems(GameTestHelper h, GTRecipe job, ItemStack input, ItemStack... outputs) {
        var items = job.getInputContents(ItemRecipeCapability.CAP);
        var feed = ItemRecipeCapability.CAP.of(items.getFirst().content());
        var products = RecipeHelper.getOutputItems(job);
        h.assertTrue(items.size() == 1 && !input.isEmpty() && feed.test(input) && feed.count() == input.getCount()
                        && products.size() == outputs.length, "Changed feed or output slots in " + job.id);
        for (int i = 0; i < outputs.length; i++) {
            var product = products.get(i);
            h.assertTrue(!product.isEmpty() && product.is(outputs[i].getItem()) && product.getCount() == outputs[i].getCount(),
                    "Wrong product in slot " + i + " of " + job.id);
        }
    }

    private static void checkElectrodes(GameTestHelper h) {
        var type = GTORecipeTypes.ELECTROPLATING_RECIPES;
        for (var program : Reactions.CATALOG.electrodes()) {
            var key = GtoceumCore.id(type.get().id.getPath() + "/" + program.path());
            var job = recipe(h, type, key);
            var half = HalfReaction.decode(job.data.getCompound(HalfReaction.KEY).orElseThrow());
            h.assertTrue(program.transfer().equals(half.transfer()) && program.cost().ticks() == job.duration
                            && program.cost().euPerTick() == job.getInputEUt().voltage(),
                    "Changed ions, medium or cost for " + key);
            if (program.custom()) continue;
            checkFluids(h, key, program.inputs(), RecipeHelper.getInputFluids(job), 1);
            checkFluids(h, key, program.outputs(), RecipeHelper.getOutputFluids(job), 1);
            var items = job.getInputContents(ItemRecipeCapability.CAP);
            var tool = switch (program.tool()) {
                case PLATINUM_PLATE -> ChemicalHelper.get(TagPrefix.plate, GTMaterials.Platinum);
                case CARBON_FIBER_PLATE -> GTItems.CARBON_FIBER_PLATE.asStack();
                case GRAPHENE_FOILS -> ChemicalHelper.get(TagPrefix.foil, GTMaterials.Graphene, 16);
                default -> ItemStack.EMPTY;
            };
            if (!tool.isEmpty()) {
                var reagent = items.getFirst();
                var ingredient = ItemRecipeCapability.CAP.of(reagent.content());
                h.assertTrue(reagent.chance() == 0 && ingredient.count() == tool.getCount() && ingredient.test(tool),
                        "Missing reusable electrode material in " + key);
            }
            checkSolids(h, job, program.inputs(), program.outputs(), tool.isEmpty() ? 0 : 1, 1);
        }
    }

    static GTRecipe recipe(GameTestHelper h, GTRecipeTypeEntry type, Identifier key) {
        var entry = h.getLevel().recipeAccess().recipeMap().byKey(ResourceKey.create(Registries.RECIPE, key));
        h.assertTrue(entry != null && entry.value() instanceof GTRecipe recipe && recipe.getType() == type.get(),
                "Missing or replaced Chemistry program " + key);
        var job = (GTRecipe) entry.value();
        // A recipe can exist by ID but still be hidden behind another recipe in the ingredient tree.
        var found = type.get().db().find(Map.of(
                ItemRecipeCapability.CAP, List.copyOf(RecipeHelper.getInputItems(job)),
                FluidRecipeCapability.CAP, List.copyOf(RecipeHelper.getInputFluids(job))),
                candidate -> key.equals(candidate.id));
        h.assertTrue(found != null && type.get().getRecipesInCategory(job.recipeCategory).contains(job),
                "Unreachable through machine lookup or missing from the viewer category " + key);
        return job;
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
            case COMPACT_GAS_COMPRESSOR -> ProcessMachines.COMPACT_GAS_COMPRESSOR;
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
        int heat = route.coil().resolve(s -> GTRegistries.MATERIALS.getValue(Identifier.parse(s.id())).getBlastTemperature());
        h.assertTrue(plan.reaction().equals(job.data.getStringOr("chemistry_reaction", ""))
                        && route.direction().name().toLowerCase(Locale.ROOT)
                        .equals(job.data.getStringOr("chemistry_direction", ""))
                        && route.cost().ticks() == job.duration && route.cost().euPerTick() == job.getInputEUt().voltage()
                        && heat == job.data.getIntOr("ebf_temp", 0)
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
        checkSolids(h, job, equation.inputs(), equation.outputs(), in, factor);
    }

    private static void checkSolids(GameTestHelper h, GTRecipe job, Map<Species, Integer> inputs,
                                    Map<Species, Integer> outputs, int in, int factor) {
        var items = job.getInputContents(ItemRecipeCapability.CAP);
        for (var entry : inputs.entrySet()) {
            var substance = entry.getKey();
            if (!substance.form().solid()) continue;
            var stack = solid(substance, entry.getValue());
            var feed = ItemRecipeCapability.CAP.of(items.get(in++).content());
            h.assertTrue(!stack.isEmpty() && feed.test(stack) && feed.count() * factor == entry.getValue(),
                    "Wrong solid input " + substance.id() + " in " + job.id);
        }
        var solids = RecipeHelper.getOutputItems(job);
        int out = 0;
        for (var entry : outputs.entrySet()) {
            var substance = entry.getKey();
            if (!substance.form().solid()) continue;
            var product = solids.get(out++);
            var expected = solid(substance, entry.getValue());
            h.assertTrue(!expected.isEmpty() && product.is(expected.getItem()) && product.getCount() * factor == entry.getValue(),
                    "Wrong solid output " + substance.id() + " in " + job.id);
        }
        h.assertTrue(in == items.size() && out == solids.size(), "Unexpected item slots in " + job.id);
    }

    private static void checkFluids(GameTestHelper h, Identifier key, Map<Species, Integer> expected,
                                    List<FluidStack> actual, int factor) {
        int tank = 0;
        for (var entry : expected.entrySet()) {
            var substance = entry.getKey();
            if (substance.form().solid()) continue;
            var stack = actual.get(tank++);
            h.assertTrue(stack.getFluid() == fluid(substance).getFluid() && stack.getAmount() * factor == entry.getValue(),
                    "Wrong fluid, phase, slot or amount for " + substance.id() + " in " + key);
        }
        h.assertTrue(tank == actual.size(), "Unexpected fluids in " + key);
    }

    private static ItemStack solid(Species substance, int count) {
        var prefix = switch (substance.form()) {
            case DUST -> TagPrefix.dust;
            case INGOT -> TagPrefix.ingot;
            case HOT_INGOT -> TagPrefix.ingotHot;
            default -> throw new AssertionError("Unexpected solid form " + substance.form());
        };
        return ChemicalHelper.get(prefix, GTRegistries.MATERIALS.getValue(Identifier.parse(substance.id())), count);
    }

    private static FluidStack fluid(Species substance) {
        var phase = substance.form() == Species.Form.GAS ? FluidStorageKeys.GAS : FluidStorageKeys.LIQUID;
        return GTRegistries.MATERIALS.getValue(Identifier.parse(substance.id())).getFluid(phase, 1);
    }
}
