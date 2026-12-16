// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/data/recipe/generated/GTOOreRecipeHandler.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Share the eight processing routes between ore and raw inputs using Modern recipe chances.
package dev.gtoceum.core.common.recipe;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.OreProperty;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.data.material.GTOMaterialFlags;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.config.GTORules;
import net.minecraft.world.item.ItemStack;

import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;
import static dev.gtoceum.core.common.data.GTORecipeTypes.INTEGRATED_ORE_PROCESSOR;

public final class IntegratedOreRecipes {
    private IntegratedOreRecipes() {}

    public static void register() {
        for (var material : GTRegistries.MATERIALS) {
            var property = material.getProperty(PropertyKey.ORE);
            if (property == null || ChemicalHelper.get(crushed, material).isEmpty()) continue;
            routes(material, property, false);
            routes(material, property, true);
        }
    }

    private static Material product(Material material) {
        if (material == GTMaterials.Naquadah.get()) return GTOMaterials.NaquadahOxideMixture.get();
        if (material == GTMaterials.Platinum.get()) return GTOMaterials.PlatinumMetal.get();
        if (material == GTMaterials.Palladium.get()) return GTOMaterials.PalladiumMetal.get();
        return material;
    }

    private static void chance(GTRecipeBuilder builder, ItemStack stack, int chance) {
        if (!stack.isEmpty()) builder.chancedOutput(stack, chance);
    }

    private static void routes(Material mat, OreProperty prop, boolean raw) {
        var prefix = raw ? rawOre : ore;
        if (!mat.shouldGenerateRecipesFor(prefix)) return;
        var tags = prefix.get().getItemTags(mat);
        if (tags.isEmpty()) return;
        int factor = GTORules.ORE_TIER.isExpert() ? 4 : 6;
        int n = Math.max(1, factor * prop.getOreMultiplier() / (raw ? 2 : 1));
        int base = (int) Math.max(raw ? 6 : 8, Math.sqrt(mat.getMass()) * 2 * factor / (raw ? 3 : 1));
        var first = prop.getOreByProduct(0, mat);
        var second = prop.getOreByProduct(1, mat);
        var bonus = ChemicalHelper.get(gem, first);
        if (bonus.isEmpty() || mat.hasFlag(GTOMaterialFlags.DISABLE_GEM_RECIPES)) bonus = ChemicalHelper.get(dust, first);
        var wash = prop.getWashedIn();
        var separated = prop.getSeparatedInto();
        for (int mode = 1; mode <= 8; mode++) {
            boolean chemical = mode >= 5 && mode <= 7;
            int route = chemical ? mode - 3 : mode;
            if (chemical && wash.first() == null) continue;
            if (route == 2 && ChemicalHelper.get(crushedRefined, mat).isEmpty()) continue;
            if (route == 4 && (!mat.hasProperty(PropertyKey.GEM) || mat.hasFlag(GTOMaterialFlags.NO_ORE_SIFTING)
                    || ChemicalHelper.get(gem, mat).isEmpty())) continue;
            if (route == 8 && (separated == null || separated.size() == 0)) continue;
            var builder = INTEGRATED_ORE_PROCESSOR.recipeBuilder(CoreRecipes.id(
                    (raw ? "raw_processor_" : "processor_") + mode + "_" + mat.getName()))
                    .circuitMeta(mode).inputItems(tags.getFirst()).EUt(30);
            chance(builder, bonus, raw ? 1000 : 1400);
            if (!raw) chance(builder, ChemicalHelper.get(dust, GTMaterials.Stone, n), 6700);
            if (route != 4) builder.outputItems(dust, product(mat), n);
            if (chemical) {
                builder.inputFluids(wash.first().getFluid(wash.rightInt() * n));
                chance(builder, ChemicalHelper.get(dust, prop.getOreByProduct(3, mat), n * prop.getByProductMultiplier()), 7000);
                chance(builder, ChemicalHelper.get(dust, GTMaterials.Stone, n), 4000);
            } else if (route != 1) {
                builder.inputFluids(GTMaterials.DistilledWater.getFluid(100 * n)).outputItems(dust, GTMaterials.Stone, n);
                chance(builder, ChemicalHelper.get(dust, first, n), 3333);
            }
            switch (route) {
                case 1 -> {
                    if (!raw) chance(builder, ChemicalHelper.get(dust, first, n * prop.getByProductMultiplier()), 1400);
                    chance(builder, ChemicalHelper.get(dust, first, n), 1111);
                }
                case 2 -> {
                    chance(builder, ChemicalHelper.get(dust, second, n), 3333);
                    chance(builder, ChemicalHelper.get(dust, prop.getOreByProduct(2, mat), n), 1400);
                }
                case 3 -> {
                    chance(builder, ChemicalHelper.get(dust, second, n), 1400);
                    chance(builder, ChemicalHelper.get(dust, second, n), 1111);
                }
                case 4 -> {
                    boolean high = mat.hasFlag(MaterialFlags.HIGH_SIFTER_OUTPUT);
                    chance(builder, ChemicalHelper.get(gemExquisite, mat, n), high ? 500 : 300);
                    chance(builder, ChemicalHelper.get(gemFlawless, mat, n), high ? 1500 : 1000);
                    chance(builder, ChemicalHelper.get(gem, mat, n), high ? 5000 : 3500);
                    chance(builder, ChemicalHelper.get(dust, second, n), 1111);
                }
                case 8 -> {
                    chance(builder, ChemicalHelper.get(dust, second, n), 1400);
                    var last = separated.get(separated.size() - 1).value();
                    boolean metal = last.getBlastTemperature() == 0 && last.hasProperty(PropertyKey.INGOT);
                    chance(builder, ChemicalHelper.get(dust, separated.get(0), n), 1000);
                    chance(builder, ChemicalHelper.get(metal ? nugget : dust, last, metal ? 2 * n : n), metal ? 2000 : 500);
                }
            }
            int step = switch (route) {
                case 1 -> base + (int) (4 * mat.getMass());
                case 3 -> base + 216;
                case 4 -> 426;
                default -> base + 400;
            };
            builder.duration(base + n * step).save(CoreRecipes.output());
        }
    }
}
