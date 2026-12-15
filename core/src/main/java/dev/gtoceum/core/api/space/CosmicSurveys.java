// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/data/recipe/classified/CosmosSimulation.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Read active Modern deposits on every reload, use exact scanner records and avoid shift overflow.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.api.recipe.DimensionRecords;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.machine.multiblock.noenergy.HarmonyMachine;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

public final class CosmicSurveys {
    private CosmicSurveys() {}

    public static void recipes(RegistryAccess.Frozen registries) {
        survey(registries, Level.OVERWORLD, 1);
        // The Moon unlocks the End. Stable Stellaris has no Mars at this stage.
        survey(registries, Level.END, 3);
        for (var body : SpaceBody.values()) {
            if (body == SpaceBody.EARTH || !body.installed()) continue;
            // Overworld starts the sequence. Barnarda C unlocks the final charge simulation.
            survey(registries, body.surface(), body.tier() + 1);
        }
    }

    private static void survey(RegistryAccess.Frozen registries, ResourceKey<Level> world, int tier) {
        var ores = new TreeMap<Material, Integer>(Comparator.comparing(Material::getResourceLocation));
        registries.lookupOrThrow(GTRegistries.Keys.ORE_VEIN).listElements().forEach(holder -> {
            var vein = holder.value();
            if (!vein.dimensionFilter().contains(world)) return;
            for (var entry : vein.veinGenerator().getAllEntries()) {
                entry.vein().right().ifPresent(material -> ores.merge(material, entry.chance(), Math::max));
            }
        });
        if (world.equals(SpaceBody.SOLAR_SURFACE.surface())) ores.put(GTOMaterials.Tartarite.get(), 1);
        var dusts = new TreeMap<Item, Integer>(Comparator.comparing(BuiltInRegistries.ITEM::getKey));
        ores.forEach((material, weight) -> {
            var property = material.getProperty(PropertyKey.ORE);
            if (property == null || weight <= 0) return;
            var products = new HashMap<Material, Integer>();
            products.put(material, weight);
            for (int i = 0; i < 4; i++) {
                products.merge(property.getOreByProduct(i, material),
                        property.getByProductMultiplier() * weight / (i + 3), Integer::sum);
            }
            var elements = new HashMap<Material, Integer>();
            products.forEach((product, amount) -> {
                var parts = product.getMaterialComponents();
                if (parts.isEmpty()) elements.merge(product, amount, Integer::sum);
                for (var part : parts) elements.merge(part.material(),
                        (int) ((double) parts.size() / part.amount() * amount), Integer::sum);
            });
            elements.forEach((element, amount) -> {
                var dust = ChemicalHelper.get(TagPrefix.dust, element);
                if (!dust.isEmpty() && amount > 0) dusts.merge(dust.getItem(), yieldFor(amount, 20),
                        (a, b) -> (int) (a + b / 1.5));
            });
        });
        if (dusts.isEmpty()) return;
        var fluids = new TreeMap<Fluid, Integer>(Comparator.comparing(BuiltInRegistries.FLUID::getKey));
        registries.lookupOrThrow(GTRegistries.Keys.BEDROCK_FLUID).listElements().forEach(holder -> {
            var deposit = holder.value();
            if (deposit.dimensionFilter.contains(world) && deposit.getWeight() > 0 && deposit.getMaximumYield() > 0)
                fluids.merge(deposit.getStoredFluid(), yieldFor((long) deposit.getMaximumYield() * deposit.getWeight(), 16),
                        Math::addExact);
        });
        var builder = GTORecipeTypes.COSMOS_SIMULATION_RECIPES.recipeBuilder(CoreRecipes.id(world.identifier().getPath()))
                .addData(GTORecipeDataKeys.TIER, tier)
                .notConsumable(DataComponentIngredient.of(true, DimensionRecords.stack(world)))
                .inputFluids(GTOMaterials.CosmicElement, 1_024_000)
                .inputFluids(GTMaterials.Hydrogen, HarmonyMachine.GAS)
                .inputFluids(GTMaterials.Helium, HarmonyMachine.GAS);
        if (tier > 2) builder.outputFluids(GTOMaterials.RawStarMatter.getFluid(FluidStorageKeys.PLASMA, tier << 16));
        if (tier > 5) builder.outputFluids(GTOMaterials.SpaceTime.getFluid(tier << 4));
        dusts.forEach(builder::outputItems);
        fluids.forEach((fluid, amount) -> builder.outputFluids(new FluidStack(fluid, amount)));
        builder.duration((int) Math.sqrt((long) tier * dusts.size() << 16)).save(CoreRecipes.output());
    }

    private static int yieldFor(long amount, int shift) {
        return Math.toIntExact((long) Math.sqrt(Math.scalb((double) amount, shift)) << 8);
    }
}
