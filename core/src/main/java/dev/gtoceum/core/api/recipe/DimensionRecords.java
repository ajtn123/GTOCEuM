// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.recipe;

import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.List;

public final class DimensionRecords {
    private DimensionRecords() {}

    public static ItemStack stack(ResourceKey<Level> dimension) {
        var stack = GTOItems.DIMENSION_DATA.asStack();
        var data = new CompoundTag();
        data.putString("dimension", dimension.identifier().toString());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.gtoceum_core.dimension_data")
                .append(" (" + dimension.identifier() + ")"));
        return stack;
    }

    /** Scan the local atmosphere in each vanilla world. */
    public static void recipes() {
        for (var key : List.of(Level.OVERWORLD, Level.NETHER, Level.END)) {
            var dust = key == Level.END ? GTMaterials.Endstone : key == Level.NETHER ? GTMaterials.Netherrack : GTMaterials.Stone;
            var air = key == Level.END ? GTMaterials.EnderAir : key == Level.NETHER ? GTMaterials.NetherAir : GTMaterials.Air;
            GTORecipeTypes.WORLD_DATA_SCANNER_RECIPES.recipeBuilder(CoreRecipes.id("local_" + key.identifier().getPath()))
                    .inputItems(GTItems.TOOL_DATA_STICK).inputItems(TagPrefix.dust, dust, 64)
                    .inputFluids(GTMaterials.PCBCoolant, 1000).inputFluids(air, 64000)
                    .outputItems(stack(key)).dimension(key).EUt(480).duration(4000).save(CoreRecipes.output());
        }
    }
}
