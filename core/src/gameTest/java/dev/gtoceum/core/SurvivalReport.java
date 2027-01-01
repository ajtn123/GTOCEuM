// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.recipes.handlers.ChargerRecipe;
import appeng.recipes.handlers.InscriberProcessType;
import appeng.recipes.handlers.InscriberRecipe;
import appeng.recipes.transform.TransformRecipe;
import cc.aoii.mineralogy.MineralCatalog;
import cc.aoii.mineralogy.Mineralogy;
import cc.aoii.mineralogy.NativeLayer;
import cc.aoii.mineralogy.gto.DepositConfig;
import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.block.OreBlock;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.data.worldgen.ores.OreGenerationProvider;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.item.GTDataComponents;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterialBlocks;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.recipe.condition.DimensionCondition;
import dev.gtoceum.core.ae.AncientWorld;
import dev.gtoceum.core.common.machine.mana.ManaCondenserMachine;
import dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine;
import dev.gtoceum.core.api.research.DataCrystal;
import dev.gtoceum.core.api.research.scanning.DataScanningManager;
import dev.gtoceum.core.api.space.SpaceBody;
import dev.gtoceum.core.api.space.SpaceTravel;
import dev.gtoceum.core.common.recipe.condition.BeamCondition;
import dev.gtoceum.core.common.recipe.condition.GalaxyCondition;
import dev.gtoceum.core.common.recipe.condition.GravityCondition;
import dev.gtoceum.core.common.recipe.condition.HeatCondition;
import dev.gtoceum.core.common.recipe.condition.RestrictedMachineCondition;
import dev.gtoceum.core.common.recipe.condition.VacuumCondition;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import com.gregtechceu.gtceu.common.recipe.condition.AdjacentFluidCondition;
import com.gregtechceu.gtceu.common.recipe.condition.CleanroomCondition;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import velrondevs.botania.api.recipe.BotaniaRecipe;
import velrondevs.botania.api.recipe.ElvenTradeRecipe;
import velrondevs.extrabotany.api.recipe.PedestalRecipe;
import velrondevs.masterfulbotany.common.crafting.InfuserRecipe;
import velrondevs.botania.api.recipe.ManaInfusionRecipe;
import velrondevs.botania.api.recipe.PetalApothecaryRecipe;
import velrondevs.botania.api.recipe.PureDaisyRecipe;
import velrondevs.botania.api.recipe.RecipeWithReagent;
import velrondevs.botania.api.recipe.RunicAltarRecipe;
import velrondevs.botania.api.recipe.TerrestrialAgglomerationRecipe;

import java.util.*;

import dev.gtoceum.core.RouteExport.Gates;
import dev.gtoceum.core.RouteExport.Requirements;

import static dev.gtoceum.core.RouteExport.writeReport;
import static dev.gtoceum.core.SupplyAudit.*;

/** Supplement the core-only regression report with actual native producers and world-specific gates. */
final class SurvivalReport {
    /** The recipe types that only single-block mana stations run. */
    private static final Set<String> STATIONS = Set.of("pure_daisy", "mana_pool", "petal_apothecary", "runic_altar",
            "terra_plate", "pedestal", "imbuement_chamber", "enchanting_apparatus");
    private final List<Edge> recipes = new ArrayList<>();
    private final Map<String, Requirements> requirements = new TreeMap<>();
    private final Map<String, Integer> yields = new TreeMap<>();
    private final Map<String, List<Set<String>>> stations = new TreeMap<>();
    private final Map<String, List<Integer>> tools = new TreeMap<>();
    private final Map<String, Integer> omitted = new TreeMap<>();
    private final Map<String, List<Integer>> quantities = new TreeMap<>();
    private final Map<String, Map<String, Integer>> coproducts = new TreeMap<>();
    private final Map<String, Integer> furnaceTicks = new TreeMap<>();
    private final Map<String, Long> assemblerEnergy = new TreeMap<>();
    private final Map<String, Integer> selectors = new TreeMap<>();
    private final Map<String, Set<String>> records = new TreeMap<>();
    private final Map<String, Map<String, SpecialOre>> specialOres = new TreeMap<>();
    private final Map<String, Integer> temperatures = new TreeMap<>();
    private final Set<String> steelReactorJobs = new TreeSet<>();

    private void require(String path, String key) {
        stations.computeIfAbsent(path, ignored -> new ArrayList<>()).add(Set.of(key));
    }

    void add(Edge edge, Recipe<?> recipe, int yield, boolean baseline) {
        // Sampling jobs can have no physical output. Their beam, vacuum and other gates still apply.
        if (!baseline && edge.outputs().isEmpty()) return;
        String path = edge.path();
        describe(path, recipe, edge.inputs().size());
        if (baseline) return;
        if (recipe instanceof GTRecipe gt) requirements.put(path, requirements(gt));
        recipes.add(edge);
        if (yield > 0 && edge.outputs().size() == 1) yields.put(path, yield);
    }

    Gates gates(String path, GTRecipe recipe) {
        describe(path, recipe, 0);
        return new Gates(selectors.get(path), temperatures.get(path), stations.get(path));
    }

    private void describe(String path, Recipe<?> recipe, int slots) {
        if (recipe instanceof GTRecipe gt) {
            var dimensions = new TreeSet<String>();
            Integer circuit = RouteExport.selector(gt);
            if (circuit != null) selectors.put(path, circuit);
            if (path.startsWith("gtceu:scanner/") || path.startsWith("gtceu:research_station/")) {
                for (var output : RecipeHelper.getOutputItems(gt)) {
                    var record = output.get(GTDataComponents.RESEARCH_ITEM);
                    if (record != null) records.computeIfAbsent(path, ignored -> new TreeSet<>())
                            .add("record/" + record.researchId() + "/" + item(output));
                }
                if (path.startsWith("gtceu:research_station/")) {
                    require(path, "source/hpca");
                    require(path, "gtceu:object_holder");
                }
            }
            for (var condition : gt.conditions) {
                if (condition instanceof com.gregtechceu.gtceu.common.recipe.condition.ResearchCondition research) {
                    require(path, "gtceu:basic_data_access_hatch");
                    if (path.startsWith("gtceu:assembly_line/")) {
                        var options = new TreeSet<String>();
                        for (var record : research.getData())
                            options.add("record/" + record.researchId() + "/" + item(record.dataItem()));
                        stations.computeIfAbsent(path, ignored -> new ArrayList<>()).add(options);
                    }
                }
                if (condition instanceof DimensionCondition dim && !dim.isReverse())
                    dimensions.add("visit/" + dim.getDimension().identifier());
                if (condition instanceof GalaxyCondition galaxy && !galaxy.isReverse())
                    require(path, "galaxy/" + galaxy.galaxy().name());
                if (condition instanceof CleanroomCondition cleanroom && !cleanroom.isReverse()) {
                    require(path, "gtceu:cleanroom");
                    if (cleanroom.getCleanroom() == dev.gtoceum.core.common.data.GTOCleanroomTypes.LAW_CLEANROOM)
                        require(path, "gtoceum_core:law_filter_casing");
                    else require(path, cleanroom.getCleanroom() == CleanroomType.STERILE_CLEANROOM ?
                            "gtceu:sterilizing_filter_casing" : "gtceu:filter_casing");
                }
                if (condition instanceof RestrictedMachineCondition restricted) {
                    var controllers = new TreeSet<String>();
                    GTRegistries.MACHINES.stream().filter(machine ->
                            restricted.accepts(machine) != restricted.isReverse() &&
                                    Arrays.asList(machine.getRecipeTypes()).contains(gt.getType()))
                            .forEach(machine -> controllers.add(machine.getId().toString()));
                    stations.computeIfAbsent(path, ignored -> new ArrayList<>()).add(controllers);
                }
                if (condition instanceof AdjacentFluidCondition adjacent && !adjacent.isReverse()) {
                    for (var options : adjacent.getOrInitFluids(gt)) {
                        var fluids = new TreeSet<String>();
                        for (var fluid : options) fluids.add("fluid/" + BuiltInRegistries.FLUID.getKey(fluid.value()));
                        stations.computeIfAbsent(path, ignored -> new ArrayList<>()).add(fluids);
                    }
                }
                if (condition instanceof GravityCondition gravity && !gravity.isReverse())
                    require(path, gravity.isZero() ? "source/zero_gravity" : "source/strong_gravity");
                if (condition instanceof VacuumCondition vacuum && !vacuum.isReverse())
                    require(path, "vacuum/" + vacuum.getTier());
                if (condition instanceof HeatCondition hot) {
                    if (hot.isReverse()) require(path, "source/cold_contact");
                    else if (gt.getType() == dev.gtoceum.core.common.data.GTORecipeTypes.ALCHEMY_CAULDRON_RECIPES.get()) {
                        // A bath of any fluid hot enough heats the hatch. The Large Alchemical Device heats itself.
                        var baths = new TreeSet<String>(Set.of("gtoceum_core:large_alchemical_device"));
                        for (var fluid : BuiltInRegistries.FLUID) {
                            if (fluid.getFluidType().getTemperature() >= hot.threshold() && fluid.isSource(fluid.defaultFluidState()))
                                baths.add("fluid/" + BuiltInRegistries.FLUID.getKey(fluid));
                        }
                        var hatches = new TreeSet<String>(Set.of("gtoceum_core:advanced_heat_hatch",
                                "gtoceum_core:large_alchemical_device"));
                        if (hot.threshold() <= 850) hatches.add("gtoceum_core:heat_hatch");
                        var needs = stations.computeIfAbsent(path, ignored -> new ArrayList<>());
                        needs.add(baths);
                        needs.add(hatches);
                    } else require(path, hot.threshold() > 800 ? "source/electric_heater" : "source/heater");
                }
                if (condition instanceof BeamCondition && !condition.isReverse()) require(path, "source/beam");
            }
            int heat = gt.data.getIntOr("ebf_temp", 0);
            if (heat > 0) temperatures.put(path, heat);
            if (heat > 0 && gt.data.getBooleanOr(CoilMultiblockMachine.REQUIRE_COIL_HEAT, false)) {
                var coils = new TreeSet<String>();
                GTCEuAPI.HEATING_COILS.forEach((coil, block) -> {
                    if (coil.getCoilTemperature() >= heat) coils.add(item(new ItemStack(block.get())));
                });
                stations.computeIfAbsent(path, ignored -> new ArrayList<>()).add(coils);
            }
            int casing = gt.data.getIntOr(dev.gtoceum.core.common.data.GTORecipeDataKeys.COMPONENT_ASSEMBLY_CASING_TIER, 0);
            if (casing > 0) {
                String tier = com.gregtechceu.gtceu.api.GTValues.VNL[casing];
                require(path, "gtoceum_core:component_assembly_line_casing_" + tier);
            }
            var type = gt.getType();
            // A single controller can be built with either shell. Only the large copy has this gate.
            if (type == GTRecipeTypes.LARGE_CHEMICAL_RECIPES.get() && gt.data.getBooleanOr("chemistry_steel", false)) {
                steelReactorJobs.add(path);
            }
            if (type == dev.gtoceum.core.common.data.GTORecipeTypes.WOOD_DISTILLATION_RECIPES.get() &&
                    gt.id.getPath().contains("_archwood_distillation_with_")) {
                require(path, "gtceu:iv_output_hatch_9x");
                require(path, "gtceu:zpm_hermetic_casing");
                require(path, "gtceu:fusion_glass");
            }
            if (gt.id.equals(GtoceumCore.id("vacuum_freezer/vacuum_mana_liquid")))
                require(path, "gtceu:ev_input_hatch"); // One hatch with room for the 100,000 mB batch.
            if (type == dev.gtoceum.core.common.data.GTORecipeTypes.MANA_FLOW_ASSEMBLER_RECIPES.get()) {
                for (String key : List.of("source/botania_mana", "botania:mana_pool", "botania:livingrock_wall",
                        "gtoceum_core:manasteel_casing", "gtceu:lv_input_bus", "gtceu:lv_output_bus",
                        "ars_nouveau:blue_archwood_log", "ars_nouveau:red_archwood_log",
                        "ars_nouveau:green_archwood_log", "ars_nouveau:purple_archwood_log")) require(path, key);
                int cost = gt.data.getIntOr("flow_cost", 0);
                require(path, cost <= 6400 ? "botania:mana_pylon" : cost <= 25600 ? "botania:natura_pylon" :
                        cost <= 102400 ? "masterfulbotany:alfsteel_pylon" : "botania:gaia_pylon");
                if (!gt.getInputContents(FluidRecipeCapability.CAP).isEmpty()) require(path, "gtceu:lv_input_hatch");
            }
            if (type == dev.gtoceum.core.common.data.GTORecipeTypes.ALCHEMY_CAULDRON_RECIPES.get()) {
                require(path, "source/botania_mana");
                require(path, "gtoceum_core:mv_mana_input_hatch");
                require(path, "gtceu:mv_input_bus");
                require(path, "gtceu:lv_input_hatch");
                require(path, "gtceu:lv_output_hatch");
                if (!gt.getOutputContents(ItemRecipeCapability.CAP).isEmpty()) require(path, "gtceu:lv_output_bus");
                require(path, "gtoceum_core:manasteel_casing");
            }
            if (STATIONS.contains(path.substring(path.indexOf(':') + 1, path.indexOf('/')))) require(path, "source/botania_mana");
            if (type == dev.gtoceum.core.common.data.GTORecipeTypes.RUNE_ENGRAVING_RECIPES.get()) {
                require(path, "source/botania_mana");
                require(path, "gtoceum_core:mv_mana_input_hatch");
                require(path, "gtceu:mv_input_bus");
                require(path, "gtceu:lv_input_hatch");
                require(path, "gtceu:lv_output_bus");
                for (String block : List.of("gtoceum_core:alfsteel_casing", "gtoceum_core:spell_prism_casing",
                        "gtoceum_core:original_bronze_casing", "gtoceum_core:source_fiber_mechanical_casing",
                        "gtoceum_core:infused_gold_casing", "botania:corporea_block", "gtceu:opal_block",
                        "botania:mana_glass", "ars_nouveau:source_gem_block", "gtceu:olivine_block", "botania:elf_glass",
                        "botania:bifrost_perm")) require(path, block);
            }
            if (type == dev.gtoceum.core.common.data.GTORecipeTypes.CELESTIAL_CONDENSER_RECIPES.get()) {
                for (String light : List.of("solaris", "lunara")) {
                    if (gt.data.getIntOr(light, 0) > 0) require(path, "visit/minecraft:overworld");
                }
                if (gt.data.getIntOr("voidflux", 0) > 0) require(path, "visit/minecraft:the_end");
                if (gt.data.getIntOr("stellarm", 0) > 0) require(path, "visit/stellaris:earth_orbit");
                if (gt.data.getIntOr("any", 0) > 0) require(path, "visit/minecraft:overworld");
            }
            if (type == dev.gtoceum.core.common.data.GTORecipeTypes.ELEMENTAL_RESONANCE.get()) {
                var resonance = gt.data.getCompoundOrEmpty(dev.gtoceum.core.common.data.GTORecipeDataKeys.RESONANCE);
                resonance.getString("item").ifPresent(id -> require(path, id));
                resonance.getString("fluid").ifPresent(id -> require(path, "fluid/" + id));
                require(path, "source/botania_mana");
                for (String block : List.of("gtoceum_core:the_origin_casing", "gtoceum_core:the_end_casing",
                        "gtoceum_core:the_chaos_casing", "gtoceum_core:spell_prism_casing", "gtoceum_core:source_stone_casing",
                        "gtoceum_core:terrasteel_casing", "gtoceum_core:original_bronze_casing", "ars_nouveau:spell_prism",
                        "ars_nouveau:void_prism", "ars_nouveau:source_gem_block", "botania:elf_glass",
                        "botania:mana_diamond_block", "botania:dragonstone_block", "botania:bifrost_perm",
                        "gtoceum_core:mv_mana_input_hatch")) require(path, block);
            }
            if (type == dev.gtoceum.core.common.data.GTORecipeTypes.INDUSTRIAL_ALTAR_RECIPES.get()) {
                require(path, "source/botania_mana");
                require(path, "gtoceum_core:mv_mana_input_hatch");
                require(path, "gtceu:mv_input_bus");
                require(path, "gtceu:lv_output_bus");
                require(path, "gtoceum_core:manasteel_casing");
            }
            if (type == dev.gtoceum.core.common.data.GTORecipeTypes.MANA_CONDENSER_RECIPES.get()) {
                // The standard form, which works outside Alfheim.
                require(path, "source/botania_mana");
                require(path, "gtoceum_core:mv_mana_input_hatch");
                require(path, "gtceu:mv_input_bus");
                require(path, "gtceu:lv_output_bus");
                if (!gt.getInputContents(FluidRecipeCapability.CAP).isEmpty()) require(path, "gtceu:lv_input_hatch");
                for (String block : List.of("gtoceum_core:manasteel_casing", "gtoceum_core:elementium_casing",
                        "botania:elf_glass", "botania:glimmering_livingwood", "botania:glimmering_dreamwood",
                        "botania:natura_pylon", "botania:mana_pylon", "botania:apothecary_livingrock",
                        "botania:livingrock", "minecraft:lapis_block", "botania:corporea_index", "botania:runic_altar",
                        "botania:terra_plate")) require(path, block);
            }
            if (type == dev.gtoceum.core.common.data.GTORecipeTypes.MANA_INFUSER_RECIPES.get() ||
                    type == dev.gtoceum.core.common.data.GTORecipeTypes.INFUSER_CORE_RECIPES.get()) {
                require(path, "source/botania_mana");
                require(path, "gtoceum_core:mv_mana_input_hatch");
                require(path, "gtceu:mv_input_bus");
                require(path, "gtceu:lv_output_bus");
                require(path, type == dev.gtoceum.core.common.data.GTORecipeTypes.MANA_INFUSER_RECIPES.get()
                        ? "gtoceum_core:manasteel_casing" : "gtoceum_core:source_stone_casing");
                if (!gt.getInputContents(FluidRecipeCapability.CAP).isEmpty()) require(path, "gtceu:lv_input_hatch");
            }
            if (type == dev.gtoceum.core.common.data.GTORecipeTypes.ASSEMBLER_MODULE_RECIPES.get() ||
                    type == dev.gtoceum.core.common.data.GTORecipeTypes.MINER_MODULE_RECIPES.get() ||
                    type == dev.gtoceum.core.common.data.GTORecipeTypes.DRILLING_MODULE_RECIPES.get()) {
                int tier = gt.data.getIntOr(dev.gtoceum.core.common.data.GTORecipeDataKeys.POWER_MODULE_TIER, 1);
                require(path, "elevator/" + Math.max(1, tier));
            }
            if (!dimensions.isEmpty()) stations.computeIfAbsent(path, ignored -> new ArrayList<>()).add(dimensions);
        } else if (recipe instanceof SingleItemRecipe) {
            var type = recipe.getType();
            if (type == RecipeType.SMELTING) require(path, "minecraft:furnace");
            else if (type == RecipeType.BLASTING) require(path, "minecraft:blast_furnace");
            else if (type == RecipeType.SMOKING) require(path, "minecraft:smoker");
            else if (type == RecipeType.CAMPFIRE_COOKING) require(path, "minecraft:campfire");
            else if (type == RecipeType.STONECUTTING) require(path, "minecraft:stonecutter");
            else require(path, "station/" + BuiltInRegistries.RECIPE_TYPE.getKey(type));
            if (recipe instanceof AbstractCookingRecipe cooking && type != RecipeType.CAMPFIRE_COOKING) {
                require(path, "source/furnace_fuel");
                furnaceTicks.put(path, cooking.cookingTime());
            }
        } else {
            if (recipe instanceof ShapedRecipe shaped ? shaped.getWidth() > 2 || shaped.getHeight() > 2
                    : slots > 4) require(path, "minecraft:crafting_table");
        }
    }

    private static Set<String> choices(Ingredient ingredient) {
        return items(SizedIngredientExtensions.getItems(ingredient));
    }

    void mechanics(Identifier id, Recipe<?> recipe, HolderLookup.Provider registries) {
        String path = id.getNamespace().equals(GtoceumCore.ID) ? id.getPath() : id.toString();
        var inputs = new ArrayList<Set<String>>();
        ItemStack output;
        if (recipe instanceof com.glodblock.github.extendedae.recipe.CrystalAssemblerRecipe assembler) {
            var amounts = new ArrayList<Integer>();
            for (var input : assembler.getInputs()) {
                inputs.add(choices(input.getIngredient()));
                amounts.add(input.getAmount());
            }
            var fluid = assembler.getFluid();
            if (fluid != null && !fluid.isEmpty()) {
                var choices = new TreeSet<String>();
                for (var stack : SizedIngredientExtensions.getStacks(fluid.getIngredient()))
                    choices.add("fluid/" + BuiltInRegistries.FLUID.getKey(stack.getFluid()));
                inputs.add(choices);
                amounts.add(fluid.getAmount());
            }
            quantities.put(path, amounts);
            assemblerEnergy.put(path, assembler.energy);
            require(path, "extendedae:crystal_assembler");
            require(path, "source/ae_power");
            output = assembler.output.create();
        } else if (recipe instanceof appeng.recipes.quartzcutting.QuartzCuttingRecipe quartz) {
            quartz.ingredients().forEach(ingredient -> inputs.add(choices(ingredient)));
            if (inputs.size() > 4) require(path, "minecraft:crafting_table");
            for (int i = 0; i < inputs.size(); i++) {
                if (inputs.get(i).stream().anyMatch(key -> key.endsWith("_cutting_knife"))) tools.put(path, List.of(i));
            }
            output = quartz.result().create();
        } else if (recipe instanceof dev.shadowsoffire.apothic_enchanting.table.infusion.InfusionRecipe infusion) {
            inputs.add(choices(infusion.getInput()));
            require(path, "minecraft:enchanting_table");
            require(path, "source/infusion");
            output = infusion.getOutput().create();
        } else if (recipe instanceof vectorwing.farmersdelight.common.crafting.CuttingBoardRecipe cutting) {
            cutting.getIngredients().forEach(ingredient -> inputs.add(choices(ingredient)));
            tools.put(path, List.of(inputs.size()));
            inputs.add(choices(cutting.getTool()));
            require(path, "farmersdelight:cutting_board");
            var results = new TreeMap<String, Integer>();
            for (var result : cutting.getRollableResults()) {
                if (result.chance() < 1) continue;
                var stack = result.stack().create();
                if (!item(stack).isEmpty()) results.merge(item(stack), stack.getCount(), Integer::sum);
            }
            if (results.isEmpty()) return;
            recipes.add(new Edge(path, inputs, results.keySet()));
            coproducts.put(path, results);
            return;
        } else if (recipe instanceof org.exodusstudio.stellaris.common.data.recipes.RocketStationRecipe rocket) {
            rocket.recipeItems().forEach(ingredient -> inputs.add(choices(ingredient)));
            require(path, "stellaris:engineering_station");
            output = rocket.output().create();
        } else if (recipe instanceof InscriberRecipe inscriber) {
            inputs.add(choices(inscriber.getMiddleInput()));
            inscriber.getTopOptional().ifPresent(ingredient -> inputs.add(choices(ingredient)));
            inscriber.getBottomOptional().ifPresent(ingredient -> inputs.add(choices(ingredient)));
            if (inscriber.getProcessType() == InscriberProcessType.INSCRIBE)
                tools.put(path, java.util.stream.IntStream.range(1, inputs.size()).boxed().toList());
            require(path, "ae2:inscriber");
            require(path, "source/ae_power");
            output = inscriber.result().create();
        } else if (recipe instanceof ChargerRecipe charger) {
            inputs.add(choices(charger.ingredient()));
            require(path, "ae2:charger");
            stations.get(path).add(Set.of("ae2:crank", "source/ae_power"));
            output = charger.result().create();
        } else if (recipe instanceof TransformRecipe transform) {
            transform.ingredients().forEach(ingredient -> inputs.add(choices(ingredient)));
            var when = transform.circumstance();
            if (when.isExplosion()) require(path, "source/explosion");
            else if (when.isFluid()) {
                var fluids = new TreeSet<String>();
                for (var fluid : when.getFluidsForRendering())
                    fluids.add("fluid/" + BuiltInRegistries.FLUID.getKey(fluid));
                stations.computeIfAbsent(path, ignored -> new ArrayList<>()).add(fluids);
            } else return;
            output = transform.result().create();
        } else if (recipe instanceof com.hollingsworth.arsnouveau.common.crafting.recipes.EnchantingApparatusRecipe apparatus
                && apparatus.getClass() == com.hollingsworth.arsnouveau.common.crafting.recipes.EnchantingApparatusRecipe.class) {
            if (apparatus.reagent() == null || apparatus.result().isEmpty()) return;
            inputs.add(choices(apparatus.reagent()));
            apparatus.pedestalItems().forEach(i -> inputs.add(choices(i)));
            require(path, "ars_nouveau:enchanting_apparatus");
            require(path, "ars_nouveau:arcane_core");
            if (!apparatus.pedestalItems().isEmpty()) require(path, "ars_nouveau:arcane_pedestal");
            if (apparatus.sourceCost() > 0) {
                require(path, "ars_nouveau:source_jar");
                require(path, "ars_nouveau:agronomic_sourcelink");
            }
            output = apparatus.result();
        } else if (recipe instanceof com.hollingsworth.arsnouveau.common.crafting.recipes.ImbuementRecipe imbuement) {
            inputs.add(choices(imbuement.getInput()));
            require(path, "ars_nouveau:imbuement_chamber");
            if (!imbuement.getPedestalItems().isEmpty()) {
                require(path, "ars_nouveau:arcane_pedestal");
                var catalysts = new ArrayList<Integer>();
                for (var reagent : imbuement.getPedestalItems()) {
                    catalysts.add(inputs.size());
                    inputs.add(choices(reagent));
                }
                tools.put(path, catalysts);
            }
            // The chamber slowly accumulates Source while processing even without an external provider.
            output = imbuement.getOutput();
        } else if (ModList.get().isLoaded("botania") && recipe instanceof ElvenTradeRecipe trade) {
            if (trade.isReturnRecipe() || trade.getOutputs().size() != 1) return;
            trade.getIngredients().forEach(ingredient -> inputs.add(choices(ingredient)));
            require(path, "source/elven_trade");
            output = trade.getOutputs().getFirst();
        } else if (ModList.get().isLoaded("masterfulbotany") && recipe instanceof InfuserRecipe infuser) {
            infuser.getIngredients().forEach(ingredient -> inputs.add(choices(ingredient)));
            require(path, "masterfulbotany:mana_infuser");
            require(path, "botania:shimmerrock");
            require(path, "minecraft:gold_block");
            require(path, "botania:spark");
            require(path, "source/botania_mana");
            output = infuser.getResultItem();
        } else if (ModList.get().isLoaded("extrabotany") && recipe instanceof PedestalRecipe smash) {
            inputs.add(choices(smash.getInput()));
            inputs.add(choices(smash.getSmashTools()));
            tools.put(path, List.of(1));
            stations.computeIfAbsent(path, ignored -> new ArrayList<>())
                    .add(Set.of("extrabotany:pedestal_livingrock", "extrabotany:pedestal_calcite"));
            output = smash.getOutput();
        } else if (recipe instanceof PureDaisyRecipe daisy) {
            inputs.add(items(daisy.getInput().getDisplayedStacks().toArray(ItemStack[]::new)));
            require(path, "botania:pure_daisy");
            output = new ItemStack(daisy.getOutputState().getBlock());
        } else if (recipe instanceof BotaniaRecipe botania && (botania instanceof PetalApothecaryRecipe
                || botania instanceof ManaInfusionRecipe || botania instanceof RunicAltarRecipe
                || botania instanceof TerrestrialAgglomerationRecipe)) {
            output = botania.getResultItem(registries);
            if (output.isEmpty()) return;
            botania.getIngredients().forEach(ingredient -> inputs.add(choices(ingredient)));
            if (botania instanceof RecipeWithReagent reagent) inputs.add(choices(reagent.getReagent()));
            if (botania instanceof PetalApothecaryRecipe) {
                require(path, "botania:apothecary_default");
                require(path, "fluid/minecraft:water");
            } else {
                require(path, "source/botania_mana");
                if (botania instanceof RunicAltarRecipe) {
                    require(path, "botania:runic_altar");
                    require(path, "botania:twig_wand");
                } else if (botania instanceof TerrestrialAgglomerationRecipe) {
                    require(path, "botania:terra_plate");
                    require(path, "botania:livingrock");
                    require(path, "minecraft:lapis_block");
                    require(path, "botania:spark");
                } else if (botania instanceof ManaInfusionRecipe infusion && infusion.getRecipeCatalyst() != null) {
                    stations.computeIfAbsent(path, ignored -> new ArrayList<>())
                            .add(items(infusion.getRecipeCatalyst().getDisplayedStacks().toArray(ItemStack[]::new)));
                }
            }
        } else {
            omitted.merge(recipe.getClass().getName(), 1, Integer::sum);
            return;
        }
        if (item(output).isEmpty()) return;
        recipes.add(new Edge(path, inputs, Set.of(item(output))));
        yields.put(path, output.getCount());
    }

    private static boolean installed(GameTestHelper helper, ResourceKey<Level> dimension) {
        // GameTestServer instantiates only the three vanilla levels. Dedicated travel checks cover
        // the installed Stellaris destinations in the same profile.
        if (dimension.equals(AncientWorld.DIMENSION) || dimension.equals(ManaCondenserMachine.ALFHEIM) ||
                dimension.identifier().equals(Identifier.parse("world_of_silence:otherside"))) {
            var path = dimension.identifier().withPrefix("dimension/").withSuffix(".json");
            return helper.getLevel().getServer().getResourceManager().getResource(path).isPresent();
        }
        var body = SpaceBody.of(dimension);
        return helper.getLevel().getServer().getLevel(dimension) != null || body != null && body.installed();
    }

    private static ItemStack miningTool(GameTestHelper helper, BlockState state) {
        var tool = new ItemStack(Items.IRON_PICKAXE);
        if (!tool.isCorrectToolForDrops(state)) tool = new ItemStack(Items.DIAMOND_PICKAXE);
        helper.assertTrue(tool.isCorrectToolForDrops(state), "Cannot mine ore " + state);
        return tool;
    }

    // These hand-mined finds are absent from the ordinary vein palette and its machine targets.
    private record SpecialOre(String tool, String drop) {}

    private void specialOre(GameTestHelper helper, ResourceKey<Level> dimension, Block block) {
        if (!(block instanceof OreBlock ore)) throw new AssertionError("Missing special ore " + block);
        var level = helper.getLevel();
        var pos = helper.absolutePos(net.minecraft.core.BlockPos.ZERO);
        var tool = miningTool(helper, ore.defaultBlockState());
        var primary = MaterialLootTest.primaryDrop(level, pos, ore);
        var silk = new ItemStack(Items.DIAMOND_PICKAXE);
        silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
        var drops = Block.getDrops(ore.defaultBlockState(), level, pos, null, null, silk);
        helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(ore.asItem())), "Cannot silk touch " + ore);
        specialOres.computeIfAbsent(dimension.identifier().toString(), ignored -> new TreeMap<>())
                .put(item(new ItemStack(ore)), new SpecialOre(item(tool), BuiltInRegistries.ITEM.getKey(primary).toString()));
    }

    private void featureOres(GameTestHelper helper, ResourceKey<Level> dimension, String biomeId) {
        if (!installed(helper, dimension)) return;
        var biome = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getValue(Identifier.parse(biomeId));
        if (biome == null) return;
        for (var step : biome.getGenerationSettings().features()) {
            for (var placed : step) {
                if (!(placed.value().feature().value().config() instanceof DepositConfig deposit)) continue;
                // DepositConfig.band and sample both place the stone ore, even in deepslate or lava.
                var materials = new ArrayList<>(deposit.core());
                for (var part : deposit.fringe()) {
                    if (part.weight() > 0) materials.add(part.block());
                }
                for (var material : materials) {
                    var block = GTMaterialBlocks.MATERIAL_BLOCKS.get(TagPrefix.ore.value(), material);
                    specialOre(helper, dimension, Objects.requireNonNull(block, "Missing stone ore for " + material).get());
                }
            }
        }
    }

    private record Scan(Set<String> samples, long bytes, Map<String, Long> first, Map<String, Long> repeat) {}

    private static void scan(Map<String, Scan> scans, DataScanningManager.Sample sample) {
        var reward = sample.reward();
        if (reward.values().isEmpty()) return;
        var scan = scans.computeIfAbsent(sample.group(), ignored -> {
            var first = new TreeMap<String, Long>();
            var repeat = new TreeMap<String, Long>();
            reward.values().forEach((key, amount) -> first.put(key.getSerializedName(), amount));
            reward.repeated().values().forEach((key, amount) -> repeat.put(key.getSerializedName(), amount));
            return new Scan(new TreeSet<>(), reward.bytes(), first, repeat);
        });
        scan.samples.add(sample.key().startsWith("item/") ? sample.key().substring(5) : sample.key());
    }

    private static void research() {
        var scans = new TreeMap<String, Scan>();
        var crystals = new TreeMap<String, Long>();
        for (var item : BuiltInRegistries.ITEM) {
            var stack = item.getDefaultInstance();
            if (stack.isEmpty()) continue;
            long bytes = DataCrystal.capacity(stack);
            if (bytes > 0) crystals.put(item(stack), bytes);
            else scan(scans, DataScanningManager.sample(item));
        }
        for (var fluid : BuiltInRegistries.FLUID) {
            var state = fluid.defaultFluidState();
            if (!state.isEmpty() && state.isSource()) scan(scans, DataScanningManager.sample(fluid));
        }
        writeReport("supply-scans.json", Map.of("crystals", crystals, "scans", scans));
    }

    void write(GameTestHelper helper) {
        research();
        var level = helper.getLevel();
        var fluids = new TreeMap<String, Set<String>>();
        var ores = new TreeMap<String, Map<String, Set<String>>>();
        var nativeOreDrops = new TreeMap<String, Map<String, Set<String>>>();
        for (var entry : level.registryAccess().lookupOrThrow(GTRegistries.Keys.BEDROCK_FLUID).listElements().toList()) {
            var deposit = entry.value();
            if (deposit.getWeight() <= 0 || deposit.getMinimumYield() <= 0) continue;
            for (var dimension : deposit.dimensionFilter) {
                if (!installed(helper, dimension)) continue;
                fluids.computeIfAbsent(dimension.identifier().toString(), ignored -> new TreeSet<>())
                        .add("fluid/" + BuiltInRegistries.FLUID.getKey(deposit.getStoredFluid()));
            }
        }
        featureOres(helper, AncientWorld.DIMENSION, "gtoceum_core:ancient_world_biome");
        featureOres(helper, SpaceBody.SATURN_RING.surface(), "stellaris_far_orbits:saturn_ring_biome");
        featureOres(helper, SpaceBody.SOLAR_SURFACE.surface(), "stellaris_far_orbits:solar_surface_tartarite_biome");
        var pockets = new HashMap<Identifier, List<Material>>();
        for (var material : GTRegistries.MATERIALS) {
            for (var site : MineralCatalog.pockets(material)) {
                var id = Identifier.fromNamespaceAndPath(Mineralogy.ID, site.vein());
                pockets.computeIfAbsent(id, ignored -> new ArrayList<>()).add(material);
            }
        }
        for (var entry : level.registryAccess().lookupOrThrow(GTRegistries.Keys.ORE_VEIN).listElements().toList()) {
            var vein = entry.value();
            if (vein.weight() <= 0 || vein.density() <= 0 || vein.veinGenerator() == null) continue;
            for (var dimension : vein.dimensionFilter()) {
                if (!installed(helper, dimension)) continue;
                for (var material : pockets.getOrDefault(entry.getKey().identifier(), List.of())) {
                    OreGenerationProvider.get().oreBlocks(vein, material)
                            .forEach(block -> specialOre(helper, dimension, block));
                }
                // Native blocks and host-specific GT ores can share one deposit in the Otherside.
                if (vein.layer() instanceof NativeLayer) {
                    var byTool = nativeOreDrops.computeIfAbsent(dimension.identifier().toString(), ignored -> new TreeMap<>());
                    for (var part : vein.veinGenerator().getAllEntries()) {
                        var state = part.vein().left().orElse(null);
                        if (state == null) continue;
                        var tool = miningTool(helper, state);
                        var drops = Block.getDrops(state, level, helper.absolutePos(net.minecraft.core.BlockPos.ZERO),
                                null, null, tool);
                        var result = byTool.computeIfAbsent(item(tool), ignored -> new TreeSet<>());
                        for (var drop : drops) if (!drop.isEmpty()) result.add(item(drop));
                    }
                }
                var blocks = ores.computeIfAbsent(dimension.identifier().toString(), ignored -> new TreeMap<>());
                var targets = vein.veinGenerator().getAllEntries().stream().filter(part -> part.chance() > 0)
                        .flatMap(part -> part.map(state -> java.util.stream.Stream.of(state.getBlock()),
                                material -> OreGenerationProvider.get().oreBlocks(vein, material))).distinct().toList();
                for (var block : targets) {
                    if (block == Blocks.AIR) continue;
                    var id = item(new ItemStack(block));
                    if (id.isEmpty() || blocks.containsKey(id)) continue;
                    if (block instanceof OreBlock ore) {
                        var primary = MaterialLootTest.primaryDrop(level, helper.absolutePos(net.minecraft.core.BlockPos.ZERO), ore);
                        blocks.put(id, Set.of(BuiltInRegistries.ITEM.getKey(primary).toString()));
                    } else if (id.equals("gregtech_mineralogy:cheese_block")) {
                        // The dike's material ore follows the normal GT drop path above. Its storage block drops itself.
                        var drops = Block.getDrops(block.defaultBlockState(), level,
                                helper.absolutePos(net.minecraft.core.BlockPos.ZERO), null, null,
                                new ItemStack(Items.DIAMOND_PICKAXE));
                        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(block.asItem()) &&
                                drops.getFirst().getCount() == 1, "Missing lunar cheese storage block drop");
                        blocks.put(id, Set.of(id));
                    }
                }
            }
        }
        var bodies = new TreeMap<String, Integer>();
        for (var body : SpaceBody.values()) if (body.installed()) {
            bodies.put(body.surface().identifier().toString(), body.tier());
            if (body.orbit() != null) bodies.put(body.orbit().identifier().toString(), body.tier());
        }
        var drives = new TreeMap<Integer, Map<String, Object>>();
        if (net.neoforged.fml.ModList.get().isLoaded("stellaris")) {
            for (int tier = 1; tier <= 8; tier++) {
                drives.put(tier, Map.of("fuel", "fluid/" + BuiltInRegistries.FLUID.getKey(SpaceTravel.fuelFluid(tier)),
                        "launchCost", SpaceTravel.launchCost(tier)));
            }
        }
        var coils = new TreeMap<String, Integer>();
        com.gregtechceu.gtceu.api.GTCEuAPI.HEATING_COILS.forEach((type, block) ->
                coils.put(item(new ItemStack(block.get())), type.getCoilTemperature()));
        var reusable = new TreeSet<String>();
        for (var item : BuiltInRegistries.ITEM) {
            if (!(item instanceof com.gregtechceu.gtceu.api.item.IGTTool)) continue;
            var stack = item.getDefaultInstance();
            if (item.getCraftingRemainder(stack) != null) reusable.add(item(stack));
        }
        writeReport("supply-costs.json", Map.of("quantities", quantities, "coproducts", coproducts,
                "furnaceTicks", furnaceTicks, "assemblerEnergy", assemblerEnergy, "temperatures", temperatures,
                "coils", coils, "handTools", reusable, "drives", drives, "records", records, "selectors", selectors));
        var registry = BuiltInRegistries.ITEM.keySet().stream().map(Identifier::toString).sorted().toList();
        boolean villagerCapturing = net.neoforged.fml.ModList.get().isLoaded("apothic_spawners") &&
                !BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(net.minecraft.world.entity.EntityType.VILLAGER).is(net.minecraft.tags.TagKey.create(
                        net.minecraft.core.registries.Registries.ENTITY_TYPE,
                        Identifier.parse("apothic_spawners:blacklisted_from_spawners"))) &&
                net.minecraft.world.item.SpawnEggItem.byId(net.minecraft.world.entity.EntityType.VILLAGER).isPresent();
        writeReport("supply-survival.json", Map.ofEntries(Map.entry("villagerCapturing", villagerCapturing),
                Map.entry("recipes", recipes.stream().sorted(Comparator.comparing(Edge::path)).toList()),
                Map.entry("requirements", requirements), Map.entry("craftingYields", yields), Map.entry("stations", stations),
                Map.entry("tools", tools), Map.entry("omitted", omitted), Map.entry("ores", ores), Map.entry("fluids", fluids),
                Map.entry("nativeOreDrops", nativeOreDrops), Map.entry("specialOres", specialOres),
                Map.entry("steelReactorJobs", steelReactorJobs),
                Map.entry("electrochemistry", ElectrodeReport.collect(helper)),
                Map.entry("bodies", bodies), Map.entry("items", registry)));
    }
}
