// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at d34d1408:
// src/main/java/com/gtocore/data/recipe/classified/{RocketAssembler,AssemblyLine,CircuitAssembler,Mixer,FuelRefining}.java
// src/main/java/com/gtocore/common/machine/multiblock/electric/space/SatelliteControlCenterMachine.java
// Planetary air distillation: src/main/java/com/gtocore/data/recipe/gtm/chemistry/DistillationRecipes.java at 66e57625.
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use drives for launches, blue ice for ice shards and return data to a separate scanner.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.common.recipe.condition.ResearchCondition;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTOFluids;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.world.level.ItemLike;

import static dev.gtoceum.core.common.data.GTORecipeTypes.*;

public final class SpaceRecipes {
    private SpaceRecipes() {}

    public static void init() {
        OrbitalAlloys.register();
        // Glacio has no Glacian Rams. Recover one spirit from a local survey of twenty surface blocks.
        var glacioStone = CoreRecipes.optionalItem("stellaris_far_orbits:glacio_stone");
        if (glacioStone != null && SpaceBody.GLACIO.installed()) {
            WORLD_DATA_SCANNER_RECIPES.recipeBuilder(CoreRecipes.id("glacio_spirit"))
                    .dimension(SpaceBody.GLACIO.surface()).inputItems(glacioStone, 20)
                    .notConsumable(net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(true,
                            dev.gtoceum.core.api.recipe.DimensionRecords.stack(SpaceBody.GLACIO.surface())))
                    .outputItems(GTOItems.GLACIO_SPIRIT).EUt(7680).duration(1600).save(CoreRecipes.output());
        }
        var log = CoreRecipes.optionalItem("stellaris_far_orbits:barnarda_c_log");
        if (log != null) VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(),
                CoreRecipes.id("barnarda_c_log"), GTOBlocks.BARNARDA_C_LOG.asStack(), log);
        DISTILLATION_RECIPES.recipeBuilder(CoreRecipes.id("io_ash"))
                .chancedOutput(com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper.get(
                        TagPrefix.dustTiny, GTMaterials.Naquadah), 1000)
                .inputFluids(GTOMaterials.JupiterAir.getFluid(
                        com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys.LIQUID, 121000))
                .outputFluids(GTOMaterials.Gnome.getFluid(3000))
                .outputFluids(GTOMaterials.Undine.getFluid(3000))
                .outputFluids(GTOMaterials.Sylph.getFluid(3000))
                .outputFluids(GTOMaterials.Salamander.getFluid(3000))
                .outputFluids(GTMaterials.Ethane.getFluid(5000))
                .outputFluids(GTMaterials.CarbonDioxide.getFluid(1000))
                .outputFluids(GTMaterials.Water.getFluid(1000))
                .outputFluids(GTMaterials.Methane.getFluid(50000))
                .outputFluids(GTMaterials.Ammonia.getFluid(16000))
                .outputFluids(GTMaterials.Hydrogen.getFluid(50000))
                .outputFluids(GTMaterials.Helium.getFluid(1000))
                .outputFluids(GTOMaterials.MolybdenumFlue.getFluid(325))
                .EUt(1920).duration(1210).save(CoreRecipes.output());
        // Cracking returns only 999 mB per bucket. Glacio supplies the initial aether and replaces losses.
        DISTILLATION_RECIPES.recipeBuilder(CoreRecipes.id("small_celestine_dust"))
                .chancedOutput(com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper.get(
                        TagPrefix.dustSmall, GTOMaterials.Celestine), 2500)
                .inputFluids(GTOMaterials.GlacioAir.getFluid(
                        com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys.LIQUID, 121000))
                .outputFluids(GTOMaterials.Aether.getFluid(2000))
                .outputFluids(GTMaterials.Water.getFluid(1000))
                .outputFluids(GTMaterials.Oxygen.getFluid(20000))
                .outputFluids(GTMaterials.CarbonDioxide.getFluid(5000))
                .outputFluids(GTMaterials.Nitrogen.getFluid(70000))
                .outputFluids(GTMaterials.Argon.getFluid(4000))
                .outputFluids(GTMaterials.Helium.getFluid(3000))
                .outputFluids(GTMaterials.Tritium.getFluid(125))
                .outputFluids(GTMaterials.Deuterium.getFluid(160))
                .EUt(1920).duration(1190).save(CoreRecipes.output());
        MIXER_RECIPES.recipeBuilder(CoreRecipes.id("life_support_oxygen"))
                .inputFluids(GTMaterials.Oxygen, 1000).circuitMeta(1)
                .outputFluids(new FluidStack(net.minecraft.core.registries.BuiltInRegistries.FLUID.getValue(
                        net.minecraft.resources.Identifier.parse("stellaris:oxygen")), 1000))
                .duration(100).EUt(30).save(CoreRecipes.output());
        MIXER_RECIPES.recipeBuilder(CoreRecipes.id("cryo_fuel"))
                .inputItems(Items.BLUE_ICE, 16)
                .inputFluids(GTMaterials.CetaneBoostedDiesel, 1000)
                .inputFluids(GTOMaterials.ExplosiveHydrazine, 1000)
                .outputFluids(new FluidStack((Fluid) GTOFluids.CRYO_FUEL.getSource(), 1000))
                .EUt(7680).duration(320).save(CoreRecipes.output());
        FUEL_REFINING_RECIPES.recipeBuilder(CoreRecipes.id("cryo_fuel"))
                .inputItems(Items.BLUE_ICE, 8).inputItems(TagPrefix.dust, GTMaterials.Carbon, 60)
                .inputFluids(GTMaterials.Hydrogen, 42000).inputFluids(GTMaterials.Oxygen, 20000)
                .inputFluids(GTMaterials.Nitrogen, 8000).inputFluids(GTMaterials.HeavyFuel, 1000)
                .inputFluids(GTMaterials.LightFuel, 4000)
                .outputFluids(new FluidStack((Fluid) GTOFluids.CRYO_FUEL.getSource(), 8000))
                .EUt(30720).duration(6400).blastFurnaceTemp(11800).save(CoreRecipes.output());
        CIRCUIT_ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("planet_data_chip"))
                .inputItems(GTItems.TOOL_DATA_STICK, 2)
                .inputItems(GTItems.NOR_MEMORY_CHIP, 16)
                .inputItems(GTItems.SIMPLE_SYSTEM_ON_CHIP, 12)
                .inputItems(TagPrefix.screw, GTMaterials.BlueAlloy, 32)
                .inputItems(TagPrefix.wireFine, GTMaterials.Cupronickel, 32)
                .inputItems(TagPrefix.plate, GTMaterials.StainlessSteel, 4)
                .inputFluids(GTMaterials.SolderingAlloy, 144)
                .outputItems(SpaceTravel.BLANK.get()).EUt(120).duration(400).save(CoreRecipes.output());

        drive(1, GTItems.SENSOR_HV.asItem(), GTItems.EMITTER_HV.asItem(), GTOItems.HEAVY_DUTY_PLATE_1.asItem(), 1, 480);
        drive(2, GTItems.SENSOR_HV.asItem(), GTItems.EMITTER_HV.asItem(), GTOItems.HEAVY_DUTY_PLATE_2.asItem(), 2, 1920);
        drive(3, GTItems.SENSOR_EV.asItem(), GTItems.EMITTER_EV.asItem(), GTOItems.HEAVY_DUTY_PLATE_3.asItem(), 2, 1920);
        drive(4, GTItems.SENSOR_EV.asItem(), GTItems.FIELD_GENERATOR_EV.asItem(), null, 4, 7680);
        drive(5, GTItems.SENSOR_IV.asItem(), GTItems.FIELD_GENERATOR_IV.asItem(), null, 4, 30720);
        drive(6, GTItems.SENSOR_LuV.asItem(), GTItems.FIELD_GENERATOR_LuV.asItem(), null, 4, 122880);
        ASSEMBLY_LINE_RECIPES.recipeBuilder(CoreRecipes.id("rocket_drive_7"))
                .addCondition(new ResearchCondition(ResearchNode.require("super_rocket_tech")))
                .inputItems(GTItems.FIELD_GENERATOR_ZPM, 4).inputItems(GTItems.SENSOR_ZPM, 4)
                .inputItems(GTItems.FLUID_REGULATOR_ZPM, 4)
                .inputItems(TagPrefix.plate, GTMaterials.NaquadahAlloy, 64)
                .inputItems(TagPrefix.block, GTOMaterials.Ostrum, 8)
                .inputItems(TagPrefix.plateDense, GTOMaterials.Calorite, 64)
                .inputFluids(GTMaterials.SolderingAlloy, 5760).inputFluids(GTMaterials.Lubricant, 4000)
                .inputFluids(GTMaterials.PCBCoolant, 4000)
                .inputFluids(GTMaterials.IndiumTinBariumTitaniumCuprate, 1296)
                .outputItems(SpaceTravel.drive(7)).EUt(122880).duration(2400).save(CoreRecipes.output());
        ASSEMBLER_MODULE_RECIPES.recipeBuilder(CoreRecipes.id("mega_se_assembly_line"))
                .inputItems(ElevatorMachines.MEGA_ASSEMBLER.asItem())
                .inputItems(GTItems.ROBOT_ARM_UV, 8).inputItems(GTItems.SENSOR_UV, 8)
                .inputItems(GTItems.WETWARE_MAINFRAME_UHV, 4)
                .inputFluids(GTMaterials.SolderingAlloy, 4608)
                .addData(GTORecipeDataKeys.POWER_MODULE_TIER, 5)
                .outputItems(ElevatorMachines.MEGA_LINE.asItem()).EUt(1966080).duration(2400).save(CoreRecipes.output());
        ASSEMBLER_MODULE_RECIPES.recipeBuilder(CoreRecipes.id("rocket_drive_8"))
                .inputItems(SpaceTravel.drive(7)).inputItems(GTItems.FIELD_GENERATOR_UV, 4)
                .inputItems(GTItems.WETWARE_MAINFRAME_UHV)
                .inputItems(GTItems.SENSOR_UV, 4).inputItems(GTItems.ROBOT_ARM_UV, 4)
                .inputItems(TagPrefix.plateDense, GTMaterials.NaquadahAlloy, 16)
                .inputFluids(new FluidStack(GTOMaterials.GlacioAir.getFluid(
                        com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys.GAS), 16000))
                .addData(GTORecipeDataKeys.POWER_MODULE_TIER, 1)
                .outputItems(SpaceTravel.drive(8)).EUt(491520).duration(2400).save(CoreRecipes.output());
        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("debris_deflector"))
                .inputItems(GTItems.FIELD_GENERATOR_LuV, 2).inputItems(GTItems.SENSOR_LuV, 2)
                .inputItems(TagPrefix.plate, GTMaterials.TungstenSteel, 16)
                .inputFluids(GTMaterials.SolderingAlloy, 1152)
                .outputItems(SpaceTravel.DEFLECTOR.get()).EUt(122880).duration(600).save(CoreRecipes.output());
        ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("thermal_radiation_shield"))
                .inputItems(GTItems.FIELD_GENERATOR_ZPM, 2).inputItems(GTItems.SENSOR_ZPM, 2)
                .inputItems(TagPrefix.plate, GTMaterials.NaquadahAlloy, 16)
                .inputFluids(GTMaterials.SolderingAlloy, 2304)
                .outputItems(SpaceTravel.SHIELD.get()).EUt(491520).duration(600).save(CoreRecipes.output());

        for (var body : SpaceBody.values()) {
            if (body.tier() == 0 || !body.installed()) continue;
            SATELLITE_LAUNCH_RECIPES.recipeBuilder(CoreRecipes.id("survey_" + body.path()))
                    .inputItems(GTOItems.PLANET_SCAN_SATELLITE)
                    .inputItems(SpaceTravel.BLANK.get()).notConsumable(SpaceTravel.drive(body.tier()))
                    .circuitMeta(body.ordinal()).inputFluids(new FluidStack(SpaceTravel.fuelFluid(body.tier()), 16000))
                    .addData("survey_body", body.name()).outputItems(SpaceTravel.chip(body)).EUt(480).duration(6000).save(CoreRecipes.output());
        }
    }

    private static void drive(int tier, ItemLike sensor, ItemLike emitter, ItemLike plate, int count, int power) {
        var builder = ASSEMBLER_RECIPES.recipeBuilder(CoreRecipes.id("rocket_drive_" + tier))
                .inputItems(sensor, count).inputItems(emitter, count)
                .inputItems(GTItems.POWER_THRUSTER_ADVANCED, 4)
                .inputItems(TagPrefix.pipeSmallFluid, switch (tier) {
                    case 1 -> GTMaterials.Steel;
                    case 2 -> GTMaterials.StainlessSteel;
                    case 3 -> GTMaterials.Titanium;
                    case 4 -> GTMaterials.TungstenSteel;
                    case 5 -> GTMaterials.TungstenCarbide;
                    default -> GTMaterials.Tungsten;
                }, 8);
        if (plate != null) builder.inputItems(plate, 12);
        else builder.inputItems(TagPrefix.plateDense, switch (tier) {
            case 4 -> GTOMaterials.Desh;
            case 5 -> GTOMaterials.Ostrum;
            default -> GTOMaterials.Calorite;
        }, 16);
        builder.inputFluids(tier <= 4 ? GTMaterials.Aluminium : GTMaterials.Titanium, 2304)
                .outputItems(SpaceTravel.drive(tier)).EUt(power).duration(tier <= 2 ? 600 : 1200)
                .save(CoreRecipes.output());
    }
}
