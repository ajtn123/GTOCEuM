// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/data/recipe/generated/GTODisposableToolHandler.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern material and tool registries. Skip unavailable tools and empty batches.
package dev.gtoceum.core.common.recipe;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.item.tool.GTToolType;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterialItems;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

import java.util.List;

import static dev.gtoceum.core.common.data.GTOItems.*;

final class DisposableTools {
    private DisposableTools() {}

    private record Tool(GTToolType type, Item mold, Item output, int wear) {}

    static void register() {
        var tools = List.of(
                new Tool(GTToolType.FILE, DISPOSABLE_FILE_MOLD.get(), DISPOSABLE_FILE.get(), 4),
                new Tool(GTToolType.WRENCH, DISPOSABLE_WRENCH_MOLD.get(), DISPOSABLE_WRENCH.get(), 8),
                new Tool(GTToolType.CROWBAR, DISPOSABLE_CROWBAR_MOLD.get(), DISPOSABLE_CROWBAR.get(), 3),
                new Tool(GTToolType.WIRE_CUTTER, DISPOSABLE_WIRE_CUTTER_MOLD.get(), DISPOSABLE_WIRE_CUTTER.get(), 9),
                new Tool(GTToolType.HARD_HAMMER, DISPOSABLE_HAMMER_MOLD.get(), DISPOSABLE_HAMMER.get(), 6),
                new Tool(GTToolType.SOFT_MALLET, DISPOSABLE_MALLET_MOLD.get(), DISPOSABLE_MALLET.get(), 6),
                new Tool(GTToolType.SCREWDRIVER, DISPOSABLE_SCREWDRIVER_MOLD.get(), DISPOSABLE_SCREWDRIVER.get(), 4),
                new Tool(GTToolType.SAW, DISPOSABLE_SAW_MOLD.get(), DISPOSABLE_SAW.get(), 4));
        for (var material : GTRegistries.MATERIALS) {
            if (!material.hasFluid() || !material.hasProperty(PropertyKey.TOOL)) continue;
            int durability = material.getProperty(PropertyKey.TOOL).getDurability();
            for (var tool : tools) {
                if (durability < tool.wear || GTMaterialItems.TOOL_ITEMS.get(material, tool.type) == null) continue;
                var name = material.getName() + "_to_" + BuiltInRegistries.ITEM.getKey(tool.output).getPath();
                GTORecipeTypes.THREE_DIMENSIONAL_PRINTER_RECIPES.recipeBuilder(CoreRecipes.id(name))
                        .notConsumable(tool.mold).inputFluids(material.getFluid(GTValues.L / 2))
                        .outputItems(tool.output, durability / tool.wear)
                        .duration((int) Math.max(1, material.getMass())).EUt(GTValues.VA[GTValues.ULV])
                        .save(CoreRecipes.output());
            }
        }
    }
}
