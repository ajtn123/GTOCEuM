// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.chemistry.electrochemistry.IonMembrane;
import cc.aoii.chemistry.fluid.ChemicalPhases;
import cc.aoii.chemistry.item.ChemicalForms;
import cc.aoii.chemistry.machine.water.TreatmentSupplies;
import cc.aoii.chemistry.material.Catalysts;
import cc.aoii.chemistry.material.Electrolytes;
import cc.aoii.chemistry.material.InorganicCompounds;
import cc.aoii.chemistry.material.OrganicCompounds;
import cc.aoii.chemistry.material.Polymers;
import cc.aoii.chemistry.material.Solutions;
import cc.aoii.chemistry.reaction.SpecialReaction.Process;
import cc.aoii.chemistry.recipe.SpecialRecipe;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeHandlerList;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.recipe.condition.CleanroomCondition;
import com.gregtechceu.gtceu.common.recipe.condition.DaytimeCondition;
import com.gregtechceu.gtceu.utils.DummyRecipeUtils.DummyItemHandler;
import com.gregtechceu.gtceu.utils.DummyRecipeUtils.DummyRecipeCapabilityHolder;
import dev.gtoceum.core.api.recipe.MultiStepItemHelper;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Check installed special reactions and exercise the pack-specific workpiece and membrane bindings. */
final class SpecialChemistryTest {
    private SpecialChemistryTest() {}

    static void bath(GameTestHelper h) {
        MembraneBathTest.run(h);
    }

    static void check(GameTestHelper h) {
        specialPrograms(h);
        electrolyteGrades(h);
        stepLookup(h);
        recoveryRolls(h);
        membranes(h);
        metalPremix(h);
        specialistInputs(h);
        biochemicalSelection(h);
        water(h);
        var sun = recipe(h, GTRecipeTypes.EXTRACTOR_RECIPES, "liquid_sunshine", 400, 120);
        h.assertTrue(sun.conditions.size() == 1 && sun.conditions.getFirst() instanceof DaytimeCondition day
                        && !day.isReverse(), "Liquid sunshine extraction requires daylight");
    }

    private static void specialPrograms(GameTestHelper h) {
        var processes = new EnumMap<Process, Integer>(Process.class);
        var missing = new java.util.ArrayList<String>();
        int copies = 0;
        for (var holder : h.getLevel().getServer().getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof GTRecipe job) || job.getType() == GTORecipeTypes.DISASSEMBLY_RECIPES.get())
                continue;
            var id = holder.id().identifier();
            boolean special = job.data.contains(SpecialRecipe.PROCESS);
            h.assertTrue(special == job.data.getStringOr("chemistry_reaction", "").startsWith("special/"),
                    "Missing process or special reaction key on " + id);
            if (!special) continue;
            try {
                ChemistryCatalogTest.checkIndexed(h, id, job);
            } catch (net.minecraft.gametest.framework.GameTestException failure) {
                missing.add(id.toString());
            }
            if (RouteAudit.specialParent(id, job) != null) {
                copies++;
                continue;
            }
            var process = Process.byId(job.data.getStringOr(SpecialRecipe.PROCESS, ""));
            processes.merge(process, 1, Integer::sum);
        }
        if (!missing.isEmpty()) {
            GtoceumCore.LOGGER.error("Unreachable special recipes {}", missing);
            h.fail("Unreachable special recipes (" + missing.size() + ") starting with " + missing.getFirst());
        }
        // Rotor coatings expand from the installed material pairs. Each of the catalog electrodes
        // is also checked independently against its exact ionic transfer in ChemistryCatalogTest.
        h.assertTrue(processes.getOrDefault(Process.ELECTRODE, 0) > 21 &&
                        processes.getOrDefault(Process.FLOW_CHARGE, 0) == 6 && processes.getOrDefault(Process.FLOW_DISCHARGE, 0) == 6 &&
                        processes.getOrDefault(Process.WATER_TREATMENT, 0) == 8 && processes.getOrDefault(Process.RESIN_ENGRAVING, 0) == 34,
                "Missing electrode, electrolyte, water stage or resin column " + processes);
        GtoceumCore.LOGGER.info("Verified special reactions {} and {} large reactor copies", processes, copies);
    }

    private static void electrolyteGrades(GameTestHelper h) {
        // Capture the compiled recipe without inserting a test-only program into the live registry.
        var capture = new RecipeOutput() {
            @Nullable GTRecipe saved;

            @Override public Advancement.Builder advancement() { throw new AssertionError(); }
            @Override public void includeRootAdvancement() { throw new AssertionError(); }

            @Override
            public void accept(ResourceKey<Recipe<?>> id, Recipe<?> value, @Nullable AdvancementHolder advancement,
                               ICondition... conditions) {
                saved = (GTRecipe) value;
            }
        };
        var electrolyte = Electrolytes.VanadiumRedoxFlowBatteryElectrolyte.getFluid(ChemicalPhases.ENERGY_STORAGE, 200);
        var state = new CompoundTag();
        state.putBoolean("charged", true);
        var charged = electrolyte.copy();
        charged.set(DataComponents.CUSTOM_DATA, CustomData.of(state));
        for (var input : List.of(electrolyte, charged)) {
            try {
                discharge(input, input.copyWithAmount(190)).register(capture);
                h.fail("Two stacks of the same electrolyte grade cannot release power");
            } catch (IllegalArgumentException expected) {
                h.assertTrue(expected.getMessage().contains("Invalid electrolyte cycle") && capture.saved == null,
                        "An unchanged grade must fail validation before registration");
            }
        }

        // Component-bearing states must remain distinct even when the registry fluid is the same.
        var spent = electrolyte.copyWithAmount(190);
        var original = charged.copy();
        var program = discharge(charged, spent);
        charged.remove(DataComponents.CUSTOM_DATA);
        program.register(capture);
        h.assertTrue(capture.saved != null &&
                        FluidStack.matches(RecipeHelper.getInputFluids(capture.saved).getFirst(), original) &&
                        FluidStack.matches(RecipeHelper.getOutputFluids(capture.saved).getFirst(), spent),
                "A fluid declaration must snapshot its components separately from its amount");
    }

    private static SpecialRecipe discharge(FluidStack input, FluidStack output) {
        return SpecialRecipe.special(Process.FLOW_DISCHARGE, GTORecipeTypes.FUEL_CELL_ENERGY_RELEASE_RECIPES,
                GtoceumCore.id("electrolyte_grade_test"), 200, -120).feed(input).yieldFluid(output);
    }

    private static void stepLookup(GameTestHelper h) {
        var type = GTORecipeTypes.CHEMICAL_VAPOR_DEPOSITION_RECIPES;
        var id = GtoceumCore.id("chemical_vapor_deposition/vapro_simple_optical_fiber_preform_0");
        var job = ChemistryCatalogTest.recipe(h, type, id);
        var tube = GTOItems.HIGH_PURITY_SILICA_TUBE.asStack();
        var correct = MultiStepItemHelper.toMultiStepItem(tube, 4, 4);
        var renamed = correct.copy();
        renamed.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Feed A"));
        for (var input : List.of(tube, MultiStepItemHelper.locateStep(correct, 3), correct, renamed)) {
            var result = type.get().db().find(Map.of(
                    ItemRecipeCapability.CAP, List.of(input),
                    FluidRecipeCapability.CAP, List.copyOf(RecipeHelper.getInputFluids(job))),
                    match -> match.id.equals(id));
            h.assertTrue((result != null) == (input == correct || input == renamed),
                    "Only the stage-four tube should reach the preform, irrespective of cosmetic components");
        }
    }

    private static void recoveryRolls(GameTestHelper h) {
        var job = ChemistryCatalogTest.recipe(h, GTRecipeTypes.CENTRIFUGE_RECIPES,
                GtoceumCore.id("centrifuge/depleted_reactor_mox_simple"));
        var cap = ItemRecipeCapability.CAP;
        var products = job.getOutputContents(cap);
        h.assertTrue(products.size() == 3 && products.getFirst().chance() == products.getFirst().maxChance(),
                "A spent MOX rod needs its guaranteed return and two separate rolls");
        for (int slot = 1; slot <= 2; slot++) {
            var roll = products.get(slot);
            var item = cap.of(roll.content());
            int count = slot == 1 ? 8 : 2;
            h.assertTrue(item.count() == count && item.test(new ItemStack(GTOItems.NUCLEAR_WASTE.asItem(), count))
                            && roll.maxChance() == 10000 && roll.chance() == (slot == 1 ? 2000 : 1600),
                    "Changed waste recovery slot " + slot);
        }
    }

    private static GTRecipe recipe(GameTestHelper h, GTRecipeTypeEntry type, String path, int ticks, int power) {
        var key = GtoceumCore.id(type.get().id.getPath() + "/" + path);
        var job = ChemistryCatalogTest.recipe(h, type, key);
        h.assertTrue(job.duration == ticks && job.getInputEUt().voltage() == power && job.getInputEUt().amperage() == 1,
                "Wrong cost for " + key);
        for (var cap : List.of(ItemRecipeCapability.CAP, FluidRecipeCapability.CAP)) {
            h.assertTrue(job.getOutputContents(cap).stream().allMatch(c -> c.chance() == c.maxChance()),
                    "Expected guaranteed products for " + key);
        }
        return job;
    }

    private static void membranes(GameTestHelper h) {
        var sponge = Items.SPONGE;
        var nafion = GTOItems.NAFION.asItem();
        var aerographene = GTOItems.AEROGRAPHENE.asItem();
        var alloy = Catalysts.RhodiumRheniumNaquadahCatalyst;
        membrane(h, Polymers.SDBHICResin, alloy, sponge);
        membrane(h, Polymers.Polypyrrole, alloy, sponge);
        membrane(h, Polymers.PolyvinylideneFluoride, GTMaterials.Silver, sponge);
        membrane(h, GTMaterials.Polytetrafluoroethylene, GTMaterials.Nickel, sponge);
        membrane(h, GTMaterials.Graphene, GTMaterials.Platinum, sponge);
        membrane(h, Polymers.PolousPolyolefinSulfonate, Polymers.TitaniumDioxideNanotubes, sponge);
        membrane(h, Polymers.PerfluorosulfonicAcidPolytetrafluoroethyleneCopolymer, alloy, sponge);
        membrane(h, Polymers.PolyacrylicAcid, GTMaterials.Palladium, sponge);
        membrane(h, Polymers.PolyvinylAlcohol, GTOMaterials.NanoScaleTungsten, sponge);
        membrane(h, Polymers.CeOxPolyDopamineReinforcedPolytetrafluoroethylene, GTMaterials.Hafnium, nafion);
        membrane(h, Polymers.NanocrackRegulatedSelfHumidifyingCompositeMaterial,
                Catalysts.RhodiumTriphenylphosphineChloride, nafion);
        membrane(h, Polymers.SulfonatedPolyetherEtherKetone, Polymers.BisCyclopentadienylHafniumOxide, aerographene);
        membrane(h, Polymers.Polyacrylamide, Polymers.BisCyclopentadienylHafniumOxide, aerographene);
        membrane(h, Polymers.BoronOxygenFramework, GTOMaterials.NanoScaleRhenium, nafion);
        membrane(h, Polymers.Polyimide, GTMaterials.Copper, aerographene);
        membrane(h, GTMaterials.Polybenzimidazole, Catalysts.CoAcAbCatalyst, aerographene);
        membrane(h, Polymers.Polysulfone, GTOMaterials.AmberGoldNanoFusilli, nafion);
        membrane(h, Polymers.PolysulfonePolyvinylpyrrolidoneBlend, Catalysts.DMAP, nafion);
        membrane(h, Polymers.BPDCNiPPYHydrogel, Catalysts.DMAP, nafion);
        membrane(h, Polymers.MetallochaperoneBiomaterial, GTOMaterials.ProtonPumpATPSynthase, nafion);
    }

    private static void membrane(GameTestHelper h, MaterialRegistryEntry grade, MaterialRegistryEntry catalyst, Item base) {
        var job = recipe(h, GTRecipeTypes.ASSEMBLER_RECIPES, grade.getId().getPath() + "_ion_membrane", 600, 8168);
        var product = ChemicalHelper.get(ChemicalForms.ION_MEMBRANE, grade);
        var support = ChemicalHelper.get(ChemicalForms.CATALYST, catalyst);
        var backing = new ItemStack(base);
        boolean cast = grade == Polymers.Polyimide;
        items(h, job, cast ? List.of(support, backing) :
                List.of(ChemicalHelper.get(TagPrefix.foil, grade, 16), support, backing), product);
        var binder = base == Items.SPONGE ? GTMaterials.Polycaprolactam : Polymers.Polyimide;
        fluids(h, job, List.of(binder.getFluid(cast ? 576 : 144)), List.of());
        h.assertTrue(IonMembrane.of(product) == IonMembrane.of(grade.value()) &&
                        product.getMaxDamage() == IonMembrane.maxDamage(grade.value()),
                "Wrong membrane durability grade for " + job.id);
    }

    private static void metalPremix(GameTestHelper h) {
        var nitrate = recipe(h, GTRecipeTypes.MIXER_RECIPES, "mixer_silver_nitrate_solution", 80, 60);
        var silver = Solutions.SilverNitrateSolution.getFluid(1000);
        itemInputs(h, nitrate, List.of(ChemicalHelper.get(TagPrefix.dust, InorganicCompounds.SilverNitrate, 5)));
        fluids(h, nitrate, List.of(GTMaterials.Water.getFluid(1000)), List.of(silver));
        var chloride = recipe(h, GTRecipeTypes.CHEMICAL_RECIPES, "chemical_silver_nitrate_solution", 100, 60);
        itemInputs(h, chloride, List.of(ChemicalHelper.get(TagPrefix.dust, InorganicCompounds.SilverChloride, 2)));
        fluids(h, chloride, List.of(GTMaterials.NitricAcid.getFluid(1000)),
                List.of(silver, GTMaterials.HydrochloricAcid.getFluid(1000)));
        var acid = recipe(h, GTRecipeTypes.CHEMICAL_RECIPES, "chloroauric_acid", 200, 120);
        itemInputs(h, acid, List.of(new ItemStack(Items.GOLD_INGOT)));
        fluids(h, acid, List.of(GTMaterials.AquaRegia.getFluid(6000)), List.of(
                InorganicCompounds.ChloroauricAcid.getFluid(4000), GTMaterials.NitrogenDioxide.getFluid(2000)));
        for (var source : List.of(nitrate, chloride, acid)) {
            var input = source.getInputContents(ItemRecipeCapability.CAP).getFirst();
            h.assertTrue(input.chance() == input.maxChance() && RecipeHelper.getOutputItems(source).isEmpty(),
                    "The entire metal charge must enter the solution in " + source.id);
        }
        var premix = Solutions.TetrachloroauricAcidSilverNitratePremixSolution;
        var mixer = recipe(h, GTRecipeTypes.MIXER_RECIPES, premix.getId().getPath(), 200, 30);
        fluids(h, mixer, List.of(silver, InorganicCompounds.ChloroauricAcid.getFluid(1000)),
                List.of(premix.getFluid(2000)));
        h.assertTrue(premix.value().hasFlag(MaterialFlags.DISABLE_DECOMPOSITION),
                "Eight buckets of premix contain only one gold and four silver equivalents");
        for (var type : List.of(GTRecipeTypes.ELECTROLYZER_RECIPES, GTRecipeTypes.CENTRIFUGE_RECIPES)) {
            var split = type.get().db().find(Map.of(FluidRecipeCapability.CAP, List.of(premix.getFluid(1000))),
                    candidate -> true);
            h.assertTrue(split == null, "A bucket of premix must not yield free metals in " + type.get().id);
        }
    }

    private static void specialistInputs(GameTestHelper h) {
        var nafion = nafion(h);
        items(h, nafion, List.of(membraneFeed(), amprosium()), new ItemStack(GTOItems.NAFION.asItem()));
        fluids(h, nafion, List.of(GTMaterials.SulfuricAcid.getFluid(1000), GTMaterials.DistilledWater.getFluid(1000)),
                List.of());
        h.assertTrue(nafion.conditions.size() == 1 && nafion.conditions.getFirst() instanceof CleanroomCondition room
                        && room.getCleanroom() == CleanroomType.CLEANROOM,
                "Nafion requires the ordinary cleanroom");

        var amber = recipe(h, GTRecipeTypes.CHEMICAL_BATH_RECIPES, "amber_gold_nano_fusilli", 600, 7680);
        items(h, amber, List.of(ChemicalHelper.get(TagPrefix.dust, OrganicCompounds.SodiumCitrate)),
                ChemicalHelper.get(TagPrefix.dust, GTOMaterials.AmberGoldNanoFusilli, 2));
        fluids(h, amber, List.of(Solutions.TetrachloroauricAcidSilverNitratePremixSolution.getFluid(1000),
                OrganicCompounds.Dimethylformamide.getFluid(1000)), List.of());
        var solvent = amber.getInputContents(FluidRecipeCapability.CAP).getLast();
        h.assertTrue(solvent.chance() == 1000 && solvent.maxChance() == 10000, "Changed solvent consumption roll");

        var pvd = recipe(h, GTORecipeTypes.PHYSICAL_VAPOR_DEPOSITION_RECIPES, "tritium_nanonet_layer_dust", 200, 30000);
        items(h, pvd, List.of(ChemicalHelper.get(TagPrefix.wireFine, Polymers.CarbonNanotubes)),
                ChemicalHelper.get(TagPrefix.dust, GTOMaterials.TritiumNanonetLayer));
        fluids(h, pvd, List.of(GTMaterials.Tritanium.getFluid(144)), List.of());
        var wire = pvd.getInputContents(ItemRecipeCapability.CAP).getFirst();
        h.assertTrue(wire.chance() == 8976 && wire.maxChance() == 10000, "Changed fine-wire consumption roll");
    }

    static GTRecipe nafion(GameTestHelper h) {
        return recipe(h, GTRecipeTypes.CHEMICAL_BATH_RECIPES, "nafion", 1200, GTValues.VA[GTValues.UV]);
    }

    static ItemStack membraneFeed() {
        return ChemicalHelper.get(ChemicalForms.ION_MEMBRANE, Polymers.PerfluorosulfonicAcidPolytetrafluoroethyleneCopolymer);
    }

    static ItemStack amprosium() {
        return ChemicalHelper.get(TagPrefix.dustSmall, GTOMaterials.Amprosium);
    }

    private static void biochemicalSelection(GameTestHelper h) {
        var type = GTORecipeTypes.BIOCHEMICAL_REACTION_RECIPES;
        var wet = recipe(h, type, "malic_acid", 400, 1920);
        var dry = recipe(h, type, "succinic_acid_dust", 200, 480);
        var tool = ChemicalHelper.get(TagPrefix.dust, GTOMaterials.EschericiaColi);
        var sugar = ChemicalHelper.get(TagPrefix.dust, GTMaterials.Sugar);
        items(h, wet, List.of(tool, sugar), ChemicalHelper.get(TagPrefix.dust, OrganicCompounds.MalicAcid));
        fluids(h, wet, List.of(GTMaterials.Water.getFluid(1000)), List.of(GTMaterials.Hydrogen.getFluid(1000)));
        items(h, dry, List.of(sugar.copyWithCount(24), tool),
                ChemicalHelper.get(TagPrefix.dust, OrganicCompounds.SuccinicAcid, 14));
        fluids(h, dry, List.of(), List.of());
        var inputs = wet.getInputContents(ItemRecipeCapability.CAP);
        h.assertTrue(inputs.getFirst().chance() == 0 && inputs.getLast().chance() == inputs.getLast().maxChance()
                        && dry.getInputContents(ItemRecipeCapability.CAP).stream().allMatch(c -> c.chance() == c.maxChance()),
                "Only the wet route retains the first dust");

        // Query the loaded tree without an ID filter. Both item orders must work without a circuit.
        for (int slot : List.of(0, 1)) {
            var bus = new DummyItemHandler(IO.IN, 2);
            var tank = new NotifiableFluidTank(1, 1000, IO.IN);
            var holder = new DummyRecipeCapabilityHolder(RecipeHandlerList.of(IO.IN, bus, tank),
                    RecipeHandlerList.of(IO.OUT, new DummyItemHandler(IO.OUT, 1), new NotifiableFluidTank(1, 1000, IO.OUT)));
            bus.storage.setStackInSlot(slot, tool.copy());
            bus.storage.setStackInSlot(1 - slot, sugar.copy());
            var db = type.get().db();
            tank.setFluidInTank(0, GTMaterials.Water.getFluid(999));
            h.assertTrue(db.find(holder) == null, "A short wet charge cannot select either recipe");
            tank.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
            h.assertTrue(wet.equals(db.find(holder)) && !RecipeHelper.matchRecipe(holder, dry).isSuccess(),
                    "The wet charge must select malic acid alone");
            tank.setFluidInTank(0, FluidStack.EMPTY);
            bus.storage.setStackInSlot(1 - slot, sugar.copyWithCount(23));
            h.assertTrue(db.find(holder) == null, "A short dry charge cannot select either recipe");
            bus.storage.setStackInSlot(1 - slot, sugar.copyWithCount(24));
            h.assertTrue(dry.equals(db.find(holder)) && !RecipeHelper.matchRecipe(holder, wet).isSuccess(),
                    "The dry charge must select succinic acid alone");
        }
    }

    private static void water(GameTestHelper h) {
        var evaporation = recipe(h, GTORecipeTypes.EVAPORATION_RECIPES, "salt_water", 600, 30);
        fluids(h, evaporation, List.of(GTMaterials.Water.getFluid(50000)), List.of(GTMaterials.SaltWater.getFluid(1000)));
        var input = GTMaterials.Water.getFluid();
        int tier = 0;
        for (String path : List.of("a", "b", "c", "d", "e", "f", "g", "h")) {
            var job = recipe(h, GTORecipeTypes.WATER_PURIFICATION_PLANT_RECIPES, path, 2400, 0);
            var output = TreatmentSupplies.grade(++tier);
            h.assertTrue(!job.hasTick() && job.data.getIntOr("tier", 0) == tier, "Wrong stage preview " + job.id);
            fluids(h, job, List.of(new FluidStack(input, 1000)), List.of(new FluidStack(output, 900)));
            input = output;
            for (int to = 1; to < tier; to++) {
                var dilution = recipe(h, GTRecipeTypes.BREWING_RECIPES, "water_" + tier + "_to_" + to, 20, 4);
                var selectors = dilution.getInputContents(ItemRecipeCapability.CAP);
                h.assertTrue(Process.WATER_DILUTION.id().equals(dilution.data.getStringOr(SpecialRecipe.PROCESS, ""))
                                && selectors.size() == 1 && selectors.getFirst().chance() == 0
                                && ItemRecipeCapability.CAP.of(selectors.getFirst().content()).test(IntCircuitBehaviour.stack(to))
                                && dilution.conditions.size() == 1 && dilution.conditions.getFirst() instanceof CleanroomCondition room
                                && room.getCleanroom() == CleanroomType.CLEANROOM,
                        "Incorrect water dilution grade, selector or room on " + dilution.id);
                fluids(h, dilution, List.of(new FluidStack(output, 1000)),
                        List.of(new FluidStack(TreatmentSupplies.grade(to), 1000)));
            }
        }
    }

    private static void itemInputs(GameTestHelper h, GTRecipe job, List<ItemStack> feeds) {
        var slots = job.getInputContents(ItemRecipeCapability.CAP);
        h.assertTrue(slots.size() == feeds.size(), "Wrong item inputs for " + job.id);
        for (int i = 0; i < feeds.size(); i++) {
            var stack = feeds.get(i);
            var ingredient = ItemRecipeCapability.CAP.of(slots.get(i).content());
            h.assertTrue(!stack.isEmpty() && ingredient.count() == stack.getCount() && ingredient.test(stack),
                    "Wrong input " + i + " in " + job.id);
        }
    }

    private static void items(GameTestHelper h, GTRecipe job, List<ItemStack> feeds, ItemStack product) {
        itemInputs(h, job, feeds);
        var outputs = RecipeHelper.getOutputItems(job);
        h.assertTrue(outputs.size() == 1 && !product.isEmpty() && ItemStack.matches(product, outputs.getFirst()),
                "Wrong product for " + job.id);
    }

    private static void fluids(GameTestHelper h, GTRecipe job, List<FluidStack> feeds, List<FluidStack> products) {
        var inputs = RecipeHelper.getInputFluids(job);
        var outputs = RecipeHelper.getOutputFluids(job);
        h.assertTrue(inputs.size() == feeds.size() && outputs.size() == products.size(), "Wrong tanks for " + job.id);
        for (int i = 0; i < inputs.size(); i++) {
            h.assertTrue(FluidStack.matches(feeds.get(i), inputs.get(i)), "Wrong tank " + i + " in " + job.id);
        }
        for (int i = 0; i < outputs.size(); i++) {
            h.assertTrue(FluidStack.matches(products.get(i), outputs.get(i)), "Wrong return " + i + " in " + job.id);
        }
    }
}
