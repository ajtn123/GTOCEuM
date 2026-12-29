// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/** GregTech falls back to these parts for a voltage without its own, which made UEV to MAX machines nearly free. */
final class HighTierPartsTest {
    private static final Pattern TIER = Pattern.compile("(?<![a-z])(uev|uiv|uxv|opv|max)(?![a-z])");
    private static final Set<String> FALLBACKS = Set.of("minecraft:glass", "minecraft:blaze_rod", "minecraft:diamond",
            "gtceu:iron_plate", "gtceu:wood_plate", "gtceu:wood_frame", "gtceu:iron_rod", "gtceu:tin_rotor",
            "gtceu:gold_single_wire", "gtceu:tin_single_wire", "gtceu:copper_double_wire", "gtceu:copper_quadruple_wire",
            "gtceu:lead_quadruple_wire", "gtceu:lead_octal_wire", "gtceu:lead_hex_wire", "gtceu:lead_spring",
            "gtceu:red_alloy_single_cable", "gtceu:red_alloy_double_cable", "gtceu:red_alloy_quadruple_cable",
            "gtceu:red_alloy_octal_cable", "gtceu:red_alloy_hex_cable", "gtceu:small_red_alloy_spring",
            "gtceu:tin_spring", "gtceu:bronze_normal_fluid_pipe", "gtceu:bronze_large_fluid_pipe",
            "gtceu:titanium_nonuple_fluid_pipe", "gtceu:bronze_buzzsaw_blade", "gtceu:ulpic_chip",
            "gtceu:ulv_voltage_coil");

    private HighTierPartsTest() {}

    static void check(GameTestHelper h) {
        var recipes = h.getLevel().recipeAccess().recipeMap();
        int named = 0;
        var cheap = new TreeSet<String>();
        for (var holder : recipes.values()) {
            var id = holder.id().identifier();
            // The wireless receiver covers take a red alloy cable at every voltage, as in GTOCore.
            if (!TIER.matcher(id.getPath()).find() || id.getPath().contains("wireless_energy_receive_cover")) continue;
            named++;
            for (var input : inputs(holder.value())) {
                input.retainAll(FALLBACKS);
                if (!input.isEmpty()) cheap.add(id + " " + input);
            }
        }
        h.assertTrue(named > 1000, "Expected the recipes of UEV to MAX, found " + named);
        h.assertTrue(cheap.isEmpty(), cheap.size() + " UEV to MAX recipes take low-tier parts, such as " +
                cheap.stream().limit(5).toList());
        for (var part : List.of("shaped/uxv_machine_hull gregtech_chemistry:zylon_plate",
                "shaped/opv_cutter gtoceum_core:crystal_matrix_single_cable",
                "shaped/uev_chemical_reactor gtoceum_core:quantanium_rotor",
                "assembler/uhv_transformer gtoceum_core:mithril_single_cable",
                "assembler/uhv_power_transformer gtoceum_core:mithril_spring",
                "assembler/uiv_power_transformer gtoceum_core:small_amprosium_spring",
                "assembler/uxv_transformer gtoceum_core:crystal_matrix_single_cable",
                "assembler/opv_transformer gtoceum_core:cosmic_neutronium_single_cable")) {
            var names = part.split(" ");
            var key = ResourceKey.<Recipe<?>>create(Registries.RECIPE,
                    Identifier.fromNamespaceAndPath("gtceu", names[0]));
            var recipe = recipes.byKey(key);
            h.assertTrue(recipe != null, "Missing recipe " + key.identifier());
            h.assertTrue(inputs(recipe.value()).stream().anyMatch(i -> i.contains(names[1])),
                    names[0] + " must take " + names[1]);
        }
        h.succeed();
    }

    private static List<Set<String>> inputs(Recipe<?> recipe) {
        if (recipe instanceof GTRecipe job) return job.getInputContents(ItemRecipeCapability.CAP).stream()
                .map(input -> items(SizedIngredientExtensions.getItems(ItemRecipeCapability.CAP.of(input.content()))))
                .toList();
        if (recipe instanceof ShapedRecipe shaped) return shaped.getIngredients().stream().flatMap(java.util.Optional::stream)
                .map(input -> items(SizedIngredientExtensions.getItems(input))).toList();
        return List.of();
    }

    private static Set<String> items(net.minecraft.world.item.ItemStack[] stacks) {
        return new HashSet<>(SupplyAudit.items(stacks));
    }
}
