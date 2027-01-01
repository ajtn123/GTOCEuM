// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import cc.aoii.chemistry.Chemistry;
import cc.aoii.chemistry.material.ChemicalMaterials;
import cc.aoii.chemistry.integration.stellaris.StellarisMaterials;

import dev.gtoceum.core.common.machine.multiblock.GeneratorSteamTest;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.recipe.condition.CleanroomCondition;
import dev.gtoceum.core.common.machine.multiblock.water.WaterPurificationPlantMachine;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.research.ResearchTemplate;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.slf4j.Logger;

import dev.gtoceum.core.api.data.material.MaterialExtras;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.api.lang.ItemTooltips;
import dev.gtoceum.core.common.block.BlockMap;
import dev.gtoceum.core.common.block.CoilType;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOEffects;
import dev.gtoceum.core.common.data.GTOElements;
import dev.gtoceum.core.common.data.GTOFluids;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.GTOItems;
import cc.aoii.chemistry.fluid.ChemicalPhases;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.machine.mana.MagicMachinesTest;
import dev.gtoceum.core.common.machine.mana.ResonanceTest;
import dev.gtoceum.core.integration.magic.AlfheimTest;

@EventBusSubscriber(modid = GtoceumCore.ID)
public final class PortSmokeTest {
    private static final Logger LOGGER = LogUtils.getLogger();

    private PortSmokeTest() {}

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests -> {
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "core_loaded"), PortSmokeTest::checkProfile);
            tests.register(GtoceumCore.id("building_blocks"), BuildingBlocksTest::check);
            tests.register(GtoceumCore.id("industrial_altar"), IndustrialAltarTest::check);
            tests.register(GtoceumCore.id("leyline_processing"), LeylineProcessingTest::check);
            tests.register(GtoceumCore.id("source_catalyst"), SourceCatalystTest::check);
            tests.register(GtoceumCore.id("gregtech_fork"), GregTechForkTest::check);
            tests.register(GtoceumCore.id("mineralogy"), MineralogyTest::check);
            tests.register(GtoceumCore.id("chemistry_reactions"), ChemistryReactionTest::check);
            tests.register(GtoceumCore.id("chemistry_cycles"), ReactorCyclesTest::check);
            tests.register(GtoceumCore.id("ars_fork"), helper -> {
                if (ModList.get().isLoaded("ars_nouveau")) ArsForkTest.check(helper);
                else helper.succeed();
            });
            tests.register(GtoceumCore.id("alchemy_cauldron"), AlchemyTest::check);
            tests.register(GtoceumCore.id("mana_condenser"), ManaCondenserTest::check);
            tests.register(GtoceumCore.id("botania_pack"), BotaniaPackTest::check);
            tests.register(GtoceumCore.id("magic_smelter"), packOnly(MagicMachinesTest::smelter));
            tests.register(GtoceumCore.id("magic_alchemy"), packOnly(MagicMachinesTest::alchemy));
            tests.register(GtoceumCore.id("magic_distributor"), packOnly(MagicMachinesTest::distributor));
            tests.register(GtoceumCore.id("magic_tank"), packOnly(MagicMachinesTest::tank));
            tests.register(GtoceumCore.id("magic_greenhouse"), packOnly(MagicMachinesTest::greenhouse));
            tests.register(GtoceumCore.id("magic_garden"), packOnly(MagicMachinesTest::garden));
            tests.register(GtoceumCore.id("magic_stations"), packOnly(MagicMachinesTest::stations));
            tests.register(GtoceumCore.id("magic_crusher"), packOnly(MagicMachinesTest::crusher));
            tests.register(GtoceumCore.id("magic_chamber"), packOnly(MagicMachinesTest::chamber));
            tests.register(GtoceumCore.id("magic_reconstructor_forms"), packOnly(ResonanceTest::reconstructor));
            tests.register(GtoceumCore.id("magic_resonance"), packOnly(ResonanceTest::flower));
            tests.register(GtoceumCore.id("magic_resonance_levels"), named(ResonanceTest::levels));
            tests.register(GtoceumCore.id("magic_spire"), packOnly(ResonanceTest::spire));
            tests.register(GtoceumCore.id("magica_module"), packOnly(ResonanceTest::module));
            tests.register(GtoceumCore.id("reconstruction"), packOnly(helper -> dev.gtoceum.core.integration.apotheosis.ReconstructionTest.check(helper)));
            tests.register(GtoceumCore.id("alfheim_gate"), packOnly(helper -> AlfheimTest.gate(helper)));
            tests.register(GtoceumCore.id("alfheim_entry"), packOnly(helper -> AlfheimTest.entry(helper)));
            tests.register(GtoceumCore.id("elven_trades"), packOnly(helper -> AlfheimTest.trades(helper)));
            tests.register(GtoceumCore.id("gaia_guardian"), packOnly(helper -> AlfheimTest.guardian(helper)));
            tests.register(GtoceumCore.id("mana_pool_merging"), packOnly(helper -> dev.gtoceum.core.integration.magic.MagicStorageTest.merging(helper)));
            tests.register(GtoceumCore.id("mana_pool_working"), packOnly(helper -> dev.gtoceum.core.integration.magic.MagicStorageTest.working(helper)));
            tests.register(GtoceumCore.id("source_jars"), packOnly(helper -> dev.gtoceum.core.integration.magic.MagicStorageTest.jars(helper)));
            tests.register(GtoceumCore.id("built_in_flowers"), packOnly(helper -> dev.gtoceum.core.integration.magic.MagicStorageTest.flowers(helper)));
            tests.register(GtoceumCore.id("laureril_infusion"), LaurerilTest::check);
            tests.register(GtoceumCore.id("furnace_fuels"), named(RemainingContentTest::fuels));
            tests.register(GtoceumCore.id("boiler_heat"), named(RemainingContentTest::boiler));
            tests.register(GtoceumCore.id("remaining_recipes"), named(RemainingContentTest::recipes));
            tests.register(GtoceumCore.id("recipe_slots"), named(RemainingContentTest::slots));
            tests.register(GtoceumCore.id("extended_turbine"), named(GeneratorSteamTest::turbine));
            tests.register(GtoceumCore.id("rotor_mending"), named(GeneratorSteamTest::mending));
            tests.register(GtoceumCore.id("stellar_forge_failure"),
                    named(dev.gtoceum.core.common.machine.multiblock.electric.StellarForgeFailureTest::check));
            tests.register(GtoceumCore.id("extended_engine"), named(GeneratorSteamTest::engine));
            tests.register(GtoceumCore.id("steam_overclocks"), named(GeneratorSteamTest::steam));
            tests.register(GtoceumCore.id("alfheim_ores"), packOnly(dev.gtoceum.core.api.space.AlfheimOresTest::check));
            tests.register(GtoceumCore.id("well_of_wisdom"), helper -> {
                if (Boolean.getBoolean("gtoceum.smoke.reload")) WellOfWisdomTest.check(helper);
                else helper.succeed();
            });
            tests.register(GtoceumCore.id("mana_ports"), helper -> {
                if (Boolean.getBoolean("gtoceum.smoke.reload")) ManaPortTest.check(helper);
                else helper.succeed();
            });
            tests.register(GtoceumCore.id("mana_conversion"), helper -> {
                if (Boolean.getBoolean("gtoceum.smoke.reload")) ManaPortTest.conversion(helper);
                else helper.succeed();
            });
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "datapack_reload"), PortSmokeTest::checkReload);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_materials"), PortSmokeTest::checkMaterials);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_tag_prefixes"), PortSmokeTest::checkTagPrefixes);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_material_edits"), PortSmokeTest::checkMaterialEdits);
            tests.register(GtoceumCore.id("high_tier_parts"), named(HighTierPartsTest::check));
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_items"), PortSmokeTest::checkItems);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_surface_speed"), SurfaceSpeedTest::check);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_blocks"), PortSmokeTest::checkBlocks);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_fluids"), PortSmokeTest::checkFluids);
            tests.register(GtoceumCore.id("gto_fluid_transport"), named(FluidTransportTest::check));
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_recipe_types"), PortSmokeTest::checkRecipeTypes);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_recipes"), PortSmokeTest::checkRecipes);
        });
    }

    /** The test server crashes before it names any failed test if an exception has no message. */
    private static java.util.function.Consumer<GameTestHelper> named(java.util.function.Consumer<GameTestHelper> test) {
        return helper -> {
            try {
                test.accept(helper);
            } catch (RuntimeException e) {
                if (e.getMessage() != null) throw e;
                throw new IllegalStateException(e.toString(), e);
            }
        };
    }

    private static java.util.function.Consumer<GameTestHelper> packOnly(java.util.function.Consumer<GameTestHelper> test) {
        return helper -> {
            if (Boolean.getBoolean("gtoceum.smoke.reload")) named(test).accept(helper);
            else helper.succeed();
        };
    }

    private static void checkProfile(GameTestHelper helper) {
        helper.assertTrue(ModList.get().isLoaded(GtoceumCore.ID), "GTOCEuM Core must load");
        var level = helper.getLevel();
        var recipes = level.getServer().getRecipeManager();
        if (Boolean.getBoolean("gtoceum.smoke.vanilla_crafting_table")) {
            checkVanillaCraftingTable(helper, level);
        }
        if (Boolean.getBoolean("gtoceum.smoke.nanny")) {
            checkNanny(helper, level);
        }

        checkLegacyData(helper, level);
        if (ModList.get().isLoaded("ftbfiltersystem") && ModList.get().isLoaded("ftbquests"))
            SmartFilterCheck.check(helper);
        if (ModList.get().isLoaded("corpse")) DeathHistoryTest.check(helper);
        if (ModList.get().isLoaded("inventoryessentials")) IntegrationChecks.inventory(helper);
        if (ModList.get().isLoaded("farmersdelight")) IntegrationChecks.cutting(helper);
        if (ModList.get().isLoaded("ftbultimine")) IntegrationChecks.ultimine(helper);
        if (ModList.get().isLoaded("openpartiesandclaims")) ClaimSpawnTest.check(helper);

        for (var id : expectedIds("gtoceum.smoke.items")) {
            helper.assertTrue(BuiltInRegistries.ITEM.containsKey(id), "Missing pack item " + id);
        }
        for (var id : expectedIds("gtoceum.smoke.recipes")) {
            helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, id)).isPresent(),
                "Missing pack recipe " + id);
        }
        helper.succeed();
    }

    // GTOCore's materials, ported to GregTech Modern's material registry.
    private static void checkMaterials(GameTestHelper helper) {
        long registered = GTRegistries.MATERIALS.stream()
            .filter(material -> material.getResourceLocation().getNamespace().equals(GtoceumCore.ID))
            .count();
        int declared = MaterialExtras.names().size();
        long chemical = GTRegistries.MATERIALS.stream()
            .filter(material -> material.getResourceLocation().getNamespace().equals(Chemistry.ID))
            .count();
        helper.assertTrue(chemical >= 823 && declared + chemical > 1400,
            "Incomplete material catalog with " + declared + " Core and " + chemical + " Chemistry entries");
        helper.assertTrue(registered == declared + 4,
            "Expected Core materials and four magical liquids, got " + registered);

        var desh = GTOMaterials.Desh.get();
        helper.assertTrue(desh.getResourceLocation().equals(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "desh")),
            "Desh must register as gtoceum_core:desh");
        helper.assertTrue(desh.hasProperty(PropertyKey.INGOT) && desh.hasProperty(PropertyKey.ORE),
            "Desh must have ingot and ore forms");
        helper.assertTrue(desh.getMaterialRGB() == 0xf2a057, "Desh must keep GTOCore's color");
        helper.assertTrue(desh.getElement() == GTOElements.DESH.get(), "Desh must be the element Desh");
        helper.assertFalse(ChemicalHelper.get(TagPrefix.ingot.get(), desh).isEmpty(), "Desh must have an ingot item");
        helper.assertTrue("戴斯".equals(MaterialExtras.get("desh").chineseName()), "Desh must keep its Chinese name");
        helper.succeed();
    }

    // GTOCore's item forms, on GTOCore's and GregTech's materials.
    private static void checkTagPrefixes(GameTestHelper helper) {
        var catalyst = BuiltInRegistries.ITEM.getValue(Chemistry.id("co_ac_ab_catalyst"));
        helper.assertTrue(catalyst != Items.AIR, "Co/AC-AB must have a catalyst item");
        helper.assertTrue(new ItemStack(catalyst).getMaxDamage() == 10000, "Catalysts must last 10000 uses");
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(Identifier.fromNamespaceAndPath(GtoceumCore.ID,
            "orichalcum_motor_enclosure")), "Orichalcum must have component parts");
        // GregTech's copper has fluid pipes, so GTOCore gives it curved plates
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(Identifier.fromNamespaceAndPath("gtceu", "curved_copper_plate")),
            "Copper must have a curved plate");
        for (var lang : List.of("en_us", "zh_cn")) {
            var names = readLang(Chemistry.ID, lang);
            for (var key : List.of("tag_prefix.gregtech_chemistry.catalyst", "material.gregtech_chemistry.co_ac_ab")) {
                helper.assertTrue(names.has(key), "The " + lang + " language file must name " + key);
            }
        }
        helper.succeed();
    }

    // GTOCore's edits to GregTech's materials and item forms (GTMaterialExtend, MaterialIgnored, GTOTagPrefix).
    private static void checkMaterialEdits(GameTestHelper helper) {
        var amprosium = Identifier.fromNamespaceAndPath(GtoceumCore.ID, "amprosium");
        helper.assertTrue(GTMaterials.Neutronium.getId().equals(amprosium),
            "GregTech's Neutronium field must be Amprosium, was " + GTMaterials.Neutronium.getId());
        var neutron = GTOMaterials.Neutron.get();
        helper.assertTrue(neutron.getResourceLocation().equals(Identifier.fromNamespaceAndPath("gtceu", "neutronium")),
            "Neutron must be GregTech's neutronium");
        helper.assertTrue(neutron.getProperty(PropertyKey.BLAST).getBlastTemperature() == 17690,
            "Neutron must take GTOCore's blast temperature");
        helper.assertTrue(GTMaterials.RutheniumTriniumAmericiumNeutronate.get().getMaterialComponents().stream()
                .anyMatch(stack -> stack.material() == GTOMaterials.Amprosium.get()),
            "Ruthenium Trinium Americium Neutronate must contain Amprosium");
        helper.assertFalse(ChemicalHelper.get(TagPrefix.ingot.get(), GTOMaterials.Amprosium.get()).isEmpty(),
            "Amprosium must have an ingot");

        // Flags set in PostMaterialEvent at HIGH must be read by GregTech's alloy blast pass at NORMAL
        helper.assertFalse(GTMaterials.YttriumBariumCuprate.hasProperty(PropertyKey.ALLOY_BLAST),
            "Yttrium Barium Cuprate must not get an alloy blast property");
        helper.assertFalse(GTMaterials.RhodiumPlatedPalladium.hasProperty(PropertyKey.BLAST),
            "Rhodium-Plated Palladium must lose its blast property");
        helper.assertTrue(GTMaterials.Seaborgium.hasProperty(PropertyKey.INGOT)
                && GTMaterials.Seaborgium.hasProperty(PropertyKey.HAZARD), "Seaborgium must have an ingot and a hazard");
        helper.assertTrue(GTMaterials.Oxygen.get().getFluid(ChemicalPhases.HIGH_PRESSURE_GAS)
                == GTOMaterials.HighPressureOxygen.get().getFluid(), "Oxygen's high-pressure gas must be GTOCore's");

        // Dust-only materials get tiny and small dust only with GTOCore's flags
        var sodiumHydroxide = GTMaterials.SodiumHydroxide.get();
        helper.assertFalse(ChemicalHelper.get(TagPrefix.dustTiny.get(), sodiumHydroxide).isEmpty(),
            "Sodium hydroxide must keep its tiny dust");
        helper.assertTrue(ChemicalHelper.get(TagPrefix.dustSmall.get(), sodiumHydroxide).isEmpty(),
            "Sodium hydroxide must have no small dust");
        helper.assertFalse(ChemicalHelper.get(TagPrefix.dustSmall.get(), GTMaterials.Iron.get()).isEmpty(),
            "Iron must keep its small dust");

        helper.assertTrue(ChemicalHelper.get(TagPrefix.nugget, GTMaterials.Copper).is(Items.COPPER_NUGGET)
                && !BuiltInRegistries.ITEM.containsKey(Identifier.parse("gtceu:copper_nugget")),
                "GT must use vanilla copper nuggets");
        if (ModList.get().isLoaded("masterfulbotany")) {
            for (var path : List.of("raw_elementium", "raw_elementium_block")) {
                var prefix = path.endsWith("_block") ? TagPrefix.rawOreBlock : TagPrefix.rawOre;
                var actual = ChemicalHelper.get(prefix, GTOMaterials.Elementium);
                helper.assertTrue(actual.is(BuiltInRegistries.ITEM.getOptional(
                        Identifier.fromNamespaceAndPath("masterfulbotany", path)).orElseThrow())
                        && !BuiltInRegistries.ITEM.containsKey(GtoceumCore.id(path))
                        && !BuiltInRegistries.BLOCK.containsKey(GtoceumCore.id(path)), "Duplicate " + path);
            }
        }

        // Other mods' items stand in for GregTech's
        if (ModList.get().isLoaded("ae2")) {
            helper.assertTrue(ChemicalHelper.get(TagPrefix.gem.get(), GTOMaterials.Fluix.get()).getItem()
                == BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("ae2", "fluix_crystal")),
                "Fluix's gem must be AE2's fluix crystal");
        }
        if (ModList.get().isLoaded("stellaris")) {
            helper.assertTrue(ChemicalHelper.get(TagPrefix.ingot.get(), GTOMaterials.Desh.get()).getItem()
                == BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("stellaris", "desh_ingot")),
                "Desh's ingot must be Stellaris's");
            helper.assertFalse(BuiltInRegistries.ITEM.containsKey(Identifier.fromNamespaceAndPath(GtoceumCore.ID,
                "desh_ingot")), "GregTech must not make a Desh ingot");
        }
        helper.succeed();
    }

    // GTOCore's plain items, with their tags, names and the items GregTech uses in place of its own.
    private static void checkInsulation(GameTestHelper helper) {
        var level = helper.getLevel();
        var pig = helper.spawn(EntityType.PIG, new net.minecraft.core.BlockPos(1, 2, 1));
        var pieces = List.of(GTOItems.HEAT_INSULATION_HELMET, GTOItems.HEAT_INSULATION_CHESTPLATE,
                GTOItems.HEAT_INSULATION_LEGGINGS, GTOItems.HEAT_INSULATION_BOOTS);
        var heat = level.damageSources().source(com.gregtechceu.gtceu.common.data.GTDamageTypes.HEAT);
        var wave = dev.gtoceum.core.common.data.GTODamageTypes.getMachineHeatWaveDamageSource(pig,
                net.minecraft.network.chat.Component.literal("Heater"), 800);
        for (int i = 0; i < pieces.size(); i++) {
            var stack = pieces.get(i).asStack();
            var slot = stack.get(net.minecraft.core.component.DataComponents.EQUIPPABLE).slot();
            pig.setItemSlot(slot, stack);
            var ordinary = new LivingIncomingDamageEvent(pig, new DamageContainer(heat, 20));
            var pulse = new LivingIncomingDamageEvent(pig, new DamageContainer(wave, 20));
            NeoForge.EVENT_BUS.post(ordinary);
            NeoForge.EVENT_BUS.post(pulse);
            helper.assertTrue((i == 3 ? ordinary.isCanceled() : ordinary.getAmount() == 20 - 5 * (i + 1)) &&
                    pulse.getAmount() == 20 - 3 * (i + 1) && stack.getDamageValue() == 2, "Insulation at " + slot);
        }
        var unrelated = new LivingIncomingDamageEvent(pig, new DamageContainer(level.damageSources().generic(), 10));
        NeoForge.EVENT_BUS.post(unrelated);
        helper.assertTrue(!unrelated.isCanceled() && unrelated.getAmount() == 10, "Insulation applies only to heat");
        pig.discard();
    }

    private static void checkItems(GameTestHelper helper) {
        checkInsulation(helper);
        long items = BuiltInRegistries.ITEM.keySet().stream()
            .filter(id -> id.getNamespace().equals(GtoceumCore.ID))
            .count();
        helper.assertTrue(items > 569, "Expected GTOCore's items, found " + items + " core items");
        helper.assertTrue(GTOItems.BIOWARE_PROCESSOR.asStack().is(CustomTags.ZPM_CIRCUITS),
            "The bioware processor must be a ZPM circuit");
        helper.assertTrue(GTOItems.DISPOSABLE_FILE.asStack().is(CustomTags.CRAFTING_FILES),
            "The disposable file must be a crafting file");
        helper.assertTrue(GTOItems.GRINDBALL_SOAPSTONE.asStack().getMaxDamage() == 50,
            "The soapstone grindball must last 50 uses");
        helper.assertTrue(ChemicalHelper.get(GTOTagPrefix.COIN.get(), GTOMaterials.Neutron.get()).getItem()
            == GTOItems.NEUTRON_COIN.get(), "Neutron's coin must be GTOCore's Neutronium Coin");
        helper.assertTrue(ItemTooltips.get(GTOItems.BIOWARE_PROCESSOR.get()).size() == 1,
            "The bioware processor must have its tier line");
        for (var lang : List.of("en_us", "zh_cn")) {
            var names = readLang(lang);
            for (var key : List.of("item.gtoceum_core.bioware_processor", "item.gtoceum_core.bioware_processor.tooltip",
                    "gtoceum_core.tooltip.item.tier_circuit", "itemGroup.gtoceum_core.item")) {
                helper.assertTrue(names.has(key), "The " + lang + " language file must name " + key);
            }
        }
        helper.succeed();
    }

    // GTOCore's plain blocks: coils, tier maps, mining tags, drops and names.
    private static void checkBlocks(GameTestHelper helper) {
        long blocks = BuiltInRegistries.BLOCK.keySet().stream()
            .filter(id -> id.getNamespace().equals(GtoceumCore.ID))
            .count();
        helper.assertTrue(blocks >= 372, "Expected GTOCore's blocks, found " + blocks + " core blocks");
        helper.assertTrue(GTCEuAPI.HEATING_COILS.get(CoilType.ETERNITY).get() == GTOBlocks.ETERNITY_COIL_BLOCK.get(),
            "The Eternity coil must be one of GregTech's heating coils");
        helper.assertTrue(CoilType.ABYSSALALLOY.getTier() == 8, "GTOCore's coils must come after GregTech's eight");
        helper.assertTrue(BlockMap.GLASSMAP.get(GTValues.HV).get() == GTOBlocks.BOROSILICATE_GLASS.get(),
            "Borosilicate glass must be the HV glass");
        helper.assertTrue(BlockMap.HERMETIC_CASING.size() == 14, "Expected hermetic casings ULV to OpV, found "
            + BlockMap.HERMETIC_CASING.keySet());
        helper.assertTrue(BlockMap.MACHINECASINGMAP.size() == 15, "Expected GregTech's machine casings ULV to MAX");
        helper.assertTrue(GTOBlocks.IRIDIUM_CASING.getDefaultState().is(CustomTags.MINEABLE_WITH_CONFIG_VALID_PICKAXE_WRENCH),
            "Casings must be mined like GregTech's");
        for (var path : List.of("ceres_stone", "enceladus_stone", "ganymede_stone", "io_stone", "pluto_stone",
                "saturn_ring_stone", "titan_stone", "ceres_grunt", "ganymede_grunt", "io_ash", "pluto_grunt",
                "saturn_ring_grunt", "titan_grunt", "barnarda_c_log", "barnarda_c_leaves")) {
            helper.assertFalse(BuiltInRegistries.ITEM.containsKey(GtoceumCore.id(path))
                    || BuiltInRegistries.BLOCK.containsKey(GtoceumCore.id(path)), "Duplicate planetary block " + path);
            if (ModList.get().isLoaded("stellaris_far_orbits")) {
                var nativeId = Identifier.fromNamespaceAndPath("stellaris_far_orbits", path);
                helper.assertTrue(BuiltInRegistries.ITEM.containsKey(nativeId) && BuiltInRegistries.BLOCK.containsKey(nativeId),
                        "Missing planetary block " + nativeId);
            }
        }
        var drops = GTOBlocks.IRIDIUM_CASING.getDefaultState().getDrops(new LootParams.Builder(helper.getLevel())
            .withParameter(LootContextParams.ORIGIN, helper.absoluteVec(BlockPos.ZERO.getCenter()))
            .withParameter(LootContextParams.TOOL, ItemStack.EMPTY));
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(GTOBlocks.IRIDIUM_CASING.asItem()),
            "Casings must drop themselves, dropped " + drops);
        for (var lang : List.of("en_us", "zh_cn")) {
            var names = readLang(lang);
            for (var key : List.of("block.gtoceum_core.iridium_casing", "block.gtoceum_core.uev_hermetic_casing",
                    "block.gtoceum_core.eternity_coil_block", "itemGroup.gtoceum_core.block")) {
                helper.assertTrue(names.has(key), "The " + lang + " language file must name " + key);
            }
        }
        helper.succeed();
    }

    // GTOCore's fluids, buckets, effects and damage types, and what Gelid Cryotheum and Blazing Pyrotheum do to mobs.
    // GTOCore's own recipes, converted by dev.ps1 port-recipes and added through GregTech's addon hook.
    private static void checkRecipes(GameTestHelper helper) {
        if (Boolean.getBoolean("gtoceum.smoke.reload")) {
            var ae = appeng.core.AEConfig.instance();
            helper.assertTrue(ae.getChannelMode() == appeng.api.networking.pathing.ChannelMode.INFINITE &&
                    !ae.isMatterCanonBlockDamageEnabled() && !ae.isTinyTntBlockDamageEnabled(),
                    "Staged AE2 channel and block damage settings");
            var gt = com.gregtechceu.gtceu.config.ConfigHolder.INSTANCE;
            helper.assertTrue(gt.compat.ae2.meHatchEnergyUsage == 4.0 &&
                    !gt.recipes.hardAdvancedIronRecipes && gt.recipes.enchantedTools &&
                    !gt.machines.requireGTToolsForBlocks && !gt.machines.shouldWeatherOrTerrainExplosion &&
                    gt.machines.dualChamberPressurizationMode == 2 && gt.machines.orderedAssemblyLineItems &&
                    !gt.machines.orderedAssemblyLineFluids, "Staged GregTech recipe, machine and ME settings");
        }
        MaterialLootTest.check(helper);
        FirstCircuitTest.recipes(helper);
        ComponentBatchTest.check(helper);
        GeneratedRecipeTest.check(helper);
        if (ModList.get().isLoaded("ftbquests")) ResearchQuestTest.check(helper);
        SupplyAudit.check(helper);
        var recipes = helper.getLevel().getServer().getRecipeManager();
        for (int from = 2; from <= 8; from++) {
            for (int to = 1; to < from; to++) {
                var path = "brewery/water_" + from + "_to_" + to;
                var job = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE, core(path))).orElseThrow().value();
                var input = RecipeHelper.getInputFluids(job).getFirst();
                var output = RecipeHelper.getOutputFluids(job).getFirst();
                var selector = job.getInputContents(ItemRecipeCapability.CAP).getFirst();
                helper.assertTrue(input.is(WaterPurificationPlantMachine.grade(from)) && input.getAmount() == 1000 &&
                        output.is(WaterPurificationPlantMachine.grade(to)) && output.getAmount() == 1000 &&
                        job.duration == 20 && job.conditions.stream().anyMatch(cond ->
                            cond instanceof CleanroomCondition room && room.getCleanroom() == CleanroomType.CLEANROOM) &&
                        selector.chance() == 0 && ItemRecipeCapability.CAP.of(selector.content()).test(
                            com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour.stack(to)), path);
            }
        }
        for (String type : List.of("chemical_reactor", "large_chemical_reactor")) {
            String path = type + "/acetic_acid_from_methanol";
            var recipe = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE, GTCEu.id(path)))
                    .orElseThrow().value();
            var selector = recipe.getInputContents(ItemRecipeCapability.CAP).getFirst();
            var circuit = ItemRecipeCapability.CAP.of(selector.content());
            helper.assertTrue("acetate/carbonylation".equals(recipe.data.getStringOr("chemistry_reaction", "")) &&
                    selector.chance() == 0 &&
                    circuit.test(com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour.stack(3)) &&
                    !circuit.test(com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour.stack(1)) &&
                    recipes.byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id(path))).isEmpty(),
                    "Both reactors require the shared acetic acid charge on reusable circuit 3 for " + path);
        }
        for (var mapping : java.util.Map.of(
                "active_transformer", "laser_foundations",
                "crystal_mainframe_uv", "crystal_tech_mainframe",
                "wetware_super_computer_uv", "wetware_tech",
                "wetware_mainframe_uhv", "wetware_tech",
                "uhv_energy_input_hatch", "energy_io9",
                "uhv_energy_output_hatch", "energy_io9").entrySet()) {
            var key = mapping.getKey();
            var recipe = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE,
                    core("assembly_line/" + key))).orElseThrow().value();
            var alternate = switch (key) {
                case "active_transformer" -> "assembler/active_transformer";
                case "uhv_energy_input_hatch" -> "assembly_line/energy_hatch_uhv";
                case "uhv_energy_output_hatch" -> "assembly_line/dynamo_hatch_uhv";
                default -> "assembly_line/" + key;
            };
            helper.assertTrue(ResearchTemplate.node(recipe) == dev.gtoceum.core.api.research.ResearchNode.require(mapping.getValue())
                            && recipes.byKey(ResourceKey.create(Registries.RECIPE, Identifier.parse("gtceu:" + alternate))).isEmpty(),
                    "Bypass or missing template for " + key);
        }
        for (int tier = 1; tier <= 5; tier++) {
            var circuit = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE,
                    core("circuit_assembler/assembler_data_crystal_component_mk" + tier))).orElseThrow().value();
            var assembly = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE,
                    core("assembler/assembler_data_crystal_mk" + tier))).orElseThrow().value();
            var part = com.gregtechceu.gtceu.api.recipe.RecipeHelper.getOutputItems(circuit).getFirst();
            var required = ItemRecipeCapability.CAP.of(assembly.getInputContents(ItemRecipeCapability.CAP).getFirst().content());
            helper.assertTrue(circuit.duration == 2000 && assembly.duration == 1600 &&
                            circuit.getInputEUt().voltage() == assembly.getInputEUt().voltage() &&
                            circuit.getInputContents(ItemRecipeCapability.CAP).size() == 6 &&
                            part.getCount() == 1 && required.count() == 3 && required.test(part.copyWithCount(3)),
                    "Crystal MK " + tier + " needs three matching components at the same tier");
        }
        for (String path : List.of("gtceu:mixer/rocket_fuel_from_oxygen", "gtoceum_core:mixer/rocket_fuel_h8n4c2o4"))
            helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, Identifier.parse(path))).isPresent(),
                    "Missing fuel route " + path);
        helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE,
                Identifier.parse("gtceu:mixer/rocket_fuel_from_dinitrogen_tetroxide"))).isEmpty(),
                "The standard rocket fuel recipe masks the advanced mixture");
        // GTO lathes the plates of gem-less glasses into lenses; GregTech keeps its own gem recipes.
        for (var glass : List.of(GTOMaterials.ManaGlass, GTOMaterials.ElfGlass, GTOMaterials.BifrostPerm)) {
            var material = glass.get();
            var job = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE,
                    core("lathe/lathe_" + material.getName() + "_plate_to_lens"))).orElseThrow().value();
            var input = ItemRecipeCapability.CAP.of(job.getInputContents(ItemRecipeCapability.CAP).getFirst().content());
            var outputs = RecipeHelper.getOutputItems(job);
            helper.assertTrue(input.test(ChemicalHelper.get(TagPrefix.plate, material)) && outputs.size() == 2 &&
                    ItemStack.isSameItemSameComponents(outputs.getFirst(), ChemicalHelper.get(TagPrefix.lens, material)) &&
                    ItemStack.isSameItemSameComponents(outputs.get(1), ChemicalHelper.get(TagPrefix.dustSmall, material)) &&
                    job.duration == 1200 && job.getInputEUt().getTotalEU() == 120, "Lathe lens for " + material.getName());
        }
        helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, GTCEu.id("lathe/lathe_diamond_plate_to_lens"))).isPresent() &&
                recipes.byKey(ResourceKey.create(Registries.RECIPE, core("lathe/lathe_diamond_plate_to_lens"))).isEmpty(),
                "Gem lenses keep GregTech's lathe recipe");
        long ported = recipes.getRecipes().stream()
            .filter(holder -> holder.id().identifier().getNamespace().equals(GtoceumCore.ID))
            .count();
        helper.assertTrue(ported >= MIN_PORTED_RECIPES, "Expected at least " + MIN_PORTED_RECIPES
            + " ported GTOCore recipes, found " + ported);
        for (String id : PORTED_RECIPES) {
            helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, core(id))).isPresent(),
                "Missing ported recipe " + id);
        }
        helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, core("assembly_line/data_center"))).isPresent()
                == GtoceumCore.hasAE2Fork(), "The data center recipe requires the fork's 16M cell component");
        helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, core("assembler/data_export_machine"))).isPresent()
                == ModList.get().isLoaded("ae2"), "The IV exporter needs the printed calculation circuit");
        // GTOCore's recipe replaced GregTech's with the same name
        helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, GTCEu.id(REPLACED_RECIPE))).isEmpty(),
            "GregTech's recipe " + REPLACED_RECIPE + " should be replaced by the ported one");
        for (String tier : List.of("luv", "zpm", "uv", "uhv", "uev", "uiv", "uxv", "opv")) {
            for (String part : List.of("electric_motor", "electric_pump", "electric_piston", "robot_arm",
                    "conveyor_module", "field_generator", "emitter", "sensor")) {
                String path = "assembly_line/" + part + "_" + tier;
                helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, core(path))).isPresent() &&
                        recipes.byKey(ResourceKey.create(Registries.RECIPE, GTCEu.id(path))).isEmpty(),
                        "Only the research-gated component recipe should exist for " + path);
            }
        }
        helper.succeed();
    }

    // This lower bound is checked after Minecraft validates ingredient tags.
    private static final long MIN_PORTED_RECIPES = 3_100;
    private static final List<String> PORTED_RECIPES = List.of(
        "shaped/steam_bath",
        "shaped/steam_separator",
        "shaped/steam_ore_washer",
        "suprachronal_assembly_line/max_electric_pump",
        "arc_furnace/cosmic_singularity",
        "assembly_line/dimensionally_transcendent_plasma_forge",
        "assembly_line/really_max_battery",
        "assembly_line/transcendent_max_battery",
        "assembly_line/extremely_max_battery",
        "assembly_line/insanely_max_battery",
        "assembly_line/mega_max_battery",
        "arc_generator/piglin_head",
        "assembler/assembler_data_crystal_mk1",
        "assembly_line/scan__station",
        "assembly_line/computational_data_holder",
        "assembly_line/energy_data_holder",
        "assembly_line/storage_data_holder",
        "assembly_line/thermodynamic_data_holder",
        "assembly_line/biology_data_holder",
        "assembly_line/interstellar_engineering_data_holder",
        "assembly_line/component_assembly_line_casing_luv",
        "assembly_line/hollow_casing",
        "assembly_line/opv_energy_input_hatch",
        "assembly_line/fusion_reactor_mk2",
        "assembly_line/fusion_reactor_mk3",
        "shaped/wireless_energy_substation",
        "assembler/lv_wireless_energy_unit",
        "assembler/wireless_energy_receive_cover_lv",
        "laser_welder/wireless_energy_input_hatch_lv",
        "laser_welder/wireless_energy_output_hatch_lv",
        // a fluid stack of a core fluid, matched by its c: tag
        "canner/sculk",
        // item IDs given as strings
        "precision_assembler/dyson_receiver_casing",
        // fluid inputs where RecipeTypeModify widened GregTech's laser engraver
        "laser_engraver/diamond_crystal_circuit",
        "plasma_generator/tin");
    private static final String REPLACED_RECIPE = "plasma_generator/tin";

    // GTOCore's own recipe types, registered with GregTech Modern 8's builder.
    private static void checkRecipeTypes(GameTestHelper helper) {
        long registered = BuiltInRegistries.RECIPE_TYPE.keySet().stream()
            .filter(id -> id.getNamespace().equals(GtoceumCore.ID))
            .count();
        // The condenser and intake station share one additional, hidden recipe type.
        helper.assertTrue(registered == 151 && BuiltInRegistries.RECIPE_TYPE.containsKey(core("water_collection"))
                && BuiltInRegistries.RECIPE_TYPE.containsKey(core("data_export"))
                && BuiltInRegistries.RECIPE_TYPE.containsKey(core("encapsulated_job"))
                && BuiltInRegistries.RECIPE_TYPE.containsKey(core("extraction_job")),
            "Expected 147 ported types, three internal job types and water collection, found " + registered);
        helper.assertTrue(GTORecipeTypes.WORLD_DATA_SCANNER_RECIPES.get().getMaxInputs(ItemRecipeCapability.CAP) == 3
                && GTORecipeTypes.EXTRACTION_JOB.get().getMaxOutputs(ItemRecipeCapability.CAP) == 4,
            "Allow the survey selector and four ore rolls");
        var arcGenerator = GTORecipeTypes.ARC_GENERATOR_RECIPES.get();
        helper.assertTrue(arcGenerator.getId().equals(core("arc_generator")),
            "Unexpected arc generator ID " + arcGenerator.getId());
        helper.assertTrue(arcGenerator.getMaxInputs(ItemRecipeCapability.CAP) == 6
                && arcGenerator.getMaxOutputs(FluidRecipeCapability.CAP) == 2,
            "Arc generator must fit both nitric oxide fluid outputs");
        helper.assertTrue(arcGenerator.group.equals(GTRecipeTypes.ELECTRIC), "Arc generator must be electric");
        helper.assertTrue(GTRecipeTypes.MIXER_RECIPES.get().getMaxInputs(FluidRecipeCapability.CAP) == 3,
            "Mixers need a third tank for the Star Vein Catalyst");
        helper.assertTrue(GTORecipeTypes.ALCHEMY_CAULDRON_RECIPES.get().group.equals(GTORecipeTypes.MAGIC),
            "Alchemy cauldron must be in the magic group");
        helper.assertTrue(GTRegistries.RECIPE_CATEGORIES.containsKey(core("arc_generator")),
            "Arc generator must have its default recipe category");
        helper.succeed();
    }

    private static void checkFluids(GameTestHelper helper) {
        for (var fluid : BuiltInRegistries.FLUID) {
            if (fluid == net.minecraft.world.level.material.Fluids.EMPTY) continue;
            var key = BuiltInRegistries.FLUID.getKey(fluid);
            var source = fluid instanceof net.minecraft.world.level.material.FlowingFluid flowing
                    ? flowing.getSource() : fluid;
            boolean external = source == net.minecraft.world.level.material.Fluids.WATER ||
                    source == net.minecraft.world.level.material.Fluids.LAVA ||
                    source == net.neoforged.neoforge.common.NeoForgeMod.MILK.get();
            helper.assertTrue(external || fluid instanceof com.gregtechceu.gtceu.api.fluids.GTFluid,
                    "Unexpected independent fluid " + key);
            var material = ChemicalHelper.getMaterial(fluid);
            helper.assertTrue(material != null && material == ChemicalHelper.getMaterial(source),
                    "Missing or inconsistent chemical identity for " + key);
        }
        if (ModList.get().isLoaded("stellaris")) {
            StellarisMaterials.FLUIDS.forEach((name, target) -> {
                var fluid = BuiltInRegistries.FLUID.getOptional(target).orElseThrow();
                helper.assertFalse(BuiltInRegistries.FLUID.containsKey(Identifier.fromNamespaceAndPath("stellaris", name)),
                        "Duplicate fluid " + name);
                helper.assertFalse(fluid.defaultFluidState().is(net.minecraft.tags.FluidTags.WATER),
                        "Industrial fluid in the water tag " + target);
            });
            StellarisMaterials.ITEMS.forEach((name, target) -> helper.assertTrue(
                    BuiltInRegistries.ITEM.containsKey(target)
                            && !BuiltInRegistries.ITEM.containsKey(Identifier.fromNamespaceAndPath("stellaris", name)),
                    "Expected only " + target + " for Stellaris item " + name));
            StellarisMaterials.BLOCKS.forEach((name, target) -> helper.assertTrue(
                    BuiltInRegistries.BLOCK.containsKey(target)
                            && !BuiltInRegistries.BLOCK.containsKey(Identifier.fromNamespaceAndPath("stellaris", name)),
                    "Expected only " + target + " for Stellaris block " + name));
        }
        if (ModList.get().isLoaded("extrabotany")) {
            var mana = ChemicalMaterials.Mana.FLUIDED_MANA.getFluid();
            helper.assertTrue(BuiltInRegistries.FLUID.getKey(mana).equals(Chemistry.id("fluided_mana"))
                    && mana != GTOMaterials.Mana.getFluid(com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys.LIQUID), "Mana economies must remain separate");
        }
        var xpJuice = GTOFluids.XP_JUICE.getFluid();
        helper.assertTrue(xpJuice.defaultFluidState().is(Tags.Fluids.EXPERIENCE), "XP juice must be an experience fluid");
        helper.assertTrue(xpJuice.getFluidType().getDescriptionId().equals("material.gtoceum_core.xp_juice"),
            "Unexpected fluid name key " + xpJuice.getFluidType().getDescriptionId());
        helper.assertTrue(BuiltInRegistries.ITEM.getKey(xpJuice.getBucket()).equals(core("xp_juice_bucket")),
            "XP juice must have its bucket");
        helper.assertTrue(BuiltInRegistries.ITEM.getKey(ChemicalMaterials.GELID_CRYOTHEUM.getFluid().getBucket()).equals(Chemistry.id("gelid_cryotheum_bucket")),
            "Gelid Cryotheum must have its bucket");
        helper.assertTrue(GTOEffects.MYSTERIOUS_BOOST.isBound() && GTOEffects.LARGE_MYSTERIOUS_BOOST.isBound(),
            "GTOCore's effects must be registered");
        var damageTypes = helper.getLevel().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE);
        for (var id : List.of("generic", "machine_heat_wave", "blast_furnace", "blazing_plasma", "drone")) {
            helper.assertTrue(damageTypes.get(ResourceKey.create(Registries.DAMAGE_TYPE, core(id))).isPresent(),
                "Missing damage type " + id);
        }
        for (var lang : List.of("en_us", "zh_cn")) {
            var names = readLang(lang);
            for (var key : List.of("material.gtoceum_core.xp_juice", "block.gtoceum_core.xp_juice",
                    "effect.gtoceum_core.mysterious_boost",
                    "death.attack.blazing_plasma", "gtoceum_core.death.attack.machine_heat_wave")) {
                helper.assertTrue(names.has(key), "The " + lang + " language file must name " + key);
            }
        }

        // Inside the fluid_pool structure, on its stone floor, so neighbouring tests and falls cannot move the mobs
        var cold = new BlockPos(1, 1, 1);
        var hot = new BlockPos(1, 1, 4);
        helper.setBlock(cold, BuiltInRegistries.BLOCK.getValue(Chemistry.id("gelid_cryotheum")));
        helper.setBlock(hot, BuiltInRegistries.BLOCK.getValue(Chemistry.id("blazing_pyrotheum")));
        var frozen = helper.spawn(EntityType.IRON_GOLEM, cold);
        var burnt = helper.spawn(EntityType.IRON_GOLEM, hot);
        var plasma = ResourceKey.create(Registries.DAMAGE_TYPE, Chemistry.id("blazing_pyrotheum"));
        // A mob in Blazing Pyrotheum also catches fire, so its last damage may be plain burning: check every damage
        var frozenBy = trackDamage(frozen);
        var burntBy = trackDamage(burnt);
        helper.succeedWhen(() -> {
            helper.assertTrue(frozen.getHealth() < frozen.getMaxHealth() && frozen.hasEffect(MobEffects.SLOWNESS),
                "Gelid Cryotheum must hurt and slow a mob in it");
            helper.assertTrue(frozenBy.contains(DamageTypes.FREEZE), "Gelid Cryotheum must freeze");
            helper.assertTrue(burntBy.contains(plasma), "Blazing Pyrotheum must burn with blazing plasma; took "
                + burntBy + ", alive " + burnt.isAlive() + " at " + helper.relativePos(burnt.blockPosition())
                + ", block " + helper.getBlockState(hot));
        });
    }

    /** The damage types each tracked entity has taken. */
    private static final Map<UUID, Set<ResourceKey<DamageType>>> DAMAGE_TAKEN = new ConcurrentHashMap<>();

    private static Set<ResourceKey<DamageType>> trackDamage(Entity entity) {
        return DAMAGE_TAKEN.computeIfAbsent(entity.getUUID(), uuid -> ConcurrentHashMap.newKeySet());
    }

    @SubscribeEvent
    public static void recordDamage(LivingDamageEvent.Post event) {
        var taken = DAMAGE_TAKEN.get(event.getEntity().getUUID());
        if (taken != null) {
            event.getSource().typeHolder().unwrapKey().ifPresent(taken::add);
        }
    }

    private static Identifier core(String path) {
        return Identifier.fromNamespaceAndPath(GtoceumCore.ID, path);
    }

    private static JsonObject readLang(String lang) {
        return readLang(GtoceumCore.ID, lang);
    }

    private static JsonObject readLang(String modId, String lang) {
        var path = "/assets/" + modId + "/lang/" + lang + ".json";
        var owner = modId.equals(Chemistry.ID) ? Chemistry.class : GtoceumCore.class;
        try (var stream = owner.getResourceAsStream(path)) {
            if (stream == null) {
                throw new IllegalStateException("Missing " + path);
            }
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // The pinned mods' pre-26.1 data files that LegacyDataFixes upgrades.
    private static void checkLegacyData(GameTestHelper helper, ServerLevel level) {
        var server = level.getServer();
        ReplacementRecipes.check(helper);
        if (ModList.get().isLoaded("world_of_silence")) {
            var recipes = server.getRecipeManager();
            helper.assertFalse(recipes.byKey(ResourceKey.create(Registries.RECIPE,
                    Identifier.parse("world_of_silence:dimension_changer_recipe"))).isPresent(),
                    "Dimension Changer crafting must stay disabled");
            helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE,
                    Identifier.parse("world_of_silence:warden_hearth"))).isPresent(),
                    "Sculk Flint and Steel must remain craftable");
        }
    }

    // Reloads the datapacks as /reload does, and checks that the reload completes.
    private static void checkReload(GameTestHelper helper) {
        if (!Boolean.getBoolean("gtoceum.smoke.reload")) {
            helper.succeed();
            return;
        }
        var cell = ChemistryOrderTest.place(helper, new BlockPos(1, 2, 1));
        helper.runAfterDelay(2, () -> reloadWithPaidOrder(helper, cell));
    }

    private static void reloadWithPaidOrder(GameTestHelper helper, SimpleTieredMachine cell) {
        var server = helper.getLevel().getServer();
        var key = ResourceKey.create(Registries.RECIPE, core("assembly_line/electric_motor_luv"));
        var beforeSalvage = GeneratedRecipeTest.salvageIds(server.getRecipeManager().recipeMap());
        var oldMotor = (GTRecipe) server.getRecipeManager().byKey(key).orElseThrow().value();
        var previous = ResearchTemplate.templates(server.getRecipeManager().recipeMap())
                .filter(r -> r.recipeType == GTORecipeTypes.SUPRACHRONAL_ASSEMBLY_LINE_RECIPES.get())
                .map(r -> r.id).collect(java.util.stream.Collectors.toSet());
        var patterns = dev.gtoceum.core.ae.PatternLoadTest.beforeReload(helper);
        var paidChemistry = ChemistryOrderTest.beforeReload(helper, cell);
        RouteAudit.write(helper, "before");
        ChemistryCatalogTest.check(helper);
        CompletableFuture<Void> reload = server.reloadResources(server.getPackRepository().getSelectedIds());
        helper.startSequence().thenWaitUntil(() ->
                helper.assertTrue(reload.isDone(), "The datapack reload is still running")).thenExecute(() -> {
            Throwable failure = reload.handle((ignored, error) -> error).join();
            if (failure != null) {
                LOGGER.error("Datapack reload failed", failure);
                helper.fail("The datapack reload failed: " + failure);
            }
            RouteAudit.write(helper, "after");
            ChemistryCatalogTest.check(helper);
            paidChemistry.run();
            checkLegacyData(helper, helper.getLevel());
            var motor = (GTRecipe) server.getRecipeManager().byKey(key).orElseThrow().value();
            var entries = motor.recipeType.getDataStickEntry(oldMotor.id.toString());
            helper.assertTrue(ResearchTemplate.node(motor) != null && entries != null && entries.size() == 1 &&
                    entries.iterator().next() == motor, "A saved motor template must resolve only the current recipe");
            var supra = ResearchTemplate.templates(server.getRecipeManager().recipeMap())
                    .filter(recipe -> recipe.recipeType == GTORecipeTypes.SUPRACHRONAL_ASSEMBLY_LINE_RECIPES.get()).toList();
            helper.assertTrue(!previous.isEmpty() && supra.size() == previous.size() && supra.stream().allMatch(recipe -> {
                var matches = recipe.recipeType.getDataStickEntry(recipe.id.toString());
                return previous.contains(recipe.id) && matches != null && matches.size() == 1 &&
                        matches.iterator().next() == recipe;
            }), "All suprachronal templates must resolve to reloaded recipes");
            MaterialLootTest.check(helper);
            helper.assertTrue(!beforeSalvage.isEmpty() && beforeSalvage.equals(
                    GeneratedRecipeTest.salvageIds(server.getRecipeManager().recipeMap())), "Disassembly changed across reload");
            patterns.run();
            if (ModList.get().isLoaded("curios")) EquippedCells.afterReload(helper);
        }).thenSucceed();
    }

    private static void checkNanny(GameTestHelper helper, ServerLevel level) {
        helper.assertTrue(ModList.get().isLoaded("nanny"), "NaNny must load in the pack");
        var pig = helper.spawn(EntityType.PIG, BlockPos.ZERO);
        pig.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(2.0);
        pig.setAbsorptionAmount(2.0F);
        helper.assertTrue(pig.getAbsorptionAmount() == 2.0F, "The test entity must start with absorption");
        var damage = new LivingIncomingDamageEvent(pig, new DamageContainer(level.damageSources().generic(), Float.NaN));
        NeoForge.EVENT_BUS.post(damage);
        helper.assertTrue(damage.isCanceled(), "NaNny must cancel incoming NaN damage");
        helper.assertTrue(pig.getAbsorptionAmount() == 0.0F, "NaNny must clear absorption after invalid damage");

        var invalidHeal = new LivingHealEvent(pig, Float.NaN);
        NeoForge.EVENT_BUS.post(invalidHeal);
        helper.assertTrue(invalidHeal.isCanceled(), "NaNny must cancel NaN healing");

        var normalHeal = new LivingHealEvent(pig, 1.0F);
        NeoForge.EVENT_BUS.post(normalHeal);
        helper.assertFalse(normalHeal.isCanceled(), "Normal healing must remain available");
    }

    private static void checkVanillaCraftingTable(GameTestHelper helper, ServerLevel level) {
        var key = ResourceKey.create(Registries.RECIPE, Identifier.withDefaultNamespace("crafting_table"));
        var recipe = level.getServer().getRecipeManager().byKey(key).orElseThrow();
        var planks = CraftingInput.of(2, 2, List.of(
            new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.OAK_PLANKS),
            new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.OAK_PLANKS)
        ));
        helper.assertTrue(recipe.value() instanceof CraftingRecipe craftingRecipe && craftingRecipe.matches(planks, level),
            "The vanilla crafting-table recipe must accept four planks");
    }

    private static List<Identifier> expectedIds(String property) {
        return Arrays.stream(System.getProperty(property, "").split(","))
            .map(String::strip)
            .filter(id -> !id.isEmpty())
            .map(Identifier::parse)
            .toList();
    }
}
