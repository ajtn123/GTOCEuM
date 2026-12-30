// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/data/recipe/generated/GTOPartsRecipeHandler.java
// Source: src/main/java/com/gtocore/data/recipe/generated/GTOWireRecipeHandler.java
// Source: src/main/java/com/gtocore/data/recipe/generated/GTOMaterialRecipeHandler.java
// Source: src/main/java/com/gtocore/data/recipe/gtm/misc/CircuitRecipes.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Resolve registered parts on reload. Reserve circuit 5 for bases before superconductor finishing.
// Lathe gem-less lens materials, as GTO does, since Modern only lathes gems.
// Declare unused rotor ions in the existing spent bath without adding a separate output.
package dev.gtoceum.core.common.recipe;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.item.behavior.CoatedTurbineRotorBehaviour;
import com.gregtechceu.gtceu.common.item.behavior.TurbineRotorBehaviour;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import dev.gtoceum.core.api.data.material.GTOMaterialFlags;
import dev.gtoceum.core.api.data.material.MaterialExtras;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import cc.aoii.chemistry.electrochemistry.ElectrolyteType;
import cc.aoii.chemistry.electrochemistry.HalfReaction;
import cc.aoii.chemistry.electrochemistry.IonAmount;
import cc.aoii.chemistry.electrochemistry.Ions;
import cc.aoii.chemistry.electrochemistry.PairedReaction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.data.recipe.processing.CompositeMaterialsProcessing;

import static dev.gtoceum.core.api.data.tag.GTOTagPrefix.*;
import static dev.gtoceum.core.common.data.GTORecipeTypes.*;

public final class MaterialParts {
    private MaterialParts() {}

    public static void register() {
        DisposableTools.register();
        initialMaterials();
        // The fuel cell canner emits fluid and the next machine takes dust. Match the native
        // extractor's 144 mB per dust so the return route cannot multiply material.
        VACUUM_RECIPES.recipeBuilder(CoreRecipes.id("hydrogen_saturated_nickel_tetracarbonyl_dust"))
                .inputFluids(GTOMaterials.HydrogenSaturatedNickelTetracarbonyl, 144)
                .outputItems(TagPrefix.dust, GTOMaterials.HydrogenSaturatedNickelTetracarbonyl)
                .duration(200).EUt(GTValues.VA[GTValues.ZPM]).save(CoreRecipes.output());
        CUTTER_RECIPES.recipeBuilder(CoreRecipes.id("cut_sic_boule"))
                .inputItems(GTOItems.SIC_WIDE_BANDGAP_SEMICONDUCTOR_SINGLE_CRYSTAL)
                .outputItems(GTOItems.SIC_WIDE_BANDGAP_SEMICONDUCTOR_WAFER, 64)
                .duration(1600).EUt(GTValues.VA[GTValues.EV]).cleanroom(CleanroomType.CLEANROOM)
                .save(CoreRecipes.output());
        CUTTER_RECIPES.recipeBuilder(CoreRecipes.id("cut_ge_boule"))
                .inputItems(GTOItems.GERMANIUM_DOPED_SINGLE_CRYSTAL_SILICON)
                .outputItems(GTOItems.GERMANIUM_DOPED_SILICON_WAFER, 64)
                .duration(1600).EUt(GTValues.VA[GTValues.EV]).cleanroom(CleanroomType.CLEANROOM)
                .save(CoreRecipes.output());
        CUTTER_RECIPES.recipeBuilder(CoreRecipes.id("cut_igbt"))
                .inputItems(GTOItems.IGBT_WAFER).outputItems(GTOItems.IGBT_CHIP, 6)
                .duration(900).EUt(GTValues.VA[GTValues.IV]).cleanroom(CleanroomType.CLEANROOM)
                .save(CoreRecipes.output());
        CUTTER_RECIPES.recipeBuilder(CoreRecipes.id("cut_fpga"))
                .inputItems(GTOItems.FPGA_WAFER).outputItems(GTOItems.FPGA_CHIP, 6)
                .duration(900).EUt(GTValues.VA[GTValues.IV]).cleanroom(CleanroomType.CLEANROOM)
                .save(CoreRecipes.output());
        rotorCoatings();
        for (var material : GTRegistries.MATERIALS) {
            String name = material.getName();
            if (material.hasFlag(GTOMaterialFlags.HAS_NANOSCALE_FORM)) {
                ULTRA_FINE_GRINDING_RECIPES.recipeBuilder(CoreRecipes.id("ultra_fine_grind_" + name))
                        .inputItems(TagPrefix.dust, material).outputItems(NANO, material)
                        .duration(100).EUt(GTValues.VA[GTValues.UIV]).save(CoreRecipes.output());
            }
            int mass = Math.max(1, (int) material.getMass());
            if (material.hasFlag(GTOMaterialFlags.GENERATE_CRYSTAL_SEED)) crystallization(material, mass);
            var curved = ChemicalHelper.get(CURVED_PLATE, material);
            if (!curved.isEmpty() && mass < 240 && material.getBlastTemperature() < 3600) {
                var plate = ChemicalHelper.get(TagPrefix.plate, material);
                if (!plate.isEmpty()) VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(),
                        CoreRecipes.id("curved_plate_" + name), curved, "hI", " h", 'I', plate);
            }
            var base = ChemicalHelper.get(SUPERCONDUCTOR_BASE, material, 2);
            if (!base.isEmpty()) {
                var prefix = material.hasProperty(PropertyKey.INGOT) ? TagPrefix.ingot :
                        material.hasProperty(PropertyKey.GEM) ? TagPrefix.gem : TagPrefix.dust;
                WIREMILL_RECIPES.recipeBuilder(CoreRecipes.id(name + "_superconductor_base"))
                        .inputItems(prefix, material).circuitMeta(5).outputItems(base).duration(mass)
                        .EUt(GTValues.VA[material.getBlastTemperature() >= 2800 ? GTValues.LV : GTValues.ULV])
                        .save(CoreRecipes.output());
            }
            var catalyst = ChemicalHelper.get(CATALYST, material);
            if (!catalyst.isEmpty()) ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id(name + "_catalyst"))
                    .inputItems(GTOItems.CATALYST_BASE).inputItems(TagPrefix.dust, material, 16)
                    .outputItems(catalyst).duration(mass * 4).EUt(120).cleanroom(CleanroomType.CLEANROOM)
                    .save(CoreRecipes.output());
            if (!material.hasProperty(PropertyKey.GEM)) lens(material);
            if (!ChemicalHelper.get(BRICK, material).isEmpty()) ceramic(material);
            if (material.hasFlag(GTOMaterialFlags.GENERATE_FIBER)) fiber(material, mass);
            if (material.hasFlag(GTOMaterialFlags.GENERATE_MXene)) mxene(material, mass);
        }
    }

    // The ordinary seed cutter needs an exquisite crystal before any seed can be made.
    private static void initialMaterials() {
        MIXER_RECIPES.recipeBuilder(CoreRecipes.id("beryllium_aluminium_alloy"))
                .inputItems(TagPrefix.dust, GTMaterials.Aluminium, 3)
                .inputItems(TagPrefix.dust, GTMaterials.Beryllium, 6)
                .outputItems(TagPrefix.dust, GTOMaterials.BerylliumAluminiumAlloy, 9)
                .circuitMeta(2).duration(180).EUt(GTValues.VA[GTValues.HV]).save(CoreRecipes.output());
        // Match the two outputs of the catalyst separation recipe. Never create net deuterium.
        CHEMICAL_RECIPES.recipeBuilder(CoreRecipes.id("hydrogen_deuterium_exchange"))
                .inputFluids(GTMaterials.Hydrogen, 1000).inputFluids(GTMaterials.Deuterium, 1000)
                .outputFluids(GTOMaterials.HydrogenDeuterium.getFluid(1000))
                .circuitMeta(2).duration(160).EUt(GTValues.VA[GTValues.EV]).save(CoreRecipes.output());
        CRYSTALLIZATION_RECIPES.recipeBuilder(CoreRecipes.id("semiconductor_diamond"))
                .inputItems(TagPrefix.gemExquisite, GTMaterials.Diamond)
                .inputItems(CRYSTAL_SEED, GTMaterials.Diamond)
                .inputFluids(GTMaterials.Hydrogen, 1000).inputFluids(GTMaterials.Helium, 1000)
                .outputItems(TagPrefix.gemExquisite, GTOMaterials.WideBandgapSemiconductorGradeDiamond)
                .blastFurnaceTemp(5200).duration(6000).EUt(GTValues.VA[GTValues.IV]).save(CoreRecipes.output());
        dope(GTMaterials.Boron.get(), GTOMaterials.BoronDopedDiamond.get());
        dope(GTMaterials.Phosphorus.get(), GTOMaterials.PhosphorusDopedDiamond.get());
        dope(GTMaterials.Silicon.get(), GTOMaterials.SiliconDopedDiamond.get());
    }

    private static void dope(Material dopant, Material product) {
        CRYSTALLIZATION_RECIPES.recipeBuilder(CoreRecipes.id(product.getName()))
                .inputItems(TagPrefix.gemExquisite, GTOMaterials.WideBandgapSemiconductorGradeDiamond)
                .inputItems(TagPrefix.dustTiny, dopant).inputFluids(GTMaterials.Helium, 1000)
                .outputItems(TagPrefix.gemExquisite, product)
                .blastFurnaceTemp(5200).duration(1200).EUt(GTValues.VA[GTValues.IV]).save(CoreRecipes.output());
    }

    private static void crystallization(Material material, int mass) {
        var gem = ChemicalHelper.get(TagPrefix.gemExquisite, material);
        var seeds = ChemicalHelper.get(CRYSTAL_SEED, material, 2);
        if (gem.isEmpty() || seeds.isEmpty()) return;
        AUTOCLAVE_RECIPES.recipeBuilder(CoreRecipes.id(material.getName() + "_seed"))
                .inputItems(gem).inputFluids(GTMaterials.DistilledWater, 800).outputItems(seeds)
                .duration(mass * 4).EUt(7).save(CoreRecipes.output());
        var grown = ChemicalHelper.get(ARTIFICIAL_GEM, material);
        if (grown.isEmpty()) return;
        CUTTER_RECIPES.recipeBuilder(CoreRecipes.id(material.getName() + "_gem"))
                .inputItems(grown).outputItems(gem).outputItems(seeds)
                .duration(mass * 2).EUt(16).save(CoreRecipes.output());
    }

    // Modern stores all plain rotors under one ID. Match the full undamaged input, including its material.
    private static void rotorCoatings() {
        var materials = GTRegistries.MATERIALS.stream()
                .filter(m -> m.hasProperty(PropertyKey.ROTOR) && m.hasProperty(PropertyKey.INGOT) &&
                        m.shouldGenerateRecipesFor(TagPrefix.turbineBlade) &&
                        !ChemicalHelper.get(TagPrefix.turbineBlade, m).isEmpty()).toList();
        for (var base : materials) {
            var plain = GTItems.TURBINE_ROTOR.asStack();
            TurbineRotorBehaviour.getBehaviour(plain).setPartMaterial(plain, base);
            for (var coat : materials) {
                if (coat == base) continue;
                var plates = ChemicalHelper.get(TagPrefix.plateDouble, coat, 5);
                if (plates.isEmpty()) continue;
                var coated = GTItems.COATED_TURBINE_ROTOR.asStack();
                TurbineRotorBehaviour.getBehaviour(coated).setPartMaterial(coated, base);
                CoatedTurbineRotorBehaviour.setCoatMaterial(coated, coat);
                boolean magic = coat.hasFlag(MaterialFlags.MAGICAL);
                var electrolyte = magic ? GTOMaterials.PhantomicElectrolyteBuffer : GTOMaterials.ChromicAcid;
                var waste = magic ? GTOMaterials.Aether : GTOMaterials.ChromicAcidWaste;
                ELECTROPLATING_RECIPES.recipeBuilder(CoreRecipes.id(
                                "electroplate_" + base.getName() + "_" + coat.getName() + "_turbine_rotor"))
                        .addData(HalfReaction.KEY, HalfReaction.encode(ElectrolyteType.WATER, new IonAmount(Ions.ANIMIUM, 2)))
                        .addData(PairedReaction.SPENT_ROTOR_BATH, BuiltInRegistries.FLUID.getKey(waste.getFluid()).toString())
                        .inputItems(DataComponentIngredient.of(true, plain)).inputItems(plates)
                        .inputFluids(GTMaterials.DistilledWater, 1000).inputFluids(electrolyte, 250)
                        .outputItems(coated).outputFluids(waste.getFluid(1000))
                        .duration((int) Math.max(1, coat.getMass() * 16 + base.getMass() * 8))
                        .EUt(480).save(CoreRecipes.output());
            }
        }
    }

    private static void fiber(Material material, int mass) {
        String name = material.getName();
        var fiber = ChemicalHelper.get(FIBER, material);
        var mesh = ChemicalHelper.get(FIBER_MESH, material);
        if (!material.hasFlag(GTOMaterialFlags.IS_CARBON_FIBER) && material.hasProperty(PropertyKey.DUST)) {
            int temp = CompositeMaterialsProcessing.getFiberExtrusionTemperature(material);
            if (temp == 0) temp = Math.max(800, material.getBlastTemperature());
            int amount = material == GTMaterials.BorosilicateGlass.get() || material == GTOMaterials.Kevlar.get() ? 8 : 1;
            FIBER_EXTRUSION_RECIPES.recipeBuilder(CoreRecipes.id("fiber_" + name + "_from_extrusion"))
                    .inputItems(TagPrefix.dust, material).outputItems(fiber.copyWithCount(amount))
                    .EUt(50 + mass * 2L).duration(200 + mass * 4).blastFurnaceTemp(temp).save(CoreRecipes.output());
            DRAWING_RECIPES.recipeBuilder(CoreRecipes.id("drawing_fiber_" + name))
                    .circuitMeta(4).inputItems(TagPrefix.dust, material, 256).outputItems(fiber.copyWithCount(amount * 256))
                    .addData(GTORecipeDataKeys.SPOOL, 5).duration((200 + mass * 4) * 512)
                    .EUt((50 + mass * 2L) * 16).blastFurnaceTemp(4300 + temp).save(CoreRecipes.output());
        }
        LOOM_RECIPES.recipeBuilder(CoreRecipes.id("fiber_mesh_" + name + "_from_fiber"))
                .inputItems(fiber.copyWithCount(2)).outputItems(mesh).circuitMeta(4)
                .EUt(30 + mass * 2L).duration(500 + mass * 4).save(CoreRecipes.output());
    }

    private static void mxene(Material material, int mass) {
        int temp = Math.max(3700 + 10 * mass, material.getBlastTemperature());
        CRYSTALLIZATION_RECIPES.recipeBuilder(CoreRecipes.id("mxene_precursor_" + material.getName()))
                .inputItems(TagPrefix.dust, material, 4).inputItems(TagPrefix.dustTiny, material, 16)
                .outputItems(ALUMINIUM_CONTAINED_MXENE_PRECURSOR, material)
                .inputFluids(temp >= 5000 ? GTMaterials.Gallium : GTMaterials.Aluminium, 288)
                .inputFluids(GTOMaterials.HighPressureArgon, 1000)
                .EUt(128).blastFurnaceTemp(temp).duration(2400).save(CoreRecipes.output());
        REACTION_FURNACE_RECIPES.recipeBuilder(CoreRecipes.id("mxene_etching_" + material.getName()))
                .inputItems(ALUMINIUM_CONTAINED_MXENE_PRECURSOR, material)
                .inputItems(TagPrefix.dust, GTOMaterials.SodiumFluoride, 8).outputItems(MXENE, material)
                .inputFluids(GTMaterials.HydrofluoricAcid, 13000).outputFluids(GTOMaterials.DiluteHydrofluoricAcid.getFluid(13000))
                .EUt(555).blastFurnaceTemp(temp - 2000).duration(20 * mass + 10).save(CoreRecipes.output());
    }

    // Modern lathes only gems into lenses. GTO also turns the plates of gem-less glasses into lenses.
    private static void lens(Material material) {
        var lens = ChemicalHelper.get(TagPrefix.lens, material);
        if (lens.isEmpty() || !material.shouldGenerateRecipesFor(TagPrefix.lens) ||
                ChemicalHelper.get(TagPrefix.plate, material).isEmpty()) return;
        var builder = LATHE_RECIPES.recipeBuilder(CoreRecipes.id("lathe_" + material.getName() + "_plate_to_lens"))
                .inputItems(TagPrefix.plate, material).outputItems(lens);
        var dust = ChemicalHelper.get(TagPrefix.dustSmall, material);
        if (!dust.isEmpty()) builder.outputItems(dust);
        builder.duration(1200).EUt(120).save(CoreRecipes.output());
    }

    private static void ceramic(Material material) {
        String name = material.getName();
        var extras = MaterialExtras.get(name);
        int temperature = extras == null ? material.getBlastTemperature() :
                extras.temperature().orElse(material.getBlastTemperature());
        SINTERING_FURNACE_RECIPES.recipeBuilder(CoreRecipes.id(name + "_rough_blank"))
                .inputItems(ROUGH_BLANK, material).outputItems(TagPrefix.block, material)
                .duration(400).EUt(120).blastFurnaceTemp(temperature).save(CoreRecipes.output());
        CUTTER_RECIPES.recipeBuilder(CoreRecipes.id(name + "_brick"))
                .inputItems(TagPrefix.block, material).outputItems(BRICK, material, 9)
                .duration(300).EUt(120).save(CoreRecipes.output());
        CUTTER_RECIPES.recipeBuilder(CoreRecipes.id(name + "_flakes"))
                .inputItems(BRICK, material).outputItems(FLAKES, material, 4)
                .duration(200).EUt(30).save(CoreRecipes.output());
    }
}
