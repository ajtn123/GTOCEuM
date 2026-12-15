// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/research/STCDataItemHelper.java
// src/main/java/com/gtocore/data/techtree/BaseNodes.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use GregTech Modern research components and its recipe index for assembly line templates.
package dev.gtoceum.core.api.research;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.ResearchData;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.item.GTDataComponents;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.utils.ResearchManager;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.recipe.condition.ResearchCondition;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeMap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

@EventBusSubscriber(modid = GtoceumCore.ID)
public final class ResearchTemplate {
    private static final Map<String, GTRecipeType> INDEXED = new HashMap<>();

    private ResearchTemplate() {}

    public static ItemStack carrier(ResearchNode node) {
        return switch (node.carrierTier()) {
            case 0 -> GTItems.TOOL_DATA_STICK.asStack();
            case 1 -> GTItems.TOOL_DATA_ORB.asStack();
            case 2 -> GTItems.TOOL_DATA_MODULE.asStack();
            case 3 -> GTOItems.NEURAL_MATRIX.asStack();
            case 4 -> GTOItems.ATOMIC_ARCHIVES.asStack();
            case 5 -> GTOItems.OBSIDIAN_MATRIX.asStack();
            case 6 -> GTOItems.CLOSED_TIMELIKE_CURVE_GUIDANCE_UNIT.asStack();
            case 7 -> GTOItems.MICROCOSM.asStack();
            default -> throw new IllegalArgumentException(node.getSerializedName());
        };
    }

    public static boolean requiresTemplate(GTRecipe recipe) {
        return ConfigHolder.INSTANCE.machines.enableResearch && node(recipe) != null;
    }

    public static @Nullable ResearchNode node(GTRecipe recipe) {
        if (!recipe.id.getNamespace().equals(GtoceumCore.ID)) return null;
        if (recipe.recipeType != GTRecipeTypes.ASSEMBLY_LINE_RECIPES.get() &&
                recipe.recipeType != GTORecipeTypes.SUPRACHRONAL_ASSEMBLY_LINE_RECIPES.get()) return null;
        if (!recipe.id.getPath().startsWith(recipe.recipeType.id.getPath() + "/")) return null;
        for (var condition : recipe.conditions) {
            if (condition instanceof ResearchCondition gate) return gate.node();
        }
        return null;
    }

    public static Stream<GTRecipe> templates(RecipeMap recipes) {
        return Stream.of(GTRecipeTypes.ASSEMBLY_LINE_RECIPES.get(), GTORecipeTypes.SUPRACHRONAL_ASSEMBLY_LINE_RECIPES.get())
                .flatMap(type -> recipes.byType(type).stream()).map(holder -> holder.value())
                .filter(recipe -> node(recipe) != null);
    }

    /** Preserve the original short names and qualify recipes from additional lines. */
    public static String exportName(GTRecipe recipe) {
        String path = recipe.id.getPath();
        return path.startsWith("assembly_line/") ? path.substring("assembly_line/".length()) : path;
    }

    /** GregTech tries both slot orders. Never let the reverse attempt overwrite a recorded template. */
    public static boolean canCopy(ItemStack target, ItemStack source) {
        var existing = target.get(GTDataComponents.RESEARCH_ITEM);
        if (existing != null && INDEXED.containsKey(existing.researchId())) return false;
        var data = source.get(GTDataComponents.RESEARCH_ITEM);
        if (data == null || !INDEXED.containsKey(data.researchId())) return true;
        if (existing != null || INDEXED.get(data.researchId()) != data.recipeType()) return false;
        var entries = data.recipeType().getDataStickEntry(data.researchId());
        if (entries == null || entries.size() != 1) return false;
        var node = node(entries.iterator().next());
        return node != null && target.is(carrier(node).getItem()) && source.is(target.getItem());
    }

    public static void register(GTRecipe recipe) {
        var node = node(recipe);
        if (node == null || !ConfigHolder.INSTANCE.machines.enableResearch) return;
        String id = recipe.id.toString();
        var data = new ResearchData();
        data.add(new ResearchData.ResearchEntry(id, carrier(node)));
        recipe.conditions.add(new com.gregtechceu.gtceu.common.recipe.condition.ResearchCondition(data));
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        refresh(event.getServer());
    }

    @SubscribeEvent
    public static void synced(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) refresh(event.getPlayerList().getServer());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        clear();
    }

    private static void clear() {
        INDEXED.forEach((id, type) -> {
            var entries = type.getDataStickEntry(id);
            if (entries != null) {
                for (var entry : List.copyOf(entries)) type.removeDataStickEntry(id, entry);
            }
        });
        INDEXED.clear();
    }

    // Modern rebuilds recipes during finalization. Its index compares by ID and can retain an earlier copy.
    private static void refresh(MinecraftServer server) {
        clear();
        if (!ConfigHolder.INSTANCE.machines.enableResearch) return;
        templates(server.getRecipeManager().recipeMap()).forEach(recipe -> {
            var type = recipe.recipeType;
            String id = recipe.id.toString();
            type.removeDataStickEntry(id, recipe);
            type.addDataStickEntry(id, recipe);
            INDEXED.put(id, type);
        });
    }

    /** Return one written copy. Only the caller consumes the input, after it has somewhere to put the result. */
    public static ItemStack write(ServerLevel level, UUID team, GTRecipe recipe, ItemStack input) {
        var node = node(recipe);
        if (node == null || !node.unlocked(TeamResearch.get(level), team) || !input.is(carrier(node).getItem()) ||
                input.has(GTDataComponents.RESEARCH_ITEM)) return ItemStack.EMPTY;
        var current = level.getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, recipe.id));
        if (current.isEmpty() || current.get().value() != recipe) return ItemStack.EMPTY;
        var result = input.copyWithCount(1);
        result.set(GTDataComponents.RESEARCH_ITEM, new ResearchManager.ResearchItem(recipe.id.toString(), recipe.recipeType));
        return result;
    }
}
