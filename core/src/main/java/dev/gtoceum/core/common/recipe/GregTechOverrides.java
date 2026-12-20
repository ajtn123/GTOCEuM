// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/data/recipe/gtm/chemistry/ReactorRecipes.java
//          src/main/java/com/gtocore/data/recipe/gtm/SuperStorageAdditionalRecipe.java
//          src/main/java/com/gtocore/data/recipe/gtm/chemistry/BrewingRecipes.java
//          src/main/java/com/gtocore/data/recipe/gtm/chemistry/ChemicalBathRecipes.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use Modern builders, numbered water grades and empty storage components for the integrator.
package dev.gtoceum.core.common.recipe;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import dev.gtoceum.core.common.machine.multiblock.water.WaterPurificationPlantMachine;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import com.gregtechceu.gtceu.api.data.chemical.material.stack.MaterialEntry;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.machines.MultiBlockG;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import dev.gtoceum.core.api.recipe.CoreRecipes;

public final class GregTechOverrides {
    private GregTechOverrides() {}

    public static void register() {
        ExplorationCoins.recipes();
        TradeRecipes.register();
        GTRecipeTypes.CHEMICAL_BATH_RECIPES.recipeBuilder(CoreRecipes.id("vanilla_glow_ink_sac"))
                .inputItems(Items.INK_SAC).inputFluids(GTMaterials.Glowstone, 144)
                .outputItems(Items.GLOW_INK_SAC).duration(300).EUt(GTValues.VA[GTValues.ULV])
                .save(CoreRecipes.output());
        // The reference uses zero-based array indices. The circuit is always the requested lower grade.
        for (int from = 2; from <= 8; from++) {
            for (int to = 1; to < from; to++) {
                GTRecipeTypes.BREWING_RECIPES.recipeBuilder(CoreRecipes.id("water_" + from + "_to_" + to))
                        .inputFluids(new FluidStack(WaterPurificationPlantMachine.grade(from), 1000))
                        .outputFluids(new FluidStack(WaterPurificationPlantMachine.grade(to), 1000))
                        .circuitMeta(to).duration(20).cleanroom(CleanroomType.CLEANROOM)
                        .save(CoreRecipes.output());
            }
        }
        var plate = new MaterialEntry(TagPrefix.plate, GTMaterials.WroughtIron);
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreRecipes.id("ulv_super_tank"),
                GTMachines.SUPER_TANK[GTValues.ULV].asStack(), "ABA", "BCB", "ADA",
                'A', CustomTags.ULV_CIRCUITS, 'B', plate, 'C', GTOBlocks.HERMETIC_CASING_ULV.asItem(),
                'D', GTOItems.ULV_ELECTRIC_PUMP.asItem());
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreRecipes.id("ulv_super_chest"),
                GTMachines.SUPER_CHEST[GTValues.ULV].asStack(), "ABA", "BCB", "ABA",
                'A', CustomTags.ULV_CIRCUITS, 'B', plate,
                'C', DataComponentIngredient.of(true, GTMachines.BRONZE_CRATE.asStack()));
        // Do not accept filled containers in the shaped recipe.
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreRecipes.id("drawer_storage"),
                MultiBlockG.DRAWER_STORAGE.asStack(), "PDP", "DCD", "PDP",
                'P', new MaterialEntry(TagPrefix.plateDouble, GTMaterials.Steel),
                'D', DataComponentIngredient.of(true, GTMachines.SUPER_CHEST[GTValues.ULV].asStack()),
                'C', DataComponentIngredient.of(true, GTMachines.BRONZE_CRATE.asStack()));
        // A fluid-only recipe would shadow longer inputs in the large reactor lookup.
        GTRecipeTypes.CHEMICAL_RECIPES.recipeBuilder(CoreRecipes.id("acetic_acid_from_methanol"))
                .circuitMeta(5)
                .inputFluids(GTMaterials.CarbonMonoxide, 1000)
                .inputFluids(GTMaterials.Methanol, 1000)
                .outputFluids(GTMaterials.AceticAcid.getFluid(1000))
                .duration(300).EUt(GTValues.VA[GTValues.LV]).save(CoreRecipes.output());
    }
}
