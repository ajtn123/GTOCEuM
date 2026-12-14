// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at c63ceb70:
// src/main/java/com/gtocore/api/research/STCDataItemHelper.java
// src/main/java/com/gtocore/data/techtree/BaseNodes.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use GregTech Modern research components and its recipe index for assembly line templates.
package dev.gtoceum.core.api.research;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ResearchData;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.item.GTDataComponents;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.utils.ResearchManager;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.recipe.condition.ResearchCondition;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = GtoceumCore.ID)
public final class ResearchTemplate {
    private static final Set<String> INDEXED = new HashSet<>();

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

    public static @Nullable ResearchNode node(GTRecipe recipe) {
        if (recipe.recipeType != GTRecipeTypes.ASSEMBLY_LINE_RECIPES.get() ||
                !recipe.id.getNamespace().equals(GtoceumCore.ID) || !recipe.id.getPath().startsWith("assembly_line/")) return null;
        for (var condition : recipe.conditions) {
            if (condition instanceof ResearchCondition gate) return gate.node();
        }
        return null;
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
        var type = GTRecipeTypes.ASSEMBLY_LINE_RECIPES.get();
        for (String id : INDEXED) {
            var entries = type.getDataStickEntry(id);
            if (entries != null) {
                for (var entry : List.copyOf(entries)) type.removeDataStickEntry(id, entry);
            }
        }
        INDEXED.clear();
    }

    // Modern rebuilds recipes during finalization. Its index compares by ID and can retain an earlier copy.
    private static void refresh(MinecraftServer server) {
        clear();
        if (!ConfigHolder.INSTANCE.machines.enableResearch) return;
        var type = GTRecipeTypes.ASSEMBLY_LINE_RECIPES.get();
        for (var holder : server.getRecipeManager().recipeMap().byType(type)) {
            var recipe = holder.value();
            if (node(recipe) == null) continue;
            String id = recipe.id.toString();
            type.removeDataStickEntry(id, recipe);
            type.addDataStickEntry(id, recipe);
            INDEXED.add(id);
        }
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
