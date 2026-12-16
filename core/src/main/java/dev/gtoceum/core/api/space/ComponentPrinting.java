// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/data/recipe/generated/GTOPartsRecipeHandler.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Modern bender, welder and scanner recipes. Bind reusable discs to exact component IDs.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import dev.gtoceum.core.api.data.material.GTOMaterialFlags;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

import java.util.List;

import static dev.gtoceum.core.api.data.tag.GTOTagPrefix.*;

final class ComponentPrinting {
    private ComponentPrinting() {}

    static ItemStack program(ItemStack sample) {
        var disc = GTOItems.DATA_DISC.asStack();
        var id = BuiltInRegistries.ITEM.getKey(sample.getItem());
        CustomData.update(DataComponents.CUSTOM_DATA, disc, tag -> tag.putString("component", id.toString()));
        disc.set(DataComponents.LORE, new ItemLore(List.of(sample.getHoverName())));
        return disc;
    }

    static void recipes() {
        var shapes = List.of(MOTOR_ENCLOSURE, PUMP_BARREL, PISTON_HOUSING, EMITTER_BASES, SENSOR_CASING,
                FIELD_GENERATOR_CASING);
        for (var material : GTRegistries.MATERIALS) {
            var curved = ChemicalHelper.get(CURVED_PLATE.get(), material);
            var plate = ChemicalHelper.get(TagPrefix.plate, material);
            if (curved.isEmpty() || plate.isEmpty()) continue;
            int mass = (int) Math.max(1, material.getMass());
            // Modern uses circuit 1 for foil and 2 for dense forms. Keep normal foil recipes available.
            GTORecipeTypes.BENDER_RECIPES.recipeBuilder(CoreRecipes.id(material.getName() + "_curved_plate"))
                    .inputItems(plate).circuitMeta(3).outputItems(curved).duration(mass).EUt(16).save(CoreRecipes.output());
            if (!material.hasFlag(GTOMaterialFlags.GENERATE_COMPONENT) || material.getFluid() == null) continue;
            for (var shape : shapes) {
                var prefix = shape.get();
                var output = ChemicalHelper.get(prefix, material);
                if (output.isEmpty()) continue;
                var name = material.getName() + "_" + prefix.name;
                var welder = GTORecipeTypes.LASER_WELDER_RECIPES.recipeBuilder(CoreRecipes.id(name))
                        .inputItems(curved.copyWithCount(shape == SENSOR_CASING || shape == FIELD_GENERATOR_CASING ? 4 : 2));
                if (shape == MOTOR_ENCLOSURE) welder.inputItems(TagPrefix.ring, material).circuitMeta(3);
                if (shape == PUMP_BARREL) welder.inputItems(TagPrefix.ring, material, 2).circuitMeta(4);
                if (shape == PISTON_HOUSING) welder.inputItems(plate).circuitMeta(5);
                if (shape == EMITTER_BASES) welder.inputItems(TagPrefix.rod, material, 2).inputItems(plate);
                if (shape == SENSOR_CASING) welder.inputItems(TagPrefix.rod, material).circuitMeta(6);
                if (shape == FIELD_GENERATOR_CASING) welder.inputItems(plate.copyWithCount(4)).circuitMeta(7);
                welder.outputItems(output).duration(mass).EUt(30).save(CoreRecipes.output());

                var disc = program(output);
                int voltage = GTValues.VA[material.getBlastTemperature() >= 2800 ? GTValues.LV : GTValues.ULV];
                GTORecipeTypes.SCANNER_RECIPES.recipeBuilder(CoreRecipes.id(name))
                        .inputItems(DataComponentIngredient.of(true, GTOItems.DATA_DISC.asStack()))
                        .inputItems(output).outputItems(disc).duration(mass).EUt(voltage * 16L).save(CoreRecipes.output());
                long amount = prefix.getMaterialAmount(material);
                GTORecipeTypes.THREE_DIMENSIONAL_PRINTER_RECIPES.recipeBuilder(CoreRecipes.id(name))
                        .notConsumable(disc).inputFluids(material.getFluid((int) (GTValues.L * amount / GTValues.M)))
                        .outputItems(output).duration((int) Math.max(1, material.getMass() * amount / GTValues.M))
                        .EUt(16).cleanroom(CleanroomType.CLEANROOM).save(CoreRecipes.output());
            }
        }
    }
}
