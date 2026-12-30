// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/data/recipe/generated/GenerateDisassembly.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Derive from active recipes after removals. Reject ambiguous, decorated and chance outputs.
// Cap scanner upgrades at the hardware also used in the hand craft.
package dev.gtoceum.core.common.recipe;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.item.MetaMachineItem;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.FlowingFluid;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;

import static dev.gtoceum.core.common.data.GTORecipeTypes.*;

public final class Disassembly {
    private Disassembly() {}

    private static final List<String> EXCLUDED = List.of("_frame", "_fence", "_electric_motor", "_electric_pump",
            "_conveyor_module", "_electric_piston", "_robot_arm", "_field_generator", "_emitter", "_sensor",
            "smd_", "_lamp", "_integrated_control_core", "ae2:blank_pattern", "gtoceum_core:carbon_nanites",
            "gtmthings:virtual_item_provider", "gtoceum_core:me_wildcard_pattern_buffer_v2",
            "enriched_naquadah_trinium_europium_duranide_single_wire",
            "ruthenium_trinium_americium_neutronate_single_wire");

    public static int register(List<RecipeHolder<?>> recipes, Consumer<RecipeHolder<?>> sink) {
        var candidates = new LinkedHashMap<Item, List<GTRecipe>>();
        for (var holder : recipes) {
            if (!(holder.value() instanceof GTRecipe job)) continue;
            var type = job.getType();
            if (type != ASSEMBLER_RECIPES.get() && type != ASSEMBLY_LINE_RECIPES.get() &&
                    type != LASER_WELDER_RECIPES.get() && type != CIRCUIT_ASSEMBLY_LINE_RECIPES.get()) continue;
            var products = job.getOutputContents(ItemRecipeCapability.CAP);
            if (products.isEmpty()) continue;
            for (var entry : products) {
                var product = ItemRecipeCapability.CAP.of(entry.content());
                for (var stack : SizedIngredientExtensions.getItems(product)) {
                    var item = stack.getItem();
                    if (stack.isEmpty() || item == Items.BARRIER ||
                            type == LASER_WELDER_RECIPES.get() && !(item instanceof MetaMachineItem)) continue;
                    candidates.computeIfAbsent(item, ignored -> new ArrayList<>()).add(job);
                }
            }
        }
        int emitted = 0;
        for (var entry : candidates.entrySet()) {
            var item = entry.getKey();
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (EXCLUDED.stream().anyMatch(id.toString()::contains)) continue;
            var jobs = entry.getValue();
            // Circuit line copies are secondary to an ordinary manufacturing recipe, independent of reload order.
            if (jobs.size() > 1) jobs.removeIf(job -> job.getType() == CIRCUIT_ASSEMBLY_LINE_RECIPES.get());
            if (jobs.size() != 1) continue;
            var reverse = reverse(item, jobs.getFirst());
            if (reverse == null) continue;
            sink.accept(new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, reverse.id), reverse));
            emitted++;
        }
        return emitted;
    }

    private static boolean guaranteed(Content entry) {
        return entry.chance() > 0 && entry.chance() == entry.maxChance();
    }

    private static GTRecipe reverse(Item item, GTRecipe job) {
        long energy = job.getInputEUt().getTotalEU();
        var products = job.getOutputContents(ItemRecipeCapability.CAP);
        if (energy <= 0 || job.duration <= 0 || products.size() != 1 || !guaranteed(products.getFirst()) ||
                !job.getOutputContents(FluidRecipeCapability.CAP).isEmpty()) return null;
        var product = ItemRecipeCapability.CAP.of(products.getFirst().content());
        var result = SizedIngredientExtensions.getItems(product);
        if (result.length != 1 || !ItemStack.isSameItemSameComponents(result[0], new ItemStack(item))) return null;
        var parts = new ArrayList<ItemStack>();
        var fluids = new ArrayList<FluidStack>();
        for (var entry : job.getInputContents(ItemRecipeCapability.CAP)) {
            if (!guaranteed(entry)) continue;
            var input = ItemRecipeCapability.CAP.of(entry.content());
            var ingredient = input.ingredient();
            if (ingredient.isCustom()) continue;
            var values = ingredient.getValues();
            var tag = values.unwrapKey().orElse(null);
            if (tag != null) {
                for (int tier = 0; tier < CustomTags.CIRCUITS_ARRAY.length; tier++) {
                    if (tag.equals(CustomTags.CIRCUITS_ARRAY[tier]))
                        parts.add(GTOItems.UNIVERSAL_CIRCUIT[tier].asStack(input.count()));
                }
            } else if (values.size() == 1) {
                var part = values.get(0).value();
                if (part == item || part == Items.AIR || part == Items.BARRIER) return null;
                parts.add(new ItemStack(part, input.count()));
            }
        }
        for (var entry : job.getInputContents(FluidRecipeCapability.CAP)) {
            if (!guaranteed(entry)) continue;
            var input = FluidRecipeCapability.CAP.of(entry.content());
            var choices = SizedIngredientExtensions.getFluids(input);
            // Common fluid tags often include the source and flowing form of the same fluid.
            var recovered = FluidStack.EMPTY;
            for (var choice : choices) {
                var fluid = choice.getFluid() instanceof FlowingFluid flow ? flow.getSource() : choice.getFluid();
                var still = new FluidStack(fluid, choice.getAmount(), choice.getComponentsPatch());
                if (!recovered.isEmpty() && !FluidStack.isSameFluidSameComponents(recovered, still)) {
                    recovered = FluidStack.EMPTY;
                    break;
                }
                recovered = still;
            }
            if (!recovered.isEmpty()) fluids.add(recovered);
        }
        // The two scanner upgrades also have shaped recipes. Neither hand craft
        // spends another scanner, mainframes or solder. The UHV instruments match.
        // Tagged cable inputs follow the usual rule for non-circuit tags above.
        if (item == GTMachines.SCANNER[GTValues.UV].asItem()) {
            parts.removeIf(part -> !part.is(GTMachines.HULL[GTValues.UV].asItem()));
            fluids.clear();
        } else if (item == GTMachines.SCANNER[GTValues.UHV].asItem()) {
            parts.removeIf(part -> !part.is(GTMachines.HULL[GTValues.UHV].asItem()) &&
                    !part.is(GTItems.SENSOR_UHV.asItem()) && !part.is(GTItems.EMITTER_UHV.asItem()));
            fluids.clear();
        }
        if (parts.size() > 16 || fluids.size() > 4 || parts.isEmpty() && fluids.isEmpty()) return null;
        var id = BuiltInRegistries.ITEM.getKey(item);
        var builder = DISASSEMBLY_RECIPES.recipeBuilder(GtoceumCore.id(id.getNamespace() + "/" + id.getPath()))
                .inputItems(DataComponentIngredient.of(true, new ItemStack(item)), product.count())
                .duration(job.duration).EUt(energy);
        for (var part : parts) builder.outputItems(part);
        for (var fluid : fluids) builder.outputFluids(fluid);
        return builder.build();
    }
}
