// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.recipe;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

/** Encode intermediate products without relying on the unavailable GTOLib component. */
public final class MultiStepItemHelper {
    private static final String STEP = "gtoceum_core:step";
    private static final String TOTAL = "gtoceum_core:steps";

    private MultiStepItemHelper() {}

    public static ItemStack toMultiStepItem(ItemStack source, int step, int total) {
        if (source.isEmpty() || step < 1 || step > total || total > Byte.MAX_VALUE)
            throw new IllegalArgumentException("Invalid processing step");
        var stack = source.copy();
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        // Recipe JSON round trips small numbers as byte tags. NBT equality distinguishes them from ints.
        data.putByte(STEP, (byte) step);
        data.putByte(TOTAL, (byte) total);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        var name = source.getItem().getDefaultInstance().getHoverName().copy();
        stack.set(DataComponents.ITEM_NAME, name.append(
                Component.translatable("gtceu.universal.padded_parentheses", step + "/" + total)));
        return stack;
    }

    public static ItemStack locateStep(ItemStack source, int step) {
        var data = source.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return toMultiStepItem(source, step, data.getIntOr(TOTAL, 0));
    }

    public static Ingredient exact(ItemStack stack) {
        // Match the stage marker independently of the display name and other cosmetic components.
        return DataComponentIngredient.of(DataComponents.CUSTOM_DATA,
                java.util.Objects.requireNonNull(stack.get(DataComponents.CUSTOM_DATA)), stack.getItem());
    }
}
