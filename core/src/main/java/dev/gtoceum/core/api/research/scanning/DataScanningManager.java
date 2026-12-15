// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/research/scanning/DataScanningManager.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: publish each reload atomically, resolve registry IDs lazily, and share material keys across forms.
package dev.gtoceum.core.api.research.scanning;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import dev.gtoceum.core.api.data.material.GTOMaterialFlags;
import dev.gtoceum.core.api.research.ResearchPoints;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.common.data.GTORecipeTypes;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class DataScanningManager {
    private static volatile Map<String, ResearchPoints> rewards = Map.of();
    private static volatile Set<String> assembled;
    private static final ThreadLocal<Map<String, ResearchPoints>> BUILDING = new ThreadLocal<>();

    private DataScanningManager() {}

    public static void reload(Runnable declarations) {
        var next = new HashMap<String, ResearchPoints>();
        BUILDING.set(next);
        try {
            declarations.run();
            rewards = Map.copyOf(next);
            assembled = null;
        } finally {
            BUILDING.remove();
        }
    }

    public static void registerDataScanning(String id, ResearchPoints points) {
        BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).ifPresent(item -> registerDataScanning(item, points));
    }

    public static void registerDataScanning(Item item, ResearchPoints points) {
        var entry = ChemicalHelper.getMaterialEntry(item);
        String key = entry == null ? itemKey(item) : materialKey(entry.material());
        BUILDING.get().put(key, points);
    }

    public static String itemKey(Item item) {
        return "item/" + BuiltInRegistries.ITEM.getKey(item);
    }

    public static String materialKey(Material material) {
        return "material/" + material.getResourceLocation();
    }

    public record Sample(String key, String group, ResearchPoints reward) {}

    /** GregTech finishes staging after declarations run. Index the accepted recipes on the first server scan. */
    private static ResearchPoints generated(String group, ResearchPoints base) {
        var outputs = assembled;
        if (outputs == null) {
            var keys = new HashSet<String>();
            for (var type : List.of(GTORecipeTypes.ASSEMBLER_RECIPES, GTORecipeTypes.CIRCUIT_ASSEMBLER_RECIPES,
                    GTORecipeTypes.ASSEMBLY_LINE_RECIPES, GTORecipeTypes.ASSEMBLER_MODULE_RECIPES)) {
                for (var category : type.get().getCategories()) {
                    for (var recipe : type.get().getRecipesInCategory(category)) {
                        for (var output : recipe.getOutputContents(ItemRecipeCapability.CAP)) {
                            var ingredient = ItemRecipeCapability.CAP.of(output.content());
                            for (var stack : SizedIngredientExtensions.getItems(ingredient)) {
                                if (stack.isEmpty()) continue;
                                var entry = ChemicalHelper.getMaterialEntry(stack.getItem());
                                keys.add(entry == null ? itemKey(stack.getItem()) : materialKey(entry.material()));
                            }
                        }
                    }
                }
            }
            assembled = outputs = Set.copyOf(keys);
        }
        return outputs.contains(group) ? base.plus(ResearchPoints.of(ResearchTag.ASSEMBLY, 4)) : base;
    }

    public static Sample sample(Item item) {
        var entry = ChemicalHelper.getMaterialEntry(item);
        if (entry != null) return material(itemKey(item), entry.material());
        String key = itemKey(item);
        var points = rewards.get(key);
        if (points == null) {
            boolean multi = GTRegistries.MACHINES.getOptional(BuiltInRegistries.ITEM.getKey(item))
                    .orElse(null) instanceof MultiblockMachineDefinition;
            points = generated(key, multi ? ResearchPoints.of(ResearchTag.MECHANICS, 1) : ResearchPoints.EMPTY);
        }
        return new Sample(key, key, points);
    }

    public static Sample sample(Fluid fluid) {
        String key = "fluid/" + BuiltInRegistries.FLUID.getKey(fluid);
        var material = ChemicalHelper.getMaterial(fluid);
        return material == null ? new Sample(key, key, ResearchPoints.EMPTY) : material(key, material);
    }

    private static Sample material(String key, Material material) {
        String group = materialKey(material);
        var points = rewards.get(group);
        if (points == null) {
            points = generated(group, ResearchPoints.of(ResearchTag.MATERIAL, 32));
            if (material.hasFlag(MaterialFlags.MAGICAL)) points = points.plus(ResearchPoints.of(ResearchTag.ALFHEIMY, 8));
            if (material.hasFlag(GTOMaterialFlags.GENERATE_CATALYST)) {
                points = points.plus(ResearchPoints.of(ResearchTag.CATALYSIS, 3));
            }
        }
        return new Sample(key, group, points);
    }
}
