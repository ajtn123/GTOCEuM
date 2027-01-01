// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.recipe;

import java.util.HashMap;
import java.util.Map;
import java.util.function.ObjIntConsumer;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeCapabilityHolder;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.GTUtil;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import org.jspecify.annotations.Nullable;

/**
 * Burns any furnace fuel in a recipe type. GregTech Modern's boilers read burn times the same way, so their solid fuels
 * are not recipes that a build hook could copy.
 */
public final class FurnaceFuels implements GTRecipeType.ICustomRecipeLogic {

    private record Fuel(Item item, int burnTime) {}

    private final GTRecipeTypeEntry type;
    private final ObjIntConsumer<GTRecipeBuilder> burn;
    private final Map<Fuel, GTRecipe> recipes = new HashMap<>();

    private FurnaceFuels(GTRecipeTypeEntry type, ObjIntConsumer<GTRecipeBuilder> burn) {
        this.type = type;
        this.burn = burn;
    }

    /** {@code burn} completes a recipe that consumes one item with the given burn time. */
    static void add(GTRecipeTypeEntry type, ObjIntConsumer<GTRecipeBuilder> burn) {
        type.get().getCustomRecipeLogicRunners().add(new FurnaceFuels(type, burn));
    }

    @Override
    public @Nullable GTRecipe createCustomRecipe(IRecipeCapabilityHolder holder) {
        for (var handler : holder.getCapabilitiesFlat(IO.IN, ItemRecipeCapability.CAP)) {
            for (Object content : handler.getContents()) {
                if (!(content instanceof ItemStack stack)) continue;
                var recipe = recipe(stack);
                if (recipe != null) return recipe;
            }
        }
        return null;
    }

    private @Nullable GTRecipe recipe(ItemStack stack) {
        // Upstream burns no buckets. Lava has its own fluid recipe.
        if (stack.isEmpty() || !FluidUtil.getFirstStackContained(stack).isEmpty()) return null;
        int burnTime = GTUtil.getItemBurnTime(stack);
        if (burnTime <= 0) return null;
        // A reload can change burn times, so they are part of the key.
        return recipes.computeIfAbsent(new Fuel(stack.getItem(), burnTime), fuel -> {
            var id = BuiltInRegistries.ITEM.getKey(fuel.item);
            var builder = type.get().recipeBuilder(GtoceumCore.id(id.toDebugFileName())).inputItems(fuel.item);
            burn.accept(builder, fuel.burnTime);
            var recipe = builder.build();
            // Recipe viewers take the slash as a recipe that no data file holds.
            recipe.id = recipe.id.withPrefix("/");
            return recipe;
        });
    }

    @Override
    public void buildRepresentativeRecipes() {
        for (var item : BuiltInRegistries.ITEM) {
            var recipe = recipe(item.getDefaultInstance());
            if (recipe != null) type.get().addToMainCategory(recipe);
        }
    }
}
