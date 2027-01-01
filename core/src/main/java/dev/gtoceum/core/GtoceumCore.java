// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.chemistry.recipe.ReactionRecipes;
import com.gregtechceu.gtceu.api.data.chemical.material.event.PostMaterialEvent;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.FusionReactorMachine;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;

import dev.gtoceum.core.api.data.material.GTOMaterialIconSet;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTOCreativeModeTabs;
import dev.gtoceum.core.common.data.GTOEffects;
import dev.gtoceum.core.common.data.GTOElements;
import dev.gtoceum.core.common.data.GTOFluids;
import dev.gtoceum.core.common.data.GTOCleanroomTypes;
import dev.gtoceum.core.common.data.GTORecipeConditions;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.material.GTMaterialExtend;
import dev.gtoceum.core.common.data.material.MaterialIgnored;
import dev.gtoceum.core.common.recipe.CoreChemistry;
import dev.gtoceum.core.common.recipe.RecipeTypeModify;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import dev.gtoceum.core.common.wireless.energy.WirelessReceivers;

@Mod(GtoceumCore.ID)
public final class GtoceumCore {
    public static final String ID = "gtoceum_core";
    public static final Logger LOGGER = LogUtils.getLogger();

    /** An identifier in the core's namespace. */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    public GtoceumCore(IEventBus modBus) {
        ReactionRecipes.useCatalog(CoreChemistry::catalog);
        dev.gtoceum.core.api.mining.PhysicalMining.register(modBus);
        WirelessGrid.register(modBus);
        dev.gtoceum.core.common.GrassFiber.register(modBus);
        if (net.neoforged.fml.ModList.get().isLoaded("ftbultimine")) modBus.addListener(UltimineEquipment::add);
        if (net.neoforged.fml.ModList.get().isLoaded("openpartiesandclaims")) {
            ClaimSpawnProtection.register();
        }
        modBus.addListener(dev.gtoceum.core.api.tooltip.ItemDetails::register);
        modBus.addListener(dev.gtoceum.core.common.wireless.energy.GridOverview::register);
        modBus.addListener(dev.gtoceum.core.api.research.ResearchOverview::register);
        modBus.addListener(dev.gtoceum.core.api.research.SpaceProgressOverview::register);
        dev.gtoceum.core.api.space.PlanetDiscovery.register(modBus);
        dev.gtoceum.core.api.space.SpaceDeposits.register(modBus);
        if (net.neoforged.fml.ModList.get().isLoaded("stellaris")) {
            dev.gtoceum.core.api.space.SpaceTravel.register(modBus);
        }
        modBus.addListener(dev.gtoceum.core.api.space.PlanetaryOres::addPacks);
        // Registrate entries must be declared before the registry events fire.
        GTOElements.init();
        GTOMaterialIconSet.init();
        // Before GTOCore's materials, whose definitions read GregTech's Neutronium field as Amprosium.
        GTMaterialExtend.declare();
        GTOMaterials.init();
        GTOTagPrefix.init();
        GTOCreativeModeTabs.init();
        GTOItems.init();
        dev.gtoceum.core.common.data.ArcadeItems.init(modBus);
        dev.gtoceum.core.common.item.EssenceItem.init(modBus);
        if (net.neoforged.fml.ModList.get().isLoaded("apotheosis")) {
            dev.gtoceum.core.integration.apotheosis.GemFilter.register(modBus);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,
                    dev.gtoceum.core.integration.apotheosis.MiningAffix::mined);
            modBus.addListener(FMLCommonSetupEvent.class, event ->
                    event.enqueueWork(() -> {
                        dev.gtoceum.core.integration.apotheosis.MiningAffix.register();
                        dev.gtoceum.core.integration.apotheosis.OreByproductGemBonus.register();
                    }));
        }
        WirelessReceivers.init();
        dev.gtoceum.core.common.world.LargeExplosion.register();
        GTOBlocks.init();
        dev.gtoceum.core.common.building.BuildingBlocks.init(modBus);
        GTOFluids.init();
        GTOEffects.init(modBus);
        GTORecipeTypes.init();
        dev.gtoceum.core.common.recipe.NaniteCategories.init();
        GTORecipeConditions.init();
        GTOCleanroomTypes.init();
        CoreRegistration.REGISTRATE.creativeModeTab(GTOCreativeModeTabs.MACHINE);
        GTOMachines.init();
        dev.gtoceum.core.common.data.machines.WaterMachines.init();
        dev.gtoceum.core.common.data.machines.AnalysisMachines.init();
        dev.gtoceum.core.common.data.machines.MagicPorts.init(modBus);
        dev.gtoceum.core.common.data.machines.ArcadeMachines.init(modBus);
        dev.gtoceum.core.common.data.machines.LargeMachines.init();
        dev.gtoceum.core.common.data.machines.MagicMultiblocks.init();
        if (net.neoforged.fml.ModList.get().isLoaded("botania"))
            dev.gtoceum.core.integration.magic.ManaPools.register(modBus);
        if (net.neoforged.fml.ModList.get().isLoaded("ars_nouveau"))
            dev.gtoceum.core.integration.magic.SourceJars.register(modBus);
        if (net.neoforged.fml.ModList.get().isLoaded("masterfulbotany"))
            dev.gtoceum.core.integration.magic.AlfheimEntry.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        FusionReactorMachine.registerFusionTier(GTValues.UHV, "MK IV");
        FusionReactorMachine.registerFusionTier(GTValues.UEV, "MK V");
        dev.gtoceum.core.common.data.AdvancedParallelHatches.init();
        dev.gtoceum.core.api.space.SatelliteCenter.init();
        dev.gtoceum.core.api.space.ElevatorMachines.init();
        dev.gtoceum.core.api.space.SpaceInfrastructure.init();
        dev.gtoceum.core.api.space.Photovoltaics.init();
        dev.gtoceum.core.api.space.DysonMachines.init();
        dev.gtoceum.core.api.space.OrbitalComputing.init();
        dev.gtoceum.core.ae.CraftPatternHatch.init();
        if (net.neoforged.fml.ModList.get().isLoaded("extendedae")) {
            dev.gtoceum.core.ae.AEMaterials.extendedData();
        }
        if (hasAE2Fork()) {
            dev.gtoceum.core.ae.CoreAE.register(modBus);
        }

        // Edits to GregTech's materials and prefixes. NeoForge runs each priority for every mod before the next one,
        // so HIGH runs after GregTech's own HIGHEST setup and before its alloy blast properties (NORMAL), which
        // read GTOCore's DISABLE_ALLOY_PROPERTY flags.
        modBus.addListener(EventPriority.HIGH, false, PostMaterialEvent.class, GTMaterialExtend::modify);
        modBus.addListener(EventPriority.HIGH, false, PostMaterialEvent.class, MaterialIgnored::init);
        modBus.addListener(EventPriority.HIGH, false, PostMaterialEvent.class, GTOTagPrefix::modifyGregTechPrefixes);
        // GregTech asks for its machines' parts on every data reload, right before it makes their recipes
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(dev.gtoceum.core.data.CraftingComponents::addHighTiers);
        // GregTech's recipe types read their slot limits only when recipes and machines use them
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(RecipeTypeModify::init));
        if (net.neoforged.fml.ModList.get().isLoaded("ftbquests"))
            modBus.addListener(FMLCommonSetupEvent.class, event ->
                    event.enqueueWork(() -> {
                        dev.gtoceum.core.integration.ftb.ResearchTask.register();
                        dev.gtoceum.core.integration.ftb.QuestTasks.register();
                        dev.gtoceum.core.integration.ftb.PendingRewards.register();
                    }));
        LOGGER.info("GTOCEuM Core initialized");
    }

    public static boolean hasAE2Fork() {
        if (!net.neoforged.fml.ModList.get().isLoaded("ae2")) return false;
        try {
            Class.forName("appeng.api.networking.IFacility", false, GtoceumCore.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }
}
