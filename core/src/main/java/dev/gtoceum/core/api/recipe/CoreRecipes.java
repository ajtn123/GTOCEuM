// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.recipe;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import com.gregtechceu.gtceu.utils.TagUtil;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.conditions.ICondition;
import org.jetbrains.annotations.Nullable;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.research.ResearchTemplate;
import dev.gtoceum.core.common.data.GTORecipeTypes;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Where the recipes ported from GTOCore go. GTOCore's recipe loaders called {@code save()} with no output, because
 * GTOLib collected the recipes itself. GregTech Modern 8 hands each addon a {@link RecipeOutput} instead, so the
 * ported loaders save to {@link #output()}, which holds that output while {@link #add} runs them.
 */
public final class CoreRecipes {
    /** The AE2 fork reads this property before the cell's grid node is created. */
    public static ItemStack craftedEnergyCell() {
        var stack = new ItemStack(appeng.core.definitions.AEBlocks.CREATIVE_ENERGY_CELL.block());
        stack.set(net.minecraft.core.component.DataComponents.BLOCK_STATE,
                new net.minecraft.world.item.component.BlockItemStateProperties(java.util.Map.of("gto_crafted", "true")));
        stack.set(net.minecraft.core.component.DataComponents.ITEM_NAME,
                net.minecraft.network.chat.Component.translatable("gtoceum_core.crafted_energy_cell"));
        return stack;
    }


    /** The magic mods' IDs, for shared recipe helpers that take one. */
    public static final String BOTANIA = "botania", ARS_NOUVEAU = "ars_nouveau";

    private static final Pattern INVALID = Pattern.compile("[^a-z0-9/._-]");

    /** The IDs of the recipes saved by the latest {@link #add}. */
    private static final Set<Identifier> SAVED = new HashSet<>();
    private static final List<GTRecipe> FUELS = new ArrayList<>();

    /** Source generator recipes collected during this reload, before the fuel cell loader runs. */
    public static List<GTRecipe> fuels() {
        return List.copyOf(FUELS);
    }

    private static @Nullable RecipeOutput output;

    private CoreRecipes() {}

    public static @Nullable Item optionalItem(String id) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(null);
    }

    /** Whether every named mod is installed. The loaders for optional mods' items run only when it is. */
    public static boolean hasMods(String... ids) {
        return Arrays.stream(ids).allMatch(net.neoforged.fml.ModList.get()::isLoaded);
    }

    /** Another mod's item, for a loader that {@link #hasMods} guards. */
    public static Item modItem(String id) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id))
                .orElseThrow(() -> new IllegalStateException("Missing item " + id));
    }

    /** A shared recipe helper's ingredient: an item, an item stack or an item tag. */
    @SuppressWarnings("unchecked")
    public static Ingredient ingredient(Object value) {
        return switch (value) {
            case TagKey<?> tag -> TagUtil.ingredient((TagKey<Item>) tag);
            case ItemStack stack -> Ingredient.of(stack.getItem());
            case ItemLike item -> Ingredient.of(item);
            default -> throw new IllegalArgumentException("Not an ingredient: " + value);
        };
    }

    public static String modPath(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath();
    }

    public static @Nullable Item soulShelf() {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse("apothic_enchanting:soul_touched_sculkshelf")).orElse(null);
    }

    public static @Nullable Item echoGrass() {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse("world_of_silence:echo_grass")).orElse(null);
    }

    public static @Nullable Item blazeQuartz() {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse("botania:quartz_blaze")).orElse(null);
    }

    /** Runs the loaders with GregTech's recipe output. */
    public static void add(RecipeOutput recipeOutput, Runnable loaders) {
        SAVED.clear();
        output = new RecipeOutput() {

            @Override
            public Advancement.Builder advancement() {
                return recipeOutput.advancement();
            }

            @Override
            public void includeRootAdvancement() {
                recipeOutput.includeRootAdvancement();
            }

            @Override
            public void accept(ResourceKey<Recipe<?>> id, Recipe<?> recipe, @Nullable AdvancementHolder advancement,
                               ICondition... conditions) {
                SAVED.add(id.identifier());
                if (recipe instanceof GTRecipe gt) {
                    ResearchTemplate.register(gt);
                    if (gt.recipeType == GTORecipeTypes.COMBUSTION_GENERATOR_FUELS.get() ||
                            gt.recipeType == GTORecipeTypes.GAS_TURBINE_FUELS.get() ||
                            gt.recipeType == GTORecipeTypes.ROCKET_ENGINE_FUELS.get()) FUELS.add(gt);
                }
                recipeOutput.accept(id, recipe, advancement, conditions);
            }
        };
        try {
            loaders.run();
            // The native one-ingredient leaf recipe would shadow the sapling branch in GregTech's lookup.
            if (wasAdded("extractor/rubber_sapling")) {
                GTORecipeTypes.EXTRACTOR_RECIPES.recipeBuilder(id("raw_rubber_from_leaves"))
                        .circuitMeta(2).duration(300).EUt(2)
                        .inputItems(com.gregtechceu.gtceu.common.data.GTBlocks.RUBBER_LEAVES.asStack(16))
                        .outputItems(com.gregtechceu.gtceu.api.data.tag.TagPrefix.dust,
                                com.gregtechceu.gtceu.common.data.GTMaterials.RawRubber)
                        .save(output());
            }
        } finally {
            FUELS.clear();
            output = null;
        }
        GtoceumCore.LOGGER.info("Added {} recipes ported from GTOCore", SAVED.size());
    }

    /**
     * GregTech's recipes that ported recipes replace. GTOCore's recipes shared GregTech's namespace, so one with the
     * same type and name as a GregTech recipe replaced it. The port's recipes are under the core's namespace, so the
     * GregTech recipes with their paths are removed instead.
     */
    public static void removeReplaced(Consumer<Identifier> removal) {
        for (Identifier id : SAVED) {
            // MetaTileEntityLoader emits tiered machine patterns directly under gtceu. Keep their own IDs.
            if (!id.getNamespace().equals(GtoceumCore.ID)) continue;
            String path = id.getPath();
            removal.accept(GTCEu.id(path));
            if (path.startsWith("wiremill/") && path.endsWith("_superconductor_base")) {
                String name = path.substring("wiremill/".length(), path.length() - "_superconductor_base".length());
                removeDirectWires(removal, name);
            }
        }
        // Different native names for the same operation. Only remove them when the replacement loaded.
        replace(removal, "blasting/hot_iron_ingot", "smelting/wrought_iron_ingot");
        replace(removal, "macerator/wheat_seeds", "macerator/macerate_wheat");
        replace(removal, "macerator/treated_wood_dust", "macerator/macerate_treated_wood_planks");
        replace(removal, "compressor/netherite_block", "compressor/compress_netherite_to_block");
        replace(removal, "alloy_smelter/netherite_ingot", "alloy_smelter/alloy_smelt_netherite_to_ingot");
        // GTO's raw tube has the same grid as Modern's finished tube. It must be sealed at a pump.
        replace(removal, "shaped/raw_vacuum_tube", "shaped/vacuum_tube");
        replace(removal, "extractor/tin", "extractor/extract_tin_dust");
        replace(removal, "assembly_line/active_transformer", "assembler/active_transformer");
        // The UHV pair otherwise has a second path using native research instead of Energy I/O IX.
        replace(removal, "assembly_line/uhv_energy_input_hatch", "assembly_line/energy_hatch_uhv");
        replace(removal, "assembly_line/uhv_energy_output_hatch", "assembly_line/dynamo_hatch_uhv");
        // GTO retains the oxygen route for standard rocket fuel. The other mixture makes the advanced fuel.
        replace(removal, "mixer/rocket_fuel_h8n4c2o4", "mixer/rocket_fuel_from_dinitrogen_tetroxide");
        // The ported tower separates two solutions. The old third distillery cut reuses circuit one.
        replace(removal, "distillation_tower/naquadria_waste_separation",
                "distillery/naquadria_waste_separation_to_sulfuric_acid");
        for (String boiler : List.of("large_boiler/", "steam_boiler/")) {
            replace(removal, boiler + "lava", boiler + "minecraft_lava");
            replace(removal, boiler + "oil_heavy", boiler + "gtceu_heavy_oil");
            for (String fuel : List.of("creosote", "biomass", "oil", "sulfuric_heavy_fuel", "heavy_fuel", "fish_oil"))
                replace(removal, boiler + fuel, boiler + "gtceu_" + fuel);
        }
    }

    private static void removeDirectWires(Consumer<Identifier> removal, String material) {
        // Keep native production if the finishing recipe is absent, e.g. without Botania.
        String finishing = switch (material) {
            case "pulsating_alloy" -> "mana_pool/pulsating";
            case "conductive_alloy" -> "mana_pool/conductivee";
            case "energetic_alloy" -> "mana_pool/energeticalloy";
            case "vibrant_alloy" -> "mana_pool/vibrantalloy";
            case "end_steel" -> "mana_pool/endsteel";
            case "mercury_barium_calcium_cuprate" -> "assembler/mercury_barium_calciumcuprate";
            default -> "assembler/" + material;
        };
        if (!wasAdded(finishing) && !wasAdded("assembly_line/" + material + "_single_wire")) return;
        removal.accept(GTCEu.id("shaped/" + material + "_wire_single"));
        removal.accept(GTCEu.id("extruder/extrude_" + material + "_wire"));
        // Bundles can be split back to singles. Leave fine wire and all rebundling intact.
        for (String suffix : List.of("", "_2", "_4", "_8", "_16"))
            removal.accept(GTCEu.id("wiremill/mill_" + material + "_wire" + suffix));
    }

    private static void replace(Consumer<Identifier> removal, String replacement, String original) {
        if (wasAdded(replacement)) removal.accept(GTCEu.id(original));
    }

    public static boolean wasAdded(String path) {
        return SAVED.contains(GtoceumCore.id(path));
    }

    /** The recipe output of the run in progress. */
    public static RecipeOutput output() {
        if (output == null) {
            throw new IllegalStateException("GTOCEuM Core's recipes are saved only while GregTech adds recipes");
        }
        return output;
    }

    /**
     * A recipe ID under the core's namespace; {@link #removeReplaced} removes the GregTech recipes it replaces. Parts
     * after the first are appended with underscores, as GregTech's {@code recipeBuilder(String, Object...)} does.
     * GTOLib accepted names in upper case, so names are lower-cased, and other characters an ID cannot hold become
     * underscores.
     */
    public static Identifier id(Object first, Object... rest) {
        Identifier id = Identifier.fromNamespaceAndPath(GtoceumCore.ID, part(first));
        if (rest.length == 0) {
            return id;
        }
        return id.withSuffix(Arrays.stream(rest).map(CoreRecipes::part).map(p -> "_" + p).reduce("", String::concat));
    }

    /**
     * The item of a crafting component value. GTOCore's components held items, where GregTech Modern 8's hold item
     * stacks.
     */
    public static Item item(Object value) {
        return switch (value) {
            case ItemStack stack -> stack.getItem();
            case ItemLike item -> item.asItem();
            default -> throw new IllegalArgumentException("Not an item: " + value);
        };
    }

    private static String part(Object part) {
        if (part instanceof Supplier<?> supplier && !(part instanceof ItemLike)) {
            part = supplier.get();
        }
        String name = switch (part) {
            case String string -> string.toLowerCase(Locale.ROOT);
            case Identifier identifier -> identifier.getPath();
            case Material material -> material.getName();
            case ItemLike item -> BuiltInRegistries.ITEM.getKey(item.asItem()).getPath();
            default -> FormattingUtil.toLowerCaseUnderscore(part.toString());
        };
        return INVALID.matcher(name).replaceAll("_");
    }
}
