// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.mineralogy.Mineralogy;
import cc.aoii.mineralogy.NativeLayer;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.api.recipe.DimensionRecords;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.api.research.scanning.DataScanningManager;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.machine.multiblock.noenergy.HarmonyMachine;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.api.data.worldgen.ores.OreGenerationProvider;
import dev.gtoceum.core.api.space.SpaceBody;
import dev.gtoceum.core.api.space.SpaceResources;
import dev.gtoceum.core.common.machine.multiblock.noenergy.AlgaeFarmMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.core.mixins.ShapedRecipeAccessor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleItemRecipe;

import java.util.*;

/** Material reachability. This does not prove that the required machines or destinations are unlocked. */
final class SupplyAudit {
    record Edge(String path, List<Set<String>> inputs, Set<String> outputs) {}

    static String item(ItemStack stack) {
        if (stack.is(dev.gtoceum.core.common.data.GTOItems.DATA_DISC.asItem())) {
            var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            if (data != null) {
                var tag = data.copyTag();
                for (var kind : List.of("component", "element")) {
                    String key = tag.getStringOr(kind, "");
                    if (!key.isEmpty()) return "disc/" + kind + "/" + key;
                }
            }
        }
        return stack.isEmpty() || stack.is(Items.BARRIER) ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    static Set<String> items(ItemStack[] stacks) {
        var result = new TreeSet<String>();
        for (var stack : stacks) if (!stack.isEmpty() && !stack.is(Items.BARRIER)) result.add(item(stack));
        return result;
    }

    private static Set<String> fluids(Object content) {
        var result = new TreeSet<String>();
        for (var stack : SizedIngredientExtensions.getFluids(FluidRecipeCapability.CAP.of(content))) {
            if (stack.isEmpty()) continue;
            var fluid = stack.getFluid();
            // A flowing variant in a tag cannot bootstrap its still fluid from an external source.
            if (fluid instanceof net.minecraft.world.level.material.FlowingFluid flowing) fluid = flowing.getSource();
            result.add("fluid/" + BuiltInRegistries.FLUID.getKey(fluid));
        }
        return result;
    }

    private static void sources(GameTestHelper helper, Set<String> supplied) {
        var registry = helper.getLevel().registryAccess();
        // Without any starter the farm rolls an alga from water alone.
        for (var alga : AlgaeFarmMachine.algae()) supplied.add(item(alga.getDefaultInstance()));
        for (var entry : registry.lookupOrThrow(GTRegistries.Keys.BEDROCK_FLUID).listElements().toList()) {
            var deposit = entry.value();
            if (!entry.key().identifier().getNamespace().equals(GtoceumCore.ID) || deposit.getWeight() <= 0 ||
                    deposit.getMinimumYield() <= 0 || deposit.dimensionFilter.stream().map(SpaceBody::of)
                    .noneMatch(body -> body != null && body.installed())) continue;
            supplied.add("fluid/" + BuiltInRegistries.FLUID.getKey(deposit.getStoredFluid()));
        }
        for (var entry : registry.lookupOrThrow(GTRegistries.Keys.ORE_VEIN).listElements().toList()) {
            var vein = entry.value();
            if (!entry.key().identifier().getNamespace().equals(Mineralogy.ID) ||
                    vein.layer() instanceof NativeLayer) continue;
            for (var dimension : vein.dimensionFilter()) {
                var body = SpaceBody.of(dimension);
                if (body == null || body == SpaceBody.EARTH || !body.installed()) continue;
                for (var part : vein.veinGenerator().getAllEntries()) {
                    part.vein().right().stream().flatMap(mat -> OreGenerationProvider.get().oreBlocks(vein, mat))
                            .forEach(block -> supplied.add(item(new ItemStack(block))));
                }
            }
        }
        supplied.remove("");
        GtoceumCore.LOGGER.info("Supply audit farm and planetary sources: {}", supplied.size());
    }

    private static void resolve(List<Edge> pending, Set<String> supplied) {
        // A cycle cannot bootstrap itself. Every ingredient needs at least one available alternative.
        while (pending.removeIf(edge -> {
            for (var choices : edge.inputs) if (Collections.disjoint(supplied, choices)) return false;
            supplied.addAll(edge.outputs);
            return true;
        })) {}
    }

    private static boolean assembly(Edge edge) {
        return edge.path.startsWith("assembly_line/") || edge.path.startsWith("suprachronal_assembly_line/");
    }

    private static void checkElevatorCargoes(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager().recipeMap();
        record Cargo(int circuit, int tier, ItemStack ore) {}
        var cargoes = List.of(
                new Cargo(14, 1, ChemicalHelper.get(TagPrefix.ore, GTOMaterials.AlienAlgae, 20)),
                new Cargo(26, 3, ChemicalHelper.get(TagPrefix.ore, GTOMaterials.Uruium, 60)),
                new Cargo(27, 3, ChemicalHelper.get(TagPrefix.ore, GTOMaterials.Bloodstone, 64)),
                new Cargo(31, 5, ChemicalHelper.get(TagPrefix.ore, GTOMaterials.Vibranium, 64)),
                new Cargo(32, 6, ChemicalHelper.get(TagPrefix.ore, GTOMaterials.Starmetal, 60)));
        var checked = new HashSet<Identifier>();
        for (var cargo : cargoes) {
            helper.assertFalse(cargo.ore().isEmpty(), "Missing elevator ore on circuit " + cargo.circuit());
            for (int mk = 1; mk <= 6; mk++) {
                var routes = SpaceResources.collection(recipes, SpaceResources.CollectionMode.MINING, mk, cargo.circuit());
                helper.assertTrue(routes.size() == (mk < cargo.tier() ? 0 : 2),
                        "Wrong fuel or drone options for circuit " + cargo.circuit() + " MK" + mk);
                for (var recipe : routes) {
                    var output = RecipeHelper.getOutputItems(recipe);
                    helper.assertTrue(checked.add(recipe.id) && output.size() == 1 &&
                            output.getFirst().is(cargo.ore().getItem()) && output.getFirst().getCount() == cargo.ore().getCount() &&
                            RecipeHelper.getOutputFluids(recipe).isEmpty() &&
                            recipe.data.getIntOr(GTORecipeDataKeys.TIER, 0) == cargo.tier(),
                            "Wrong elevator shipment " + recipe.id);
                }
            }
        }
        helper.assertTrue(checked.size() == recipes.byType(GTORecipeTypes.MINER_MODULE_RECIPES.get()).size(),
                "Unexpected elevator mining route");
    }

    private static void checkEndgame(GameTestHelper helper, Set<String> supplied) {
        var recipes = helper.getLevel().getServer().getRecipeManager().recipeMap();
        if (SpaceBody.GLACIO.installed()) {
            var surface = SpaceBody.GLACIO.surface();
            var survey = recipes.byType(GTORecipeTypes.WORLD_DATA_SCANNER_RECIPES.get()).stream()
                    .map(holder -> holder.value()).filter(recipe -> recipe.id.getPath().endsWith("/glacio_spirit"))
                    .findFirst().orElseThrow(() -> new AssertionError("Missing Glacio spirit survey"));
            helper.assertTrue(survey.conditions.stream().anyMatch(condition -> condition instanceof
                            com.gregtechceu.gtceu.common.recipe.condition.DimensionCondition dim &&
                            dim.getDimension().equals(surface)), "Spirit survey must run on Glacio");
            helper.assertTrue(survey.getInputContents(ItemRecipeCapability.CAP).stream().anyMatch(input -> {
                var selector = ItemRecipeCapability.CAP.of(input.content());
                return input.chance() == 0 && selector.test(DimensionRecords.stack(surface)) &&
                        !selector.test(DimensionRecords.stack(Level.OVERWORLD));
            }), "Spirit survey requires an exact reusable Glacio record");
        }
        var tiers = new TreeSet<Integer>();
        for (var holder : recipes.byType(GTORecipeTypes.COSMOS_SIMULATION_RECIPES.get())) {
            var recipe = holder.value();
            int tier = recipe.data.getIntOr(GTORecipeDataKeys.TIER, 0);
            tiers.add(tier);
            var feeds = recipe.getInputContents(FluidRecipeCapability.CAP).stream()
                    .map(c -> FluidRecipeCapability.CAP.of(c.content())).toList();
            for (var gas : List.of(GTMaterials.Hydrogen, GTMaterials.Helium)) {
                helper.assertTrue(feeds.stream().anyMatch(f -> f.test(gas.getFluid(HarmonyMachine.GAS)) &&
                        f.amount() == HarmonyMachine.GAS), "Incorrect " + gas + " cost " + recipe.id + " " + feeds);
            }
            if (tier == 10) continue;
            var input = recipe.getInputContents(ItemRecipeCapability.CAP).getFirst();
            var selector = ItemRecipeCapability.CAP.of(input.content());
            helper.assertTrue(input.chance() == 0 && !selector.test(DimensionRecords.stack(Level.NETHER)),
                    "Survey must be exact and reusable " + recipe.id);
            var plasma = GTOMaterials.RawStarMatter.getFluid(FluidStorageKeys.PLASMA, 1).getFluid();
            int amount = RecipeHelper.getOutputFluids(recipe).stream().filter(f -> f.getFluid() == plasma)
                    .mapToInt(f -> f.getAmount()).sum();
            helper.assertTrue(amount == (tier > 2 ? tier << 16 : 0), "Incorrect raw star yield " + recipe.id);
        }
        helper.assertTrue(tiers.contains(1) && tiers.contains(10) && HarmonyMachine.cost(10, 4).bitLength() > 63 &&
                HarmonyMachine.runsToAdvance(1) == 21, "Missing first or final simulation");
        checkElevatorCargoes(helper);
        if (SpaceBody.SATURN_RING.installed()) {
            var stone = BuiltInRegistries.ITEM.getOptional(Identifier.parse("stellaris_far_orbits:saturn_ring_stone"))
                    .orElseThrow().getDefaultInstance();
            helper.assertTrue(recipes.byType(com.gregtechceu.gtceu.common.data.GTRecipeTypes.MACERATOR_RECIPES.get())
                    .stream().map(holder -> holder.value()).anyMatch(recipe ->
                            recipe.id.equals(GtoceumCore.id("macerator/saturn_ring_grunt")) &&
                            recipe.getInputContents(ItemRecipeCapability.CAP).stream()
                                    .anyMatch(input -> ItemRecipeCapability.CAP.of(input.content()).test(stone)) &&
                            RecipeHelper.getOutputItems(recipe).stream().anyMatch(stack -> stack.getCount() == 4 &&
                                    item(stack).equals("gtoceum_core:saturn_ring_grunt"))),
                    "Macerate the actual Saturn Ring terrain drop into four fragments");
        }
        if (!SpaceBody.SOLAR_SURFACE.installed()) return;
        for (int tier = 1; tier <= 10; tier++) helper.assertTrue(tiers.contains(tier), "Unreachable simulation tier " + tier);
        var registry = helper.getLevel().registryAccess();
        var biome = registry.lookupOrThrow(Registries.BIOME).getOrThrow(ResourceKey.create(Registries.BIOME,
                Identifier.fromNamespaceAndPath("stellaris_far_orbits", "solar_surface_tartarite_biome"))).value();
        var blob = registry.lookupOrThrow(Registries.PLACED_FEATURE).getOrThrow(ResourceKey.create(
                Registries.PLACED_FEATURE, Identifier.fromNamespaceAndPath(Mineralogy.ID, "solar_surface_tartarite"))).value();
        helper.assertTrue(biome.getGenerationSettings().hasFeature(blob), "Missing Solar Surface Tartarite deposits");
        supplied.add(item(ChemicalHelper.get(TagPrefix.ore, GTOMaterials.Tartarite)));
    }

    static void check(GameTestHelper helper) {
        var edges = new ArrayList<Edge>();
        var supplied = new HashSet<String>();
        sources(helper, supplied);
        checkEndgame(helper, supplied);
        var environment = new TreeSet<>(supplied);
        var requirements = new TreeMap<String, Requirements>();
        var craftingYields = new TreeMap<String, Integer>();
        var missing = new TreeSet<String>();
        var survival = Boolean.getBoolean("gtoceum.smoke.reload") ? new SurvivalReport() : null;
        for (var holder : helper.getLevel().getServer().getRecipeManager().getRecipes()) {
            var id = holder.id().identifier();
            // Optional salvage reverses active jobs. It cannot establish first production of their inputs.
            if (holder.value() instanceof GTRecipe salvage &&
                    salvage.getType() == dev.gtoceum.core.common.data.GTORecipeTypes.DISASSEMBLY_RECIPES.get()) continue;
            boolean core = id.getNamespace().equals(GtoceumCore.ID);
            int craftingYield = 0;
            boolean gregtech = id.getNamespace().equals("gtceu");
            if (!core && !gregtech && survival == null) continue;
            var inputs = new ArrayList<Set<String>>();
            var outputs = new TreeSet<String>();
            if (holder.value() instanceof GTRecipe recipe) {
                for (var entry : recipe.getInputContents(ItemRecipeCapability.CAP))
                    inputs.add(items(SizedIngredientExtensions.getItems(ItemRecipeCapability.CAP.of(entry.content()))));
                for (var entry : recipe.getInputContents(FluidRecipeCapability.CAP)) inputs.add(fluids(entry.content()));
                for (var entry : recipe.getOutputContents(ItemRecipeCapability.CAP))
                    outputs.addAll(items(SizedIngredientExtensions.getItems(ItemRecipeCapability.CAP.of(entry.content()))));
                for (var entry : recipe.getOutputContents(FluidRecipeCapability.CAP)) outputs.addAll(fluids(entry.content()));
            } else if (holder.value() instanceof ShapedRecipe shaped) {
                for (var cell : shaped.getIngredients()) cell.ifPresent(i -> inputs.add(items(SizedIngredientExtensions.getItems(i))));
                var result = ((ShapedRecipeAccessor) shaped).getResult().create();
                outputs.add(item(result));
                craftingYield = result.getCount();
            } else if (holder.value() instanceof ShapelessRecipe shapeless) {
                var placement = shapeless.placementInfo();
                if (placement.isImpossibleToPlace() || shapeless.result() == null) continue;
                for (var ingredient : placement.ingredients()) inputs.add(items(SizedIngredientExtensions.getItems(ingredient)));
                var result = shapeless.result().create();
                outputs.add(item(result));
                craftingYield = result.getCount();
            } else if (holder.value() instanceof SingleItemRecipe single) {
                inputs.add(items(SizedIngredientExtensions.getItems(single.input())));
                for (var display : single.display()) {
                    for (var result : display.result().resolveForStacks(SizedIngredientExtensions.displayContext())) {
                        outputs.add(item(result));
                        craftingYield = result.getCount();
                    }
                }
            } else {
                if (survival != null) survival.mechanics(id, holder.value(), helper.getLevel().registryAccess());
                continue;
            }
            outputs.remove("");
            String path = core ? id.getPath() : id.toString();
            var edge = new Edge(path, inputs, outputs);
            boolean baseline = core || gregtech && outputs.stream().anyMatch(k -> k.contains("gtoceum_core:"));
            if (survival != null) survival.add(edge, holder.value(), craftingYield, baseline);
            if (!baseline) continue;
            for (var choices : inputs) {
                if (core && choices.isEmpty()) missing.add(id.getPath());
                for (var choice : choices) if (!choice.startsWith("gtoceum_core:") &&
                        !choice.startsWith("fluid/gtoceum_core:")) supplied.add(choice);
            }
            edges.add(edge);
            if (craftingYield > 0 && outputs.size() == 1) craftingYields.put(path, craftingYield);
            if (holder.value() instanceof GTRecipe recipe && Boolean.getBoolean("gtoceum.smoke.reload"))
                requirements.put(path, requirements(recipe));
        }
        // These outputs come from controller ticks, outside the recipe map. Require the installed
        // machinery and a runnable input chain. Never grant the byproducts as starting resources.
        var cycles = new ArrayList<Edge>();
        for (var edge : edges) {
            if (edge.path.equals("water_purification_plant/c")) {
                var feed = new ArrayList<>(edge.inputs);
                feed.add(Set.of("gtoceum_core:water_purification_plant"));
                feed.add(Set.of("gtoceum_core:flocculation_purification_unit"));
                feed.add(Set.of("fluid/gregtech_chemistry:poly_aluminium_chloride"));
                cycles.add(new Edge("controller/flocculation", feed, Set.of("fluid/gregtech_chemistry:flocculation_waste_solution")));
            } else if (edge.path.equals("fission_reactor/reactor_uranium_dual")) {
                var feed = new ArrayList<>(edge.inputs);
                feed.add(Set.of("gtoceum_core:fission_reactor"));
                feed.add(Set.of("gtoceum_core:fission_fuel_component"));
                feed.add(Set.of("gtoceum_core:fission_cooler_component"));
                feed.add(Set.of("fluid/gtceu:sodium_potassium"));
                for (String state : List.of("hot", "supercritical"))
                    cycles.add(new Edge("controller/fission_" + state, feed,
                            Set.of("fluid/gregtech_chemistry:" + state + "_sodium_potassium")));
            }
        }
        // The bank issues membership cards when it is used.
        cycles.add(new Edge("use/palm_sized_bank", List.of(Set.of("gtoceum_core:palm_sized_bank")),
                Set.of("gtoceum_core:greg_membership_card")));
        int loadedRecipes = edges.size();
        edges.addAll(cycles);
        var pending = new ArrayList<>(edges);
        resolve(pending, supplied);
        var produced = new HashSet<String>();
        edges.forEach(e -> produced.addAll(e.outputs));
        helper.assertTrue(dev.gtoceum.core.common.data.GTORecipeTypes.CHEMICAL_BATH_RECIPES.get()
                .getMaxInputs(FluidRecipeCapability.CAP) >= 2, "Platinum resin needs two chemical bath tanks");
        for (String key : List.of("woven_kevlar", "cerebrum", "reinforced_echo_shard", "bedrock_drill",
                "uhv_loom", "uhv_cluster", "uhv_rolling", "uhv_unpacker", "uhv_arc_generator",
                "amprosium_borosilicate_glass", "highly_concurrent_intensive_optical_computing_channel",
                "sealed_exotic_singularity_platform", "platinum_sdb_resin_dust", "super_blast_smelter",
                "infinite_cell_component", "eye_of_harmony")) {
            helper.assertTrue(produced.contains(GtoceumCore.ID + ":" + key), "Missing component recipe for " + key);
        }
        var required = new ArrayList<>(List.of("ulv_electric_motor", "ulv_electric_piston", "ulv_conveyor_module",
                "ulv_robot_arm", "ulv_electric_pump", "ulv_fluid_regulator", "precision_steam_mechanism"));
        if (Boolean.getBoolean("gtoceum.smoke.reload")) required.addAll(List.of("planet_scan_satellite",
                "planet_data_chip", "satellite_control_center", "rocket_drive_1", "barnarda_c_log",
                "greenhouse", "incubator", "speeding_pipe", "warped_ender_pearl", "super_blast_smelter",
                "glacio_spirit", "pygro_sample", "pygro_brute_sample", "mogler_sample", "sulfur_creeper_sample",
                "digestion_tank", "dissolving_tank", "biochemical_extraction", "pigment_mixer",
                "bio_data_access_hatch", "intelligent_scanning_management_platform",
                "infinite_cell_component", "nano_scale_niobium_dust", "nano_scale_zirconium_dust",
                "igbt_chip", "fpga_chip", "uhv_super_wireless_energy_transfer_unit", "uhv_super_wireless_energy_unit"));
        for (String key : required) {
            String id = GtoceumCore.ID + ":" + key;
            helper.assertTrue(produced.contains(id) && supplied.contains(id), "No baseline production route for " + id);
        }
        for (String tier : List.of("lv", "mv", "hv")) {
            for (String direction : List.of("input", "output")) {
                String hatch = "gtoceum_core:" + tier + "_energy_" + direction + "_hatch_16a";
                helper.assertTrue(supplied.contains(hatch), "Missing production route for " + hatch);
            }
        }
        if (Boolean.getBoolean("gtoceum.smoke.reload")) {
            for (String key : List.of("fluid/gregtech_chemistry:isobutylene", "gregtech_chemistry:dicarboxy_biphenyl_dust",
                    "gtoceum_core:saturn_ring_grunt", "fluid/gregtech_chemistry:flocculation_waste_solution",
                    "fluid/gregtech_chemistry:hot_sodium_potassium", "fluid/gregtech_chemistry:supercritical_sodium_potassium"))
                helper.assertTrue(supplied.contains(key), "Missing baseline industrial route for " + key);
        }
        var gaps = new TreeSet<String>();
        var roots = new TreeSet<String>();
        for (var edge : pending) {
            var blockers = new ArrayList<Set<String>>();
            for (var choices : edge.inputs) if (choices.stream().noneMatch(supplied::contains)) {
                blockers.add(choices);
                for (var choice : choices) if (!produced.contains(choice)) roots.add(choice);
            }
            if (assembly(edge))
                gaps.add(edge.path + " " + blockers);
        }
        GtoceumCore.LOGGER.info("Supply audit: {} recipes, {} unresolved, {} assembly, {} external sources, {} empty ingredients",
                loadedRecipes, pending.size(), gaps.size(), roots.size(), missing.size());
        gaps.stream().filter(g -> g.startsWith("suprachronal_assembly_line/max_"))
                .forEach(g -> GtoceumCore.LOGGER.info("Assembly supply: {}", g));
        if (Boolean.getBoolean("gtoceum.smoke.reload")) writePending("supply-unresolved.json", pending, supplied);
        if (Boolean.getBoolean("gtoceum.smoke.reload")) {
            var hosts = new TreeMap<String, Map<String, Integer>>();
            GTRegistries.MACHINES.stream().forEach(machine -> {
                for (var type : machine.getRecipeTypes())
                    hosts.computeIfAbsent(type.id.toString(), ignored -> new TreeMap<>())
                            .put(machine.getId().toString(), machine.getTier());
            });
            var unhosted = new TreeSet<String>();
            for (var requirement : requirements.values())
                if (!hosts.containsKey(requirement.machine)) unhosted.add(requirement.machine);
            helper.assertTrue(unhosted.isEmpty(), "Loaded GT recipes with no registered host " + unhosted);
            for (String machine : List.of("primitive_blast_furnace_hatch", "brick_kiln", "electric_cooking",
                    "stellar_forge", "fishing_ground", "neutron_irradiation_chamber",
                    "neutron_irradiation_hatch"))
                helper.assertTrue(supplied.contains("gtoceum_core:" + machine), "No baseline controller route " + machine);
            survival.write(helper);
            writeReport("supply-graph.json", Map.of("environment", environment, "roots", roots,
                    "hosts", hosts, "requirements", requirements, "research", research(helper),
                    "craftingYields", craftingYields,
                    "recipes", edges.stream().sorted(Comparator.comparing(Edge::path)).toList()));
        }
        // Isolate the deferred magic gate without granting ore variants or other missing inputs.
        if (Boolean.getBoolean("gtoceum.smoke.reload")) {
            var withGaia = new HashSet<>(supplied);
            withGaia.add("gtoceum_core:unstable_gaia_soul");
            var remaining = new ArrayList<>(pending);
            resolve(remaining, withGaia);
            for (String key : List.of("gtoceum_core:eye_of_harmony", "fluid/gtoceum_core:raw_star_matter_plasma",
                    "gtoceum_core:space_probe_mk3", "gtoceum_core:starmetal_ore")) {
                helper.assertTrue(withGaia.contains(key), "Missing endgame route after supplying the Gaia soul: " + key);
            }
            var missingAssemblies = remaining.stream().filter(SupplyAudit::assembly).map(Edge::path).sorted().toList();
            GtoceumCore.LOGGER.info("Assembly gaps with only the Gaia soul supplied: {}", missingAssemblies);
            helper.assertTrue(missingAssemblies.stream().allMatch("assembly_line/gravity_bending_device"::equals),
                    "Unexpected assembly gaps after supplying the Gaia soul: " + missingAssemblies);
        }
        // Counterfactual only. Grant every unproduced resource to isolate cycles from unmodelled world sources.
        supplied.addAll(roots);
        resolve(pending, supplied);
        var bootstrap = pending.stream().filter(SupplyAudit::assembly).sorted(Comparator.comparing(Edge::path)).toList();
        // Keep the remaining alternatives together. A tag is satisfied by any one of its members.
        if (Boolean.getBoolean("gtoceum.smoke.reload")) {
            writePending("supply-blockers.json", pending, supplied);
            for (var edge : bootstrap) {
                for (var choices : edge.inputs) {
                    if (!Collections.disjoint(supplied, choices)) continue;
                    helper.assertTrue(edge.path.equals("assembly_line/gravity_bending_device") &&
                                    choices.equals(Set.of("gtoceum_core:laureril_rod")),
                            "Unresolved assembly cycle in " + edge.path + " through " + choices);
                }
            }
            String catalyst = "gregtech_chemistry:dmap_catalyst";
            helper.assertTrue(produced.contains(catalyst) && !roots.contains(catalyst) && supplied.contains(catalyst),
                    "Missing chemical catalyst route for " + catalyst);
            for (String key : List.of("fluid/aether", "fluid/salamander", "fluid/infinity", "fluid/spacetime",
                    "exotic_mainframe", "resonating_gem", "soul_crystal_gem", "abyssalalloy_plate",
                    "cosmic_mainframe", "timepiece", "hyperdimensional_drone", "magnesium_oxide_ceramic_flake",
                    "legendarium_superconductor_base", "eschericia_petri_dish",
                    "hyperthermophilic_archaeon_dish", "woven_kevlar", "bedrock_drill", "superheavy_mix_dust",
                    "fluid/blazecube_plasma", "fluid/dragon_breath")) {
                String id = key.startsWith("fluid/") ? "fluid/gtoceum_core:" + key.substring(6) : "gtoceum_core:" + key;
                helper.assertTrue(produced.contains(id) && !roots.contains(id) && supplied.contains(id),
                        "Missing high-tier producer or unresolved recipe cycle for " + id);
            }
        }
        GtoceumCore.LOGGER.info("Assembly still blocked with all external sources supplied: {}", bootstrap.size());
        var frequency = new TreeMap<String, Integer>();
        for (var edge : bootstrap) {
            var blockers = new TreeSet<String>();
            for (var choices : edge.inputs) if (Collections.disjoint(supplied, choices)) blockers.addAll(choices);
            blockers.forEach(key -> frequency.merge(key, 1, Integer::sum));
        }
        GtoceumCore.LOGGER.info("Most frequent remaining assembly inputs: {}", frequency.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(12).toList());
        if (Boolean.getBoolean("gtoceum.audit.verbose")) {
            gaps.forEach(g -> GtoceumCore.LOGGER.info("Unresolved assembly: {}", g));
            GtoceumCore.LOGGER.info("Supply sources: {}", roots);
        }
        GtoceumCore.LOGGER.info("Empty ingredients: {}", missing);
        helper.assertTrue(edges.stream().filter(e -> e.path.startsWith("suprachronal_assembly_line/max_")).count() == 9,
                "Audit all nine MAX recipes");
        helper.assertTrue(missing.stream().noneMatch(p -> p.startsWith("assembly_line/") ||
                p.startsWith("suprachronal_assembly_line/")), "Empty assembly ingredients: " + missing);
    }

    private static void writePending(String file, List<Edge> pending, Set<String> supplied) {
        var unresolved = pending.stream().map(edge -> new Edge(edge.path,
                edge.inputs.stream().filter(choices -> Collections.disjoint(supplied, choices)).toList(),
                edge.outputs.stream().filter(key -> !supplied.contains(key)).collect(java.util.stream.Collectors.toCollection(TreeSet::new))))
                .filter(edge -> !edge.outputs.isEmpty()).sorted(Comparator.comparing(Edge::path)).toList();
        writeReport(file, unresolved);
    }

    private record Gate(int tier, long work, long scannedWork, String discovery, Set<String> samples,
                        List<String> parents, Map<String, Long> points) {}

    private static Map<String, Gate> research(GameTestHelper helper) {
        var history = TeamResearch.get(helper.getLevel());
        var fresh = UUID.randomUUID();
        var scanned = UUID.randomUUID();
        var targets = new TreeMap<String, Set<String>>();
        for (var node : ResearchNode.values()) targets.put(node.discoveryKey(), new TreeSet<>());
        for (var item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR || item == Items.BARRIER) continue;
            var entry = ChemicalHelper.getMaterialEntry(item);
            String key = DataScanningManager.itemKey(item);
            String group = entry == null ? key : DataScanningManager.materialKey(entry.material());
            if (targets.containsKey(key)) targets.get(key).add(key.substring(5));
            if (targets.containsKey(group)) targets.get(group).add(key.substring(5));
        }
        for (var fluid : BuiltInRegistries.FLUID) {
            if (fluid.defaultFluidState().isEmpty() || !fluid.defaultFluidState().isSource()) continue;
            var sample = DataScanningManager.sample(fluid);
            for (var key : List.of(sample.key(), sample.group()))
                if (targets.containsKey(key)) targets.get(key).add(sample.key());
        }
        var gates = new TreeMap<String, Gate>();
        for (var node : ResearchNode.values()) {
            String discovery = node.discoveryKey();
            var samples = targets.get(discovery);
            helper.assertTrue(!samples.isEmpty(), "Unregistered scan for " + node.getSerializedName() + " " + discovery);
            history.recordScan(scanned, discovery, discovery);
            long work = node.requiredWork(history, fresh);
            long discounted = node.requiredWork(history, scanned);
            helper.assertTrue(work > 0 && discounted >= 0 && discounted <= work,
                    "Invalid computation scaling for " + node.getSerializedName());
            var parents = node.prerequisites().stream().map(ResearchNode::getSerializedName).toList();
            helper.assertTrue(gates.keySet().containsAll(parents), "Research prerequisites out of order " + parents);
            var points = new TreeMap<String, Long>();
            node.requirements().values().forEach((tag, count) -> points.put(tag.getSerializedName(), count));
            gates.put(node.getSerializedName(), new Gate(node.carrierTier(), work, discounted, discovery,
                    samples, parents, points));
        }
        helper.assertTrue(gates.size() == 153, "Audit all normal research nodes, found " + gates.size());
        return gates;
    }

    private record Amount(Set<String> choices, int quantity, int chance, int maxChance) {}

    record Requirements(String machine, long voltage, long amperage, int duration, long startupEU,
                                List<String> conditions, List<Amount> inputs, List<Amount> outputs) {}

    static Requirements requirements(GTRecipe recipe) {
        var input = new ArrayList<Amount>();
        var output = new ArrayList<Amount>();
        for (var entry : recipe.getInputContents(ItemRecipeCapability.CAP))
            input.add(new Amount(items(SizedIngredientExtensions.getItems(ItemRecipeCapability.CAP.of(entry.content()))),
                    ItemRecipeCapability.CAP.of(entry.content()).count(), entry.chance(), entry.maxChance()));
        for (var entry : recipe.getInputContents(FluidRecipeCapability.CAP))
            input.add(new Amount(fluids(entry.content()), FluidRecipeCapability.CAP.of(entry.content()).amount(),
                    entry.chance(), entry.maxChance()));
        for (var entry : recipe.getOutputContents(ItemRecipeCapability.CAP))
            output.add(new Amount(items(SizedIngredientExtensions.getItems(ItemRecipeCapability.CAP.of(entry.content()))),
                    ItemRecipeCapability.CAP.of(entry.content()).count(), entry.chance(), entry.maxChance()));
        for (var entry : recipe.getOutputContents(FluidRecipeCapability.CAP))
            output.add(new Amount(fluids(entry.content()), FluidRecipeCapability.CAP.of(entry.content()).amount(),
                    entry.chance(), entry.maxChance()));
        var energy = recipe.getInputEUt();
        var conditions = recipe.conditions.stream().map(condition -> condition instanceof
                dev.gtoceum.core.common.recipe.condition.ResearchCondition research
                ? "research/" + research.node().getSerializedName() : condition.getClass().getSimpleName()).toList();
        return new Requirements(recipe.getType().id.toString(), energy.voltage(), energy.amperage(),
                recipe.duration, recipe.data.getLongOr("eu_to_start", 0), conditions, input, output);
    }

    static void writeReport(String file, Object report) {
        try (var writer = java.nio.file.Files.newBufferedWriter(java.nio.file.Path.of(file))) {
            new com.google.gson.Gson().toJson(report, writer);
        } catch (java.io.IOException failure) {
            throw new java.io.UncheckedIOException(failure);
        }
    }
}
