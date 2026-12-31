// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.building;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.FuelValues;
import org.jspecify.annotations.Nullable;

/** Keep furnace behavior coupled to the ordinary slab without making these pieces slab recipe inputs. */
final class WoodenSlabItem extends BlockItem {
    private final Identifier horizontal;
    private final boolean quarter;

    WoodenSlabItem(Block block, Properties properties, Identifier horizontal, boolean quarter) {
        super(block, properties);
        this.horizontal = horizontal;
        this.quarter = quarter;
    }

    @Override
    public int getBurnTime(ItemStack stack, @Nullable RecipeType<?> recipeType, FuelValues fuelValues) {
        // Resolve after item registration. Query live fuel values so data pack reloads still take effect.
        var slab = new ItemStack(BuiltInRegistries.ITEM.getValue(horizontal));
        if (slab.isEmpty() || slab.is(ItemTags.NON_FLAMMABLE_WOOD) || stack.is(ItemTags.NON_FLAMMABLE_WOOD)) return 0;
        int ticks = slab.getBurnTime(recipeType, fuelValues);
        return quarter && ticks > 0 ? 100 : ticks;
    }
}
