// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/data/recipe/ae2/GTOInfCells.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the dedicated ExtendedAE cell item and current GT dye materials for each resource.
package dev.gtoceum.core.ae;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import appeng.api.stacks.AEItemKey;
import com.glodblock.github.extendedae.common.items.ItemInfinityCell;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.utils.RegistriesUtils;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredRegister;

import static dev.gtoceum.core.common.data.GTORecipeTypes.ASSEMBLER_RECIPES;

public final class InfinityCells {
    private record Cell(Supplier<Item> item, Supplier<Item> resource) {}
    private static final Map<String, Cell> CELLS = new LinkedHashMap<>();

    private InfinityCells() {}

    static void register(DeferredRegister.Items items) {
        for (var color : DyeColor.values()) {
            String name = color.getName() + "_concrete";
            add(items, name, "minecraft:" + name);
        }
        if (ModList.get().isLoaded("factory_blocks") && ModList.get().isLoaded("easy_villagers"))
            add(items, "factory", "factory_blocks:factory");
    }

    private static void add(DeferredRegister.Items items, String name, String resource) {
        Supplier<Item> target = () -> RegistriesUtils.getItem(resource);
        var item = items.registerItem("infinity_" + name + "_cell", p ->
                new ItemInfinityCell(() -> AEItemKey.of(target.get()), p));
        CELLS.put(name, new Cell(item::get, target));
    }

    public static void forEach(java.util.function.BiConsumer<Item, Item> visitor) {
        // Client model registration precedes component binding, so no ItemStack or AEKey can be created yet.
        CELLS.values().forEach(entry -> visitor.accept(entry.item.get(), entry.resource.get()));
    }

    static void recipes() {
        var component = RegistriesUtils.getItem("gtoceum_core:cell_component_1m");
        for (var color : DyeColor.values()) {
            String name = color.getName() + "_concrete";
            ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("infinity_" + name + "_cell"))
                    .inputItems(component)
                    .inputItems(GTMachines.ROCK_CRUSHER[GTValues.EV].asItem(), 4)
                    .inputItems(GTMachines.MACERATOR[GTValues.EV].asItem(), 4)
                    .inputItems(GTItems.COVER_INFINITE_WATER.asItem(), 4)
                    .inputFluids(GTMaterials.DYE_MATERIALS.get(color).getFluid(64 * GTValues.L))
                    .outputItems(CELLS.get(name).item.get())
                    .duration(400).EUt(GTValues.VA[GTValues.EV]).save(CoreRecipes.output());
        }
        if (CELLS.containsKey("factory")) {
            ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("infinity_factory_cell"))
                    .inputItems(component)
                    .inputItems(GTMachines.ROCK_CRUSHER[GTValues.EV].asItem(), 4)
                    .inputItems(RegistriesUtils.getItem("easy_villagers:iron_farm"), 64)
                    .inputItems(RegistriesUtils.getItem("easy_villagers:villager"), 6)
                    .outputItems(CELLS.get("factory").item.get())
                    .duration(400).EUt(GTValues.VA[GTValues.EV]).save(CoreRecipes.output());
        }
    }
}
