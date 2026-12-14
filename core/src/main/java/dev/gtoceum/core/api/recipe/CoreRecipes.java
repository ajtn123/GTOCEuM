// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.recipe;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
            removal.accept(GTCEu.id(id.getPath()));
        }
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
