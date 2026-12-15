// SPDX-License-Identifier: MIT
package dev.gtoceum.core.utils;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.Logger;

/**
 * Registry lookups by ID, named as GTOLib's, which GTOCore's code calls. GTOLib is not available, so these are written
 * from how GTOCore uses them. An ID that names nothing logs a warning and gives a barrier, air or an empty fluid.
 */
public final class RegistriesUtils {

    private static final Logger LOGGER = LogUtils.getLogger();

    private RegistriesUtils() {}

    public static Item getItem(String id) {
        Identifier key = RLUtils.parse(id);
        return BuiltInRegistries.ITEM.getOptional(key).orElseGet(() -> {
            LOGGER.warn("GTOCEuM Core names a missing item {}", key);
            return Items.BARRIER;
        });
    }

    /** The item {@code namespace:path}. */
    public static Item getItem(String namespace, String path) {
        return getItem(namespace + ":" + path);
    }

    public static ItemStack getItemStack(String id) {
        return getItemStack(id, 1);
    }

    public static ItemStack getItemStack(String id, int count) {
        return new ItemStack(getItem(id), count);
    }

    public static Block optionalBlock(String id, Block fallback) {
        return BuiltInRegistries.BLOCK.getOptional(RLUtils.parse(id)).orElse(fallback);
    }

    public static Block getBlock(String id) {
        Identifier key = RLUtils.parse(id);
        return BuiltInRegistries.BLOCK.getOptional(key).orElseGet(() -> {
            LOGGER.warn("GTOCEuM Core names a missing block {}", key);
            return Blocks.AIR;
        });
    }

    public static Fluid getFluid(String id) {
        Identifier key = RLUtils.parse(id);
        return BuiltInRegistries.FLUID.getOptional(key).orElseGet(() -> {
            LOGGER.warn("GTOCEuM Core names a missing fluid {}", key);
            return Fluids.EMPTY;
        });
    }

    public static FluidStack getFluidStack(String id, int amount) {
        Fluid fluid = getFluid(id);
        return fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, amount);
    }

    public static Identifier getIdLocation(ItemLike item) {
        return BuiltInRegistries.ITEM.getKey(item.asItem());
    }
}
