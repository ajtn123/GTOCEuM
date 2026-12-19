// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/recipe/RecipeTypeModify.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core.
// - Apply the slot limits and scanner logic on GregTech Modern 8's recipe types after they register. The wiremill's
//   single item input waits for GTOCore's copy of GregTech's wiremill recipes, since GregTech's own take a circuit.
//   GTOCore's recipe build hooks (cutting fluids, circuit solder, the Dimensional Focus Engraving Array, Heat
//   Exchanger and Mana Flow Assembler copies, disassembly), the Large Chemical Reactor
//   proxy, boiler generators and fuel caches, the Large Boiler temperature line and the forming press logic come with
//   their features.
// - GregTech Modern 8's boilers work out solid fuels from burn times, so FurnaceFuels gives the Thermal Generator and
//   Mana Garden theirs. Only the fluid fuels are copied as the boiler's recipes are built.
package dev.gtoceum.core.common.recipe;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.research.scanning.CrystalScanner;
import dev.gtoceum.core.api.electrochemistry.HalfReaction;
import brachy.modularui.api.drawable.Text;

import com.gregtechceu.gtceu.api.GTValues;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.data.recipe.classified.ManaSimulator;

import static dev.gtoceum.core.common.data.GTORecipeTypes.*;

public final class RecipeTypeModify {

    private RecipeTypeModify() {}

    /** Runs once the recipe types are registered and before any recipe is built. */
    public static void init() {
        for (var type : java.util.List.of(ELECTROPLATING_RECIPES, FUEL_CELL_ENERGY_ABSORPTION_RECIPES,
                FUEL_CELL_ENERGY_RELEASE_RECIPES)) {
            type.get().getUiLayout().getRecipeUIModifiers().add((recipe, widget) -> {
                if (recipe.data.get(HalfReaction.KEY) instanceof net.minecraft.nbt.CompoundTag tag) {
                    for (var line : HalfReaction.decode(tag).displayLines())
                        widget.textComponents.child(Text.dynamic(() -> line).asWidget());
                }
            });
        }
        boilerFuels();
        NaniteCategories.setup();
        ProcessInformation.init();
        SCANNER_RECIPES.get().getCustomRecipeLogicRunners().add(new CrystalScanner());
        if (net.neoforged.fml.ModList.get().isLoaded("stellaris")) {
            SCANNER_RECIPES.get().getCustomRecipeLogicRunners().add(new dev.gtoceum.core.api.space.PlanetScanner());
        }
        setMaxIOSize(COMBUSTION_GENERATOR_FUELS, 0, 0, 2, 0);
        setMaxIOSize(GAS_TURBINE_FUELS, 0, 0, 2, 0);
        setMaxIOSize(DUMMY_RECIPES, 1, 1, 1, 1);
        setMaxIOSize(SIFTER_RECIPES, 1, 6, 1, 0);
        setMaxIOSize(CANNER_RECIPES, 2, 2, 2, 2);
        setMaxIOSize(ELECTRIC_IMPLOSION_COMPRESSOR_RECIPES, 2, 2, 0, 0);
        setMaxIOSize(LASER_ENGRAVER_RECIPES, 2, 1, 2, 1);
        // Preserve native slots on shared types. The coke brick recipe includes a selector circuit.
        BRICK_FURNACE_RECIPES.get().maxInputs.mergeInt(ItemRecipeCapability.CAP, 4, Math::max);
        EXTRACTOR_RECIPES.get().maxInputs.mergeInt(ItemRecipeCapability.CAP, 2, Math::max);
        // The giant leyline crystals bathe three kinds of dust.
        CHEMICAL_BATH_RECIPES.get().maxInputs.mergeInt(ItemRecipeCapability.CAP, 3, Math::max);
        CHEMICAL_BATH_RECIPES.get().maxInputs.mergeInt(FluidRecipeCapability.CAP, 2, Math::max);
        CENTRIFUGE_RECIPES.get().maxOutputs.mergeInt(ItemRecipeCapability.CAP, 7, Math::max);
        // The Star Vein Catalyst mixes its precursor with Well of Wisdom water and liquid mana.
        MIXER_RECIPES.get().maxInputs.mergeInt(FluidRecipeCapability.CAP, 3, Math::max);
        // All sixteen petals, seeds and a circuit for the Colorful Mystical Flower.
        PETAL_APOTHECARY_RECIPES.get().maxInputs.mergeInt(ItemRecipeCapability.CAP, 18, Math::max);
        // Regenerated Star Vein Active.
        DIGESTION_TREATMENT_RECIPES.get().maxInputs.mergeInt(ItemRecipeCapability.CAP, 2, Math::max);
        DIGESTION_TREATMENT_RECIPES.get().maxInputs.mergeInt(FluidRecipeCapability.CAP, 2, Math::max);
        DIMENSIONALLY_TRANSCENDENT_PLASMA_FORGE_RECIPES.get().maxInputs.mergeInt(FluidRecipeCapability.CAP, 3, Math::max);
        // Raw Star Matter leaves lava and a trace of constrained star matter.
        PLASMA_GENERATOR_FUELS.get().maxOutputs.mergeInt(FluidRecipeCapability.CAP, 2, Math::max);
        ARC_GENERATOR_RECIPES.get().maxOutputs.mergeInt(FluidRecipeCapability.CAP, 2, Math::max);
    }

    /** GTOCore's small boiler burns an item for eight times as long as a furnace does. */
    private static final int BOILER_BURN = 8;

    /** The Thermal Generator and the Mana Garden's Endoflames burn every boiler fuel. */
    private static void boilerFuels() {
        boolean garden = CoreRecipes.hasMods("botania");
        FurnaceFuels.add(THERMAL_GENERATOR_FUELS, (builder, burnTime) -> thermal(builder, (long) burnTime * BOILER_BURN));
        if (garden) FurnaceFuels.add(MANA_GARDEN_FUEL, (builder, burnTime) -> endoflame(builder, (long) burnTime * BOILER_BURN));
        var boiler = STEAM_BOILER_RECIPES.get().getRecipeBuilder();
        var previous = boiler.onSave;
        boiler.onSave((builder, output) -> {
            if (previous != null) previous.accept(builder, output);
            // The core's own lava and creosote recipes replace GregTech's.
            if (!builder.id.getNamespace().equals(dev.gtoceum.core.GtoceumCore.ID)) return;
            thermal(THERMAL_GENERATOR_FUELS.get().copyFrom(builder), builder.duration).save(output);
            if (garden) endoflame(MANA_GARDEN_FUEL.get().copyFrom(builder), builder.duration).save(output);
        });
    }

    private static GTRecipeBuilder thermal(GTRecipeBuilder builder, long boilerTicks) {
        return builder.EUt(-8).duration(Math.max(1, (int) Math.sqrt(boilerTicks)));
    }

    private static GTRecipeBuilder endoflame(GTRecipeBuilder builder, long boilerTicks) {
        return builder.notConsumable(CoreRecipes.modItem("botania:endoflame"))
                .MANAt(-(long) (1.5 * ManaSimulator.BUFF_FACTOR))
                .EUt(GTValues.VA[GTValues.MV])
                .duration((int) Math.clamp(boilerTicks / 2, 1, Integer.MAX_VALUE));
    }

    /** GTOLib's setMaxIOSize: item inputs, item outputs, fluid inputs, fluid outputs. */
    private static void setMaxIOSize(GTRecipeTypeEntry type, int itemIn, int itemOut, int fluidIn, int fluidOut) {
        var recipeType = type.get();
        recipeType.maxInputs.put(ItemRecipeCapability.CAP, itemIn);
        recipeType.maxOutputs.put(ItemRecipeCapability.CAP, itemOut);
        recipeType.maxInputs.put(FluidRecipeCapability.CAP, fluidIn);
        recipeType.maxOutputs.put(FluidRecipeCapability.CAP, fluidOut);
    }
}
