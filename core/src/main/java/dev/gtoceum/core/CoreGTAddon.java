// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.addon.GTAddon;
import com.gregtechceu.gtceu.api.addon.ProcessingLineProvider;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.registry.registrate.builder.MultiblockMachineBuilder;
import dev.gtoceum.core.common.chemistry.ProductionLines;
import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.Identifier;

import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.data.recipe.CoreRecipeLoader;

import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;
import java.util.function.Consumer;

/** Registers GTOCEuM Core with GregTech Modern as an addon. */
@GTAddon(GtoceumCore.ID)
public final class CoreGTAddon implements ProcessingLineProvider {
    @Override
    public void configureCrackingUnit(MultiblockMachineBuilder<CoilWorkableElectricMultiblockMachine> builder) {
        ProductionLines.cracker(builder);
    }

    @Override
    public void configureChemicalBath(MultiblockMachineBuilder<WorkableElectricMultiblockMachine> builder) {
        ProductionLines.bath(builder);
    }

    @Override
    public GTRegistrate getRegistrate() {
        return CoreRegistration.REGISTRATE;
    }

    /** GTOCore's recipes, after GregTech's own loaders. */
    @Override
    public void addRecipes(RecipeOutput provider) {
        addRecipes(provider, null);
    }

    @Override
    public void addRecipes(RecipeOutput provider, net.minecraft.core.RegistryAccess.Frozen registries) {
        CoreRecipes.add(provider, () -> {
            CoreRecipeLoader.init();
            dev.gtoceum.core.api.space.AtmosphericRecipes.register();
            if (net.neoforged.fml.ModList.get().isLoaded("apotheosis"))
                dev.gtoceum.core.integration.apotheosis.GemFilter.recipes();
            dev.gtoceum.core.common.recipe.GregTechOverrides.register();
            dev.gtoceum.core.common.wireless.energy.WirelessReceivers.recipes();
            dev.gtoceum.core.common.recipe.MaterialParts.register();
            dev.gtoceum.core.common.data.machines.WaterMachines.recipes();
            dev.gtoceum.core.common.recipe.IntegratedOreRecipes.register();
            dev.gtoceum.core.common.recipe.StarterMagicRecipes.register();
            dev.gtoceum.core.common.recipe.MagicaModuleRecipe.register();
            dev.gtoceum.core.api.recipe.DimensionRecords.recipes();
            if (registries != null) dev.gtoceum.core.api.space.CosmicSurveys.recipes(registries);
            dev.gtoceum.core.api.space.SatelliteCenter.recipes();
            dev.gtoceum.core.api.space.SpaceInfrastructure.recipes();
            dev.gtoceum.core.api.space.Photovoltaics.recipes();
            dev.gtoceum.core.api.space.OrbitalComputing.recipes();
            if (net.neoforged.fml.ModList.get().isLoaded("stellaris")) dev.gtoceum.core.api.space.SpaceRecipes.init();
            dev.gtoceum.core.common.recipe.ResearchRecipes.init();
            dev.gtoceum.core.common.recipe.ResonariumSeed.register();
            if (GtoceumCore.hasAE2Fork()) dev.gtoceum.core.ae.CoreAE.recipes();
        });
    }

    @Override
    public void addDerivedRecipes(List<RecipeHolder<?>> recipes, Consumer<RecipeHolder<?>> output) {
        int count = dev.gtoceum.core.common.recipe.Disassembly.register(recipes, output);
        GtoceumCore.LOGGER.info("Derived {} disassembly recipes from the active recipe map", count);
        if (net.neoforged.fml.ModList.get().isLoaded("botania")) {
            int trades = dev.gtoceum.core.integration.magic.ElvenTrades.register(recipes, output);
            GtoceumCore.LOGGER.info("Derived {} machine recipes from the active elven trades", trades);
        }
    }

    /**
     * GregTech's recipes that GTOCore's replace. GregTech adds recipes while it builds the server's resources and
     * collects removals when the recipe manager applies them, so the core's recipes are saved by now.
     */
    @Override
    public void removeRecipes(Consumer<Identifier> consumer) {
        CoreRecipes.removeReplaced(consumer);
        if (GtoceumCore.hasAE2Fork()) dev.gtoceum.core.ae.AEProgression.removeReplaced(consumer);
    }
}
