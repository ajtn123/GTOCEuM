// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.chemistry.Chemistry;
import cc.aoii.chemistry.electrochemistry.HalfReaction;
import cc.aoii.chemistry.fluid.ChemicalPhases;
import cc.aoii.chemistry.item.ChemicalForms;
import cc.aoii.chemistry.machine.ProcessMachines;
import cc.aoii.chemistry.machine.Refinery;
import cc.aoii.chemistry.machine.VesselCondition;
import cc.aoii.chemistry.recipe.MaterialTreatments;
import cc.aoii.chemistry.recipe.ReactionRecipes;
import cc.aoii.chemistry.reaction.Batch;
import cc.aoii.chemistry.reaction.HeatRecovery;
import cc.aoii.chemistry.reaction.Recovery;
import cc.aoii.chemistry.reaction.ResinColumn;
import cc.aoii.chemistry.reaction.ReactionCatalog.Equipment;
import cc.aoii.chemistry.reaction.ReactionCatalog.Group;
import cc.aoii.chemistry.reaction.ReactionCatalog.Plan;
import cc.aoii.chemistry.reaction.Species;
import cc.aoii.chemistry.recipe.HeatExchange;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GCYMRecipeTypes;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.recipe.condition.CleanroomCondition;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.api.space.SpaceTravel;
import dev.gtoceum.core.common.chemistry.ChamberInformation;
import dev.gtoceum.core.common.recipe.condition.DryingCondition;
import dev.gtoceum.core.common.recipe.condition.GravityCondition;
import dev.gtoceum.core.common.data.GTOCleanroomTypes;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.recipe.CoreChemistry;
import dev.gtoceum.core.common.recipe.condition.HeatCondition;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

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
        checkNaquadah(h);
        var alloy = GCYMRecipeTypes.ALLOY_BLAST_RECIPES;
        for (var path : List.of("/black_bronze", "/black_bronze_gas")) {
            var cast = recipe(h, alloy, alloy.get().id.withSuffix(path));
            h.assertTrue(RecipeHelper.getOutputFluids(cast).getFirst().getAmount() == 720,
                    "Cooling must leave the five-ingot alloy blast charge intact " + path);
        }
        for (var shortcut : List.of(GTRecipeTypes.MIXER_RECIPES.get().id.withSuffix("/tin_alloy"),
                Chemistry.id("mixer/tin_alloy_from_dust"), GtoceumCore.id("mixer/tin_alloy_from_dust"))) {
            h.assertTrue(h.getLevel().recipeAccess().recipeMap().byKey(ResourceKey.create(Registries.RECIPE, shortcut)) == null,
                    "Unexpected cold powder route past the tin alloy heat requirement " + shortcut);
        }
        checkWorkpieces(h);
        checkElectrodes(h);
        checkExchange(h);
        checkEngraving(h);
        checkCoverage(h);
        SpecialChemistryTest.check(h);
        if (net.neoforged.fml.ModList.get().isLoaded("stellaris")) checkDriveFuels(h);
        // A single server boot should identify every broken family, including dependent copies.
        int failures = 0;
        GameTestException first = null;
        for (var plan : ReactionRecipes.plans(CoreChemistry.catalog())) {
            try {
                checkPlan(h, plan);
            } catch (GameTestException failure) {
                if (first == null) first = failure;
                failures++;
                GtoceumCore.LOGGER.error("Chemistry route {} failed: {}", plan.route().path(), failure.getMessage());
            }
        }
        if (first != null) {
            GtoceumCore.LOGGER.error("{} Chemistry plans failed verification", failures);
            throw first;
        }
    }

    private static void checkPlan(GameTestHelper h, Plan plan) {
        checkRoute(h, plan, plan.route().equipment());
        if (plan.route().equipment() == Equipment.REACTOR) checkRoute(h, plan, Equipment.LARGE_REACTOR);
        if (plan.route().conditions().towerOnly()) {
            for (var product : plan.batch().outputs().keySet()) {
                if (product.form().solid()) continue;
                var id = BuiltInRegistries.FLUID.getKey(fluid(product).getFluid());
                var key = GTRecipeTypes.DISTILLERY_RECIPES.get().id
                        .withSuffix("/" + plan.route().path() + "_to_" + id.getPath());
                h.assertTrue(h.getLevel().recipeAccess().recipeMap().byKey(ResourceKey.create(Registries.RECIPE, key)) == null,
                        "A tower-only recipe leaked into the distillery " + key);
            }
        }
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
            int scale = full / inlet.getFirst().getAmount();
            var cost = plan.route().cost();
            h.assertTrue(job.duration == Math.max(1, 2L * cost.ticks() / scale)
                            && job.getInputEUt().voltage() == Math.max(1, cost.euPerTick() / 4)
                            && job.data.getBooleanOr(GTRecipe.WAIT_FOR_OUTPUTS, false),
                    "Wrong time, power or output handling on distillery cut " + key);
            checkBatch(h, job, cut.batch(), cut.circuit(), List.of(), scale, Integer.MAX_VALUE);
        }
    }

    private static void checkCoverage(GameTestHelper h) {
        var catalog = CoreChemistry.catalog();
        var materials = MaterialTreatments.catalog();
        for (var machine : List.of(Equipment.THERMAL_CENTRIFUGE, Equipment.CENTRIFUGE, Equipment.ELECTROLYZER,
                Equipment.ELECTROMAGNETIC_SEPARATOR, Equipment.SIFTER, Equipment.CHEMICAL_BATH,
                Equipment.VACUUM_FREEZER, Equipment.AUTOCLAVE)) {
            h.assertTrue(!materials.routes(machine).isEmpty(), "Missing generated treatments for " + machine);
        }
        for (var plan : materials.plans()) {
            var route = plan.route();
            String path = key(plan, route.equipment()).getPath();
            h.assertTrue(plan.batch() instanceof Recovery && plan.reaction().equals("material/" + path)
                            && catalog.find(route.equipment(), route.path()) == null,
                    "Generated material job needs a unique GT8 path and explicit recovery " + path);
        }
        boolean soul = CoreRecipes.soulShelf() != null && CoreRecipes.echoGrass() != null;
        h.assertTrue((catalog.find(Equipment.CRYSTALLIZER, "soul_crystal") != null) == soul,
                "Soul Crystal growth requires both Echo Grass and the reusable Soul Shelf");
        boolean rings = CoreRecipes.hasMods("stellaris_far_orbits");
        h.assertTrue((catalog.find(Equipment.CHEMICAL_BATH, "asteroid_fragment_dust") != null) == rings,
                "Asteroid fragment recovery requires Far Orbits' ring material");
        // Count concrete batches, including Core's extra flotation treatments. Handwritten is an
        // authoring method shared by multiple batch types, so counting methods masks some regressions.
        var counts = catalog.plans().stream().collect(Collectors.groupingBy(
                p -> p.batch().getClass().getSimpleName(), Collectors.counting()));
        h.assertTrue(counts.equals(Map.of("Equation", 743L, "Recovery", rings ? 548L : 547L,
                        "Formulation", soul ? 468L : 467L, "IsotopeSelection", 5L)),
                "Unexpected pack reaction batches " + counts);
        h.assertTrue(catalog.routes(Equipment.REACTOR).size() == 480
                        && catalog.plans().stream().mapToInt(p -> p.distilleryCuts().size()).sum() == 265,
                "Unexpected number of native large reactor copies or distillery cuts");
    }

    private static void checkDriveFuels(GameTestHelper h) {
        var catalog = CoreChemistry.catalog();
        var paths = List.of("rocket_fuel", "rocket_fuel_rp_1", "dense_hydrazine_fuel_mixture", "rocket_fuel_cn3h7o3",
                "rocket_fuel_h8n4c2o4", "cryo_fuel", "stellar_energy_rocket_fuel", "stellar_energy_rocket_fuel");
        for (int tier = 1; tier <= paths.size(); tier++) {
            var path = paths.get(tier - 1);
            var expected = SpaceTravel.fuelFluid(tier);
            var refinery = catalog.find(Equipment.FUEL_REFINERY, path);
            var bulk = recipe(h, type(Equipment.FUEL_REFINERY), key(refinery, Equipment.FUEL_REFINERY));
            var product = RecipeHelper.getOutputFluids(bulk).getFirst();
            h.assertTrue(product.getFluid() == expected && product.getAmount() >= SpaceTravel.launchCost(tier),
                    "A refinery batch must supply the correct grade for drive " + tier);
            if (tier > 6) continue;
            var blend = catalog.find(Equipment.MIXER, tier == 1 ? "rocket_fuel_from_oxygen" : path);
            var mixer = recipe(h, type(Equipment.MIXER), key(blend, Equipment.MIXER));
            var small = RecipeHelper.getOutputFluids(mixer).getFirst();
            h.assertTrue(small.getFluid() == expected && product.getAmount() % small.getAmount() == 0,
                    "Mixer and refinery batches must fill the same rocket tank at tier " + tier);
        }
    }

    private static void checkExchange(GameTestHelper h) {
        var type = GTORecipeTypes.HEAT_EXCHANGER_RECIPES;
        var programs = CoreChemistry.catalog().exchanges();
        h.assertTrue(programs.size() == 2, "Expected both heat recovery circuits");
        for (var cycle : programs) {
            var key = GtoceumCore.id(type.get().id.getPath() + "/" + cycle.path());
            var job = recipe(h, type, key);
            h.assertTrue(cycle.path().equals(job.data.getStringOr(HeatExchange.PROGRAM, ""))
                            && job.data.getLongOr("eu", 0) == HeatRecovery.HEAT
                            && !job.hasTick() && job.duration == HeatRecovery.CYCLE_TICKS,
                    "Heat exchange must be unpowered and take one full cycle " + key);
            checkFluids(h, key, cycle.inputs(), RecipeHelper.getInputFluids(job), 1);
            for (long ticks : new long[] {799, 800, 0}) {
                var run = Refinery.exchange(job, ticks);
                h.assertTrue(run != null && run.duration == 200 && !run.hasTick(), "Invalid cycle " + key);
                checkFluids(h, key, cycle.outputs(ticks), RecipeHelper.getOutputFluids(run), 1);
            }
            checkFluids(h, key, cycle.preview(), RecipeHelper.getOutputFluids(job), 1);
        }
    }

    private static void checkEngraving(GameTestHelper h) {
        var laser = GTRecipeTypes.LASER_ENGRAVER_RECIPES;
        var nanites = ChemicalHelper.get(GTOTagPrefix.NANITES, GTMaterials.Carbon);
        var lens = ChemicalHelper.get(TagPrefix.lens, GTMaterials.NetherStar);
        h.assertTrue(!nanites.isEmpty() && !lens.isEmpty(), "Resin carrier and lens must exist");
        for (var column : CoreChemistry.catalog().resins()) {
            for (var type : List.of(laser, GTORecipeTypes.DIMENSIONAL_FOCUS_ENGRAVING_ARRAY_RECIPES)) {
                var key = GtoceumCore.id(type.get().id.getPath() + "/" + column.engravingPath());
                var job = recipe(h, type, key);
                var items = job.getInputContents(ItemRecipeCapability.CAP);
                h.assertTrue(items.size() == 2 && items.getFirst().chance() == items.getFirst().maxChance()
                                && items.getLast().chance() == 0 && RecipeHelper.getOutputItems(job).isEmpty()
                                && job.data.getBooleanOr("special", false) == (type == laser)
                                && job.duration == ResinColumn.ENGRAVING.ticks()
                                && job.getInputEUt().voltage() == ResinColumn.ENGRAVING.euPerTick(),
                        "Engraving carrier, tool, mode or cost changed for " + key);
                var feed = ItemRecipeCapability.CAP.of(items.getFirst().content());
                var tool = ItemRecipeCapability.CAP.of(items.getLast().content());
                h.assertTrue(feed.count() == 1 && feed.test(nanites) && tool.count() == 1 && tool.test(lens),
                        "Expected carbon nanites and a reusable Nether Star lens for " + key);
                checkFluids(h, key, column.engravingFeeds(), RecipeHelper.getInputFluids(job), 1);
                checkFluids(h, key, Map.of(column.fresh(), 1000), RecipeHelper.getOutputFluids(job), 1);
            }
            var path = GTRecipeTypes.LARGE_CHEMICAL_RECIPES.get().id.getPath() + "/" + column.engravingPath();
            for (var fallback : List.of(Chemistry.id(path), GtoceumCore.id(path))) {
                h.assertTrue(h.getLevel().recipeAccess().recipeMap().byKey(ResourceKey.create(Registries.RECIPE, fallback)) == null,
                        "Standalone resin craft leaked into Core " + fallback);
            }
        }
    }

    private static void checkNaquadah(GameTestHelper h) {
        var activator = GTORecipeTypes.NEUTRON_ACTIVATOR_RECIPES;
        for (var path : List.of("naquadah_separation", "enriched_naquadah_separation")) {
            var job = recipe(h, activator, GtoceumCore.id(activator.get().id.getPath() + "/" + path));
            var expected = path.equals("naquadah_separation") ? GTMaterials.ImpureEnrichedNaquadahSolution
                    : GTMaterials.ImpureNaquadriaSolution;
            var outputs = RecipeHelper.getOutputFluids(job);
            h.assertTrue(outputs.size() == 1 && outputs.getFirst().getAmount() == 4000 &&
                    outputs.getFirst().getFluid() == expected.get().getFluid(4000).getFluid(),
                    "Missing activated liquor " + path);
        }
        for (var path : List.of("large_chemical_reactor/naquadah_separation",
                "centrifuge/impure_enriched_naquadah_solution_separation",
                "centrifuge/impure_naquadria_solution_separation",
                "distillery/naquadria_waste_separation_to_sulfuric_acid")) {
            for (var id : List.of(Identifier.fromNamespaceAndPath("gtceu", path), Chemistry.id(path), GtoceumCore.id(path))) {
                h.assertTrue(h.getLevel().recipeAccess().recipeMap().byKey(ResourceKey.create(Registries.RECIPE, id)) == null,
                        "Unexpected standalone naquadah recipe " + id);
            }
        }
    }

    private static void checkWorkpieces(GameTestHelper h) {
        var catalog = CoreChemistry.catalog();
        var trinium = catalog.find(Equipment.ELECTROLYZER, "trinium_compound_dust");
        var aluminum = catalog.find(Equipment.ELECTROLYZER, "sodium_hexafluoroaluminate");
        h.assertTrue(trinium != null && trinium.equation().inputs().entrySet().stream().anyMatch(e ->
                        e.getKey().id().equals(GTOMaterials.TriniumCompound.getId().toString()) && e.getValue() == 14),
                "The trinium feed must resolve to the pack ore");
        h.assertTrue(aluminum != null && aluminum.equation().outputs().getOrDefault(
                        Species.item(GTOItems.RAW_ALUMINUM.getId().toString(), "Al"), 0) == 4,
                "The alumina cell must produce four smeltable raw aluminum items");
        // Core historically assigns the GT Neutronium field to Amprosium. The neutronium registry
        // entry still exists, but its blast temperature would lock the first late-game coils.
        var metal = GTOMaterials.Amprosium.getId().toString();
        var charges = catalog.plans().stream().filter(plan -> plan.requirements().stream()
                .anyMatch(s -> s.id().equals(metal))).map(p -> p.route().path()).collect(Collectors.toSet());
        h.assertTrue(charges.equals(java.util.Set.of("cosmic_dust_dispersant", "xenotime_copper_i_kpba_nanotubes_dust",
                        "ce_ox_poly_dopamine_reinforced_polytetrafluoroethylene_foil", "neutronium_boule",
                        "ruthenium_trinium_americium_neutronate", "fissioned_uranium_235_dust")),
                "Expected all six Amprosium recipes before neutronium processing, got " + charges);
    }

    private static void checkElectrodes(GameTestHelper h) {
        var type = GTORecipeTypes.ELECTROPLATING_RECIPES;
        for (var program : CoreChemistry.catalog().electrodes()) {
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
            checkSolids(h, job, program.inputs(), program.outputs(), Map.of(), List.of(), 0,
                    tool.isEmpty() ? 0 : 1, 1, Integer.MAX_VALUE);
        }
    }

    static GTRecipe recipe(GameTestHelper h, GTRecipeTypeEntry type, Identifier key) {
        var entry = h.getLevel().recipeAccess().recipeMap().byKey(ResourceKey.create(Registries.RECIPE, key));
        h.assertTrue(entry != null && entry.value() instanceof GTRecipe recipe && recipe.getType() == type.get(),
                "Missing or replaced Chemistry program " + key);
        var job = (GTRecipe) entry.value();
        checkIndexed(h, key, job);
        return job;
    }

    static void checkIndexed(GameTestHelper h, Identifier key, GTRecipe job) {
        for (var cap : List.of(ItemRecipeCapability.CAP, FluidRecipeCapability.CAP)) {
            h.assertTrue(job.getInputContents(cap).size() <= job.getType().getMaxInputs(cap)
                            && job.getOutputContents(cap).size() <= job.getType().getMaxOutputs(cap),
                    "Recipe exceeds the machine's input or output slots for " + cap + " in " + key);
        }
        // A recipe can exist by ID but still be hidden behind another recipe in the ingredient tree.
        var found = job.getType().db().find(Map.of(
                ItemRecipeCapability.CAP, List.copyOf(RecipeHelper.getInputItems(job)),
                FluidRecipeCapability.CAP, List.copyOf(RecipeHelper.getInputFluids(job))),
                candidate -> key.equals(candidate.id));
        h.assertTrue(found != null && job.getType().getRecipesInCategory(job.recipeCategory).contains(job),
                "Unreachable through machine lookup or missing from the viewer category " + key);
    }

    static GTRecipeTypeEntry type(Equipment vessel) {
        return switch (vessel) {
            case REACTOR -> GTRecipeTypes.CHEMICAL_RECIPES;
            case LARGE_REACTOR -> GTRecipeTypes.LARGE_CHEMICAL_RECIPES;
            case MIXER -> GTRecipeTypes.MIXER_RECIPES;
            case FERMENTER -> GTRecipeTypes.FERMENTING_RECIPES;
            case BREWER -> GTRecipeTypes.BREWING_RECIPES;
            case ARC_FURNACE -> GTRecipeTypes.ARC_FURNACE_RECIPES;
            case CENTRIFUGE -> GTRecipeTypes.CENTRIFUGE_RECIPES;
            case ASSEMBLER -> GTRecipeTypes.ASSEMBLER_RECIPES;
            case MACERATOR -> GTRecipeTypes.MACERATOR_RECIPES;
            case EXTRACTOR -> GTRecipeTypes.EXTRACTOR_RECIPES;
            case SIFTER -> GTRecipeTypes.SIFTER_RECIPES;
            case THERMAL_CENTRIFUGE -> GTRecipeTypes.THERMAL_CENTRIFUGE_RECIPES;
            case ELECTROMAGNETIC_SEPARATOR -> GTRecipeTypes.ELECTROMAGNETIC_SEPARATOR_RECIPES;
            case CHEMICAL_BATH -> GTRecipeTypes.CHEMICAL_BATH_RECIPES;
            case CRACKER -> GTRecipeTypes.CRACKING_RECIPES;
            case ARC_GENERATOR -> GTORecipeTypes.ARC_GENERATOR_RECIPES;
            case DIGESTION -> GTORecipeTypes.DIGESTION_TREATMENT_RECIPES;
            case DISSOLUTION -> GTORecipeTypes.DISSOLUTION_TREATMENT_RECIPES;
            case RARE_EARTH_CENTRIFUGE -> GTORecipeTypes.RARE_EARTH_CENTRIFUGAL_RECIPES;
            case POLYMERIZER -> GTORecipeTypes.POLYMERIZATION_REACTOR_RECIPES;
            case DESULFURIZER -> GTORecipeTypes.DESULFURIZER_RECIPES;
            case PETROCHEMICAL_PLANT -> GTORecipeTypes.PETROCHEMICAL_PLANT_RECIPES;
            case STEAM_CRACKER -> GTORecipeTypes.STEAM_CRACKING_RECIPES;
            case SOLIDIFIER -> GTRecipeTypes.FLUID_SOLIDFICATION_RECIPES;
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
            case VACUUM_DRYER -> GTORecipeTypes.VACUUM_DRYING_RECIPES;
            case CRYSTALLIZER -> GTORecipeTypes.CRYSTALLIZATION_RECIPES;
            case AUTOCLAVE -> GTRecipeTypes.AUTOCLAVE_RECIPES;
            case CHEMICAL_VAPOR_DEPOSITION -> GTORecipeTypes.CHEMICAL_VAPOR_DEPOSITION_RECIPES;
            case BIOCHEMICAL_REACTOR -> GTORecipeTypes.BIOCHEMICAL_REACTION_RECIPES;
            case FUEL_REFINERY -> GTORecipeTypes.FUEL_REFINING_RECIPES;
            case FLOTATION_CELL -> GTORecipeTypes.FLOTATING_BENEFICIATION_RECIPES;
            case EVAPORATION_PLANT -> GTORecipeTypes.EVAPORATION_RECIPES;
        };
    }

    static Identifier key(Plan plan, Equipment vessel) {
        var typeId = type(vessel).get().id;
        return plan.route().group() == Group.BASE ? typeId.withSuffix("/" + plan.route().path())
                : GtoceumCore.id(typeId.getPath() + "/" + plan.route().path());
    }

    private static void checkRoute(GameTestHelper h, Plan plan, Equipment vessel) {
        var key = key(plan, vessel);
        var job = recipe(h, type(vessel), key);
        var route = plan.route();
        int heat = route.coil().resolve(s -> GTRegistries.MATERIALS.getValue(Identifier.parse(s.id())).getBlastTemperature());
        int contact = job.conditions.stream().filter(HeatCondition.class::isInstance)
                .map(HeatCondition.class::cast).mapToInt(HeatCondition::threshold).findFirst().orElse(0);
        var rooms = job.conditions.stream().filter(CleanroomCondition.class::isInstance)
                .map(CleanroomCondition.class::cast).map(CleanroomCondition::getCleanroom).toList();
        var expectedRooms = switch (route.conditions().room()) {
            case NONE -> List.of();
            case CLEAN -> List.of(CleanroomType.CLEANROOM);
            case STERILE -> List.of(CleanroomType.STERILE_CLEANROOM);
            case LAW -> List.of(GTOCleanroomTypes.LAW_CLEANROOM);
        };
        var gravity = job.conditions.stream().filter(GravityCondition.class::isInstance)
                .map(GravityCondition.class::cast).map(GravityCondition::isZero).toList();
        h.assertTrue(gravity.equals(route.conditions().zeroGravity() ? List.of(true) : List.of()),
                "Wrong gravity requirement for " + key);
        var drying = job.conditions.stream().filter(DryingCondition.class::isInstance)
                .map(DryingCondition.class::cast).map(DryingCondition::requiresTrays).toList();
        h.assertTrue(drying.equals(vessel == Equipment.VACUUM_DRYER ?
                        List.of(route.path().equals("trinium_compound")) : List.of()),
                "Vacuum or researched tray gate changed for " + key);
        h.assertTrue(plan.reaction().equals(job.data.getStringOr("chemistry_reaction", ""))
                        && job.data.getBooleanOr(GTRecipe.WAIT_FOR_OUTPUTS, false)
                        && route.direction().name().toLowerCase(Locale.ROOT)
                        .equals(job.data.getStringOr("chemistry_direction", ""))
                        && route.cost().ticks() == job.duration && route.cost().euPerTick() == job.getInputEUt().voltage()
                        && heat == job.data.getIntOr("ebf_temp", 0)
                        && route.conditions().towerOnly() == job.data.getBooleanOr("disable_distillery", false)
                        && route.conditions().steel() == job.data.getBooleanOr("chemistry_steel", false)
                        && contact == route.conditions().contactKelvin()
                        && rooms.equals(expectedRooms)
                        && route.equipment().controlled() == job.conditions.stream().anyMatch(VesselCondition.class::isInstance),
                "Wrong direction, cost or conditions for " + key);
        if (vessel == Equipment.REACTOR || vessel == Equipment.LARGE_REACTOR) {
            var guide = ChamberInformation.guide(job);
            int lining = vessel == Equipment.LARGE_REACTOR ? 1 : 0;
            int controls = route.conditions().chamber() == null ? 0 : 5;
            int steel = lining > 0 && controls > 0 && route.conditions().steel() ? 1 : 0;
            h.assertTrue(guide.size() == lining + controls + steel,
                    "Plant settings on the wrong viewer recipe " + key);
        }
        checkBatch(h, job, plan.batch(), route.circuit(), plan.catalysts(), 1, route.outputStackLimit());
    }

    private static void checkBatch(GameTestHelper h, GTRecipe job, Batch batch, int circuit,
                                   List<Species.Portion> catalysts, int factor, int stackLimit) {
        var feeds = RecipeHelper.getInputFluids(job);
        var tanks = job.getInputContents(FluidRecipeCapability.CAP);
        int retained = 0;
        for (var catalyst : catalysts) {
            if (catalyst.species().form().solid()) continue;
            var actual = feeds.get(retained++);
            h.assertTrue(actual.getFluid() == fluid(catalyst.species()).getFluid() &&
                    actual.getAmount() == catalyst.amount(), "Wrong retained fluid for " + job.id);
        }
        for (int i = 0; i < tanks.size(); i++) {
            h.assertTrue((tanks.get(i).chance() == 0) == (i < retained),
                    "Unexpected reusable fluid slot in " + job.id);
        }
        checkFluids(h, job.id, batch.inputs(), feeds.subList(retained, feeds.size()), factor);
        checkFluids(h, job.id, batch.outputs(), RecipeHelper.getOutputFluids(job), factor);
        var items = job.getInputContents(ItemRecipeCapability.CAP);
        int in = 0;
        if (circuit != 0) {
            var selector = items.get(in++);
            h.assertTrue(selector.chance() == 0 &&
                    ItemRecipeCapability.CAP.of(selector.content()).test(IntCircuitBehaviour.stack(circuit)),
                    "Wrong reusable circuit for " + job.id);
        }
        for (var catalyst : catalysts) {
            if (!catalyst.species().form().solid()) continue;
            var item = items.get(in++);
            var ingredient = ItemRecipeCapability.CAP.of(item.content());
            var expected = solid(catalyst.species(), catalyst.amount());
            h.assertTrue(item.chance() == 0 && !expected.isEmpty() && ingredient.test(expected)
                    && ingredient.count() == catalyst.amount(), "Wrong reusable catalyst in " + job.id);
        }
        checkSolids(h, job, batch.inputs(), batch.outputs(), batch.inputChances(), batch.rolls(),
                batch.trailingSolids(), in, factor, stackLimit);
    }

    private static void checkSolids(GameTestHelper h, GTRecipe job, Map<Species, Integer> inputs,
                                    Map<Species, Integer> outputs, Map<Species, Integer> inputChances,
                                    List<Recovery.Roll> rolls, int tail, int in, int factor, int stackLimit) {
        var items = job.getInputContents(ItemRecipeCapability.CAP);
        for (var entry : inputs.entrySet()) {
            var substance = entry.getKey();
            if (!substance.form().solid()) continue;
            var stack = solid(substance, entry.getValue());
            var item = items.get(in++);
            int expectedChance = inputChances.getOrDefault(substance, 10_000);
            h.assertTrue((long) item.chance() * 10_000 == (long) expectedChance * item.maxChance(),
                    "Wrong input consumption chance in " + job.id);
            var feed = ItemRecipeCapability.CAP.of(item.content());
            h.assertTrue(!stack.isEmpty() && feed.test(stack) && feed.count() * factor == entry.getValue(),
                    "Wrong solid input " + substance.id() + " in " + job.id);
        }
        var solids = RecipeHelper.getOutputItems(job);
        int firstRoll = solids.size() - rolls.size() - tail;
        int out = 0;
        for (var entry : outputs.entrySet()) {
            var substance = entry.getKey();
            if (!substance.form().solid()) continue;
            for (int left = entry.getValue(); left > 0; left -= stackLimit) {
                int amount = Math.min(left, stackLimit);
                int slot = out < firstRoll ? out : out + rolls.size();
                var guaranteed = job.getOutputContents(ItemRecipeCapability.CAP).get(slot);
                h.assertTrue(guaranteed.chance() == guaranteed.maxChance(), "Unexpected chance in " + job.id);
                var product = solids.get(slot);
                out++;
                var expected = solid(substance, amount);
                h.assertTrue(!expected.isEmpty() && product.is(expected.getItem()) && product.getCount() * factor == amount,
                        "Wrong solid output " + substance.id() + " in " + job.id);
            }
        }
        int slot = firstRoll;
        for (var roll : rolls) {
            var content = job.getOutputContents(ItemRecipeCapability.CAP).get(slot);
            var expected = solid(roll.product(), roll.count());
            var rolled = solids.get(slot);
            h.assertTrue(!expected.isEmpty() && ItemStack.isSameItemSameComponents(rolled, expected)
                    && rolled.getCount() * factor == roll.count()
                    && content.chance() == roll.chance() && content.maxChance() == roll.maxChance(),
                    "Wrong byproduct or roll " + slot + " in " + job.id);
            slot++;
            out++;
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
        if (substance.form() == Species.Form.ITEM) {
            var id = Identifier.parse(substance.id());
            if (!BuiltInRegistries.ITEM.containsKey(id)) throw new AssertionError("Unregistered item " + id);
            return new ItemStack(BuiltInRegistries.ITEM.getValue(id), count);
        }
        var prefix = switch (substance.form()) {
            case DUST -> TagPrefix.dust;
            case SMALL_DUST -> TagPrefix.dustSmall;
            case TINY_DUST -> TagPrefix.dustTiny;
            case IMPURE_DUST -> TagPrefix.dustImpure;
            case PURE_DUST -> TagPrefix.dustPure;
            case ORE -> TagPrefix.ore;
            case CRUSHED_ORE -> TagPrefix.crushed;
            case PURIFIED_ORE -> TagPrefix.crushedPurified;
            case REFINED_ORE -> TagPrefix.crushedRefined;
            case ROCK -> TagPrefix.rock;
            case DYE -> TagPrefix.dye;
            case FRAME -> TagPrefix.frameGt;
            case ION_MEMBRANE -> ChemicalForms.ION_MEMBRANE;
            case CATALYST -> ChemicalForms.CATALYST;
            case ROD -> TagPrefix.rod;
            case LONG_ROD -> TagPrefix.rodLong;
            case GEM -> TagPrefix.gem;
            case CHIPPED_GEM -> TagPrefix.gemChipped;
            case FLAWED_GEM -> TagPrefix.gemFlawed;
            case FLAWLESS_GEM -> TagPrefix.gemFlawless;
            case EXQUISITE_GEM -> TagPrefix.gemExquisite;
            case CRYSTAL_SEED -> GTOTagPrefix.CRYSTAL_SEED;
            case ARTIFICIAL_GEM -> GTOTagPrefix.ARTIFICIAL_GEM;
            case INGOT -> TagPrefix.ingot;
            case NUGGET -> TagPrefix.nugget;
            case HOT_INGOT -> TagPrefix.ingotHot;
            case PLATE -> TagPrefix.plate;
            case DENSE_PLATE -> TagPrefix.plateDense;
            case BOLT -> TagPrefix.bolt;
            case FOIL -> TagPrefix.foil;
            case FLAKE -> GTOTagPrefix.FLAKES;
            case NANO -> GTOTagPrefix.NANO;
            case NANITES -> GTOTagPrefix.NANITES;
            case PARTICLE_SOURCE -> GTOTagPrefix.PARTICLE_SOURCE;
            case MILLED -> GTOTagPrefix.MILLED;
            default -> throw new AssertionError("Unexpected solid form " + substance.form());
        };
        return ChemicalHelper.get(prefix, GTRegistries.MATERIALS.getValue(Identifier.parse(substance.id())), count);
    }

    static FluidStack fluid(Species substance) {
        var phase = switch (substance.form()) {
            case GAS -> FluidStorageKeys.GAS;
            case LIQUID -> FluidStorageKeys.LIQUID;
            case PLASMA -> FluidStorageKeys.PLASMA;
            case DISCHARGED -> ChemicalPhases.ENERGY_RELEASE;
            default -> throw new AssertionError("Unexpected fluid form " + substance.form());
        };
        return GTRegistries.MATERIALS.getValue(Identifier.parse(substance.id())).getFluid(phase, 1);
    }
}
