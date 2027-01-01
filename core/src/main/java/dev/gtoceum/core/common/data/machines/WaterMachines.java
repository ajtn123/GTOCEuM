// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.data.machines;

import cc.aoii.chemistry.integration.MaterialData;
import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.mui.GTSingleblockMachinePanels;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import dev.gtoceum.core.CoreRegistration;
import dev.gtoceum.core.api.pattern.Piece;
import dev.gtoceum.core.api.pattern.Structure;
import dev.gtoceum.core.api.pattern.Symbols;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.machine.water.AtmosphericCondenser;
import dev.gtoceum.core.common.machine.water.WaterIntakeStation;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;

import java.util.Map;
import java.util.Set;

import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.*;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.*;
import static com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.*;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.machine;
import static dev.gtoceum.core.api.registry.MachineRegisterUtils.multiblock;

public final class WaterMachines {
    private WaterMachines() {}

    private static final GTRecipeTypeEntry COLLECTION = CoreRegistration.REGISTRATE
            .recipeType("water_collection", GTRecipeTypes.ELECTRIC)
            .setMaxIOSize(0, 0, 0, 1).setEUIO(IO.IN).setXEIVisible(false).register();

    private static Component tip(String key) {
        return Component.translatable("gtoceum_core.machine.water." + key);
    }

    public static final MachineEntry<MachineDefinition> CONDENSER =
            machine("mv_atmospheric_condenser", null, AtmosphericCondenser::new)
                    .langValue("MV Atmospheric Condenser")
                    .tier(GTValues.MV).nonYAxisRotation().recipeType(COLLECTION)
                    .ui(GTSingleblockMachinePanels.GENERAL_MACHINE).noRecipeModifier()
                    .tooltips(tip("condenser"), tip("climate"))
                    .workableTieredHullRenderer(GTCEu.id("block/machines/gas_collector"))
                    .register();

    public static final MachineEntry<MultiblockMachineDefinition> STATION =
            multiblock("large_water_intake_station", null, WaterIntakeStation::new)
                    .langValue("Large Water Intake Station")
                    .nonYAxisRotation().recipeType(COLLECTION)
                    .tooltips(tip("intake"), tip("pump"), tip("cost"), tip("climate"))
                    .block(GTBlocks.CASING_TITANIUM_STABLE)
                    .structure(definition -> Structure.root(Piece.start(LEFT, UP, FRONT)
                            .aisle("WWW", "CGC", "CHC", "CCC")
                            .aisle("WWW", "GGG", "HPH", "CPC")
                            .aisle("WWW", "CGC", "C~C", "CCC").build())
                            .symbols(Symbols.create()
                                    .where('~', controller(definition))
                                    .where('W', fluids(Fluids.WATER))
                                    .where('C', blocks(GTBlocks.CASING_TITANIUM_STABLE.get()))
                                    .where('G', blocks(GTBlocks.CASING_GRATE.get()))
                                    .where('P', blocks(GTBlocks.CASING_TITANIUM_PIPE.get()))
                                    .wherePart('H', abilities(INPUT_ENERGY).setExactLimit(1)
                                            .or(abilities(MAINTENANCE).setExactLimit(1))
                                            .or(abilities(EXPORT_FLUIDS).setExactLimit(1))))
                            .build())
                    .workableCasingRenderer(GTCEu.id("block/casings/solid/machine_casing_stable_titanium"),
                            GTCEu.id("block/multiblock/fluid_drilling_rig"))
                    .register();

    public static void init() {
        if (ModList.get().isLoaded("functionalstorage")) {
            var upgrade = Identifier.parse("functionalstorage:water_generator_upgrade");
            MaterialData.register("functionalstorage", Map.of(), Set.of(
                    upgrade.withPrefix("recipe/").withSuffix(".json"),
                    upgrade.withPrefix("advancement/recipes/misc/").withSuffix(".json")), Set.of());
        }
    }

    public static void recipes() {
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreRecipes.id("mv_atmospheric_condenser"),
                CONDENSER.asStack(), "RMR", "CHC", "WPW",
                'R', GTItems.FLUID_REGULATOR_MV.asItem(), 'M', GTItems.ELECTRIC_MOTOR_MV.asItem(),
                'C', CustomTags.MV_CIRCUITS, 'H', GTMachines.HULL[GTValues.MV].asItem(),
                'W', GTItems.ELECTRIC_PUMP_MV.asItem(), 'P', GTBlocks.CASING_BRONZE_PIPE.asItem());
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreRecipes.id("large_water_intake_station"),
                STATION.asStack(), "PCP", "MHM", "GRG",
                'P', GTBlocks.CASING_TITANIUM_PIPE.asItem(), 'C', CustomTags.EV_CIRCUITS,
                'M', GTItems.ELECTRIC_MOTOR_EV.asItem(), 'H', GTMachines.HULL[GTValues.EV].asItem(),
                'G', GTBlocks.CASING_GRATE.asItem(), 'R', GTItems.FLUID_REGULATOR_EV.asItem());
    }
}
