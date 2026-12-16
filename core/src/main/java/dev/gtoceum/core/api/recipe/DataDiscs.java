// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.recipe;

import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/** A component pattern, a solid element and a fluid sample are distinct programs. */
public final class DataDiscs {
    private DataDiscs() {}

    public static ItemStack component(ItemStack stack) {
        return program("component", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getHoverName());
    }

    public static ItemStack element(ItemStack stack) {
        if (stack.isEmpty()) throw new IllegalArgumentException("Missing element dust");
        return program("element", "item/" + BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.getHoverName());
    }

    public static ItemStack element(FluidStack fluid) {
        if (fluid.isEmpty()) throw new IllegalArgumentException("Missing element fluid");
        return program("element", "fluid/" + BuiltInRegistries.FLUID.getKey(fluid.getFluid()), fluid.getHoverName());
    }

    private static ItemStack program(String kind, String id, Component name) {
        var disc = GTOItems.DATA_DISC.asStack();
        CustomData.update(DataComponents.CUSTOM_DATA, disc, tag -> tag.putString(kind, id));
        disc.set(DataComponents.LORE, new ItemLore(List.of(name)));
        return disc;
    }
}
