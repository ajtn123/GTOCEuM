// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.recipe;

import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.recipe.condition.DimensionCondition;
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

    public static net.minecraft.server.level.ServerLevel resolve(net.minecraft.server.level.ServerLevel level, ItemStack record) {
        if (!record.is(GTOItems.DIMENSION_DATA.get())) return null;
        var data = record.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        var id = net.minecraft.resources.Identifier.tryParse(data.copyTag().getStringOr("dimension", ""));
        if (id == null) return null;
        var key = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, id);
        return ItemStack.isSameItemSameComponents(record, stack(key)) ? level.getServer().getLevel(key) : null;
    }

    public static ItemStack stack(ResourceKey<Level> dimension) {
        var stack = GTOItems.DIMENSION_DATA.asStack();
        var data = new CompoundTag();
        data.putString("dimension", dimension.identifier().toString());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.gtoceum_core.dimension_data.of",
                DimensionCondition.getDimensionName(dimension)));
        return stack;
    }

    /** GregTech indexes inputs before it checks dimensions. Give each planet a stable selector. */
    public static void recipes() {
        for (var body : dev.gtoceum.core.api.space.SpaceBody.values()) {
            if (body == dev.gtoceum.core.api.space.SpaceBody.EARTH || !body.installed()) continue;
            var key = body.surface();
            GTORecipeTypes.WORLD_DATA_SCANNER_RECIPES.recipeBuilder(CoreRecipes.id("local_" + body.path()))
                    .circuitMeta(body.ordinal())
                    .inputItems(GTItems.TOOL_DATA_STICK).inputItems(TagPrefix.dust, GTMaterials.Stone, 64)
                    .inputFluids(GTMaterials.PCBCoolant, 1000).inputFluids(GTMaterials.Air, 64000)
                    .outputItems(stack(key)).dimension(key).EUt(480).duration(4000).save(CoreRecipes.output());
        }
        int circuit = 25;
        for (var location : List.of("masterfulbotany:alfheim", "world_of_silence:otherside", "gtoceum_core:pelara_mirror")) {
            var id = net.minecraft.resources.Identifier.parse(location);
            int selector = circuit++;
            if (!net.neoforged.fml.ModList.get().isLoaded(id.getNamespace())) continue;
            ResourceKey<Level> key = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, id);
            GTORecipeTypes.WORLD_DATA_SCANNER_RECIPES.recipeBuilder(CoreRecipes.id("local_" + id.getPath()))
                    .circuitMeta(selector)
                    .inputItems(GTItems.TOOL_DATA_STICK).inputItems(TagPrefix.dust, GTMaterials.Stone, 64)
                    .inputFluids(GTMaterials.PCBCoolant, 1000).inputFluids(GTMaterials.Air, 64000)
                    .outputItems(stack(key)).dimension(key).EUt(480).duration(4000).save(CoreRecipes.output());
        }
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
