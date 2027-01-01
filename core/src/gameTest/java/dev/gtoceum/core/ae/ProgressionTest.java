// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import appeng.api.AECapabilities;
import appeng.api.upgrades.Upgrades;
import appeng.api.util.AEColor;
import appeng.block.misc.SuspiciousSkyStoneBlock;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.items.parts.PartItem;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.common.recipe.condition.DimensionCondition;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.machine.multiblock.electric.voidseries.VoidTransporterMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

final class ProgressionTest {
    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElseThrow();
    }

    static void addons(GameTestHelper helper) {
        var mods = ModList.get();
        var level = helper.getLevel();
        var pos = new BlockPos(2, 2, 2);
        if (mods.isLoaded("extendedae")) {
            var provider = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("extendedae:ex_pattern_provider"))
                    .orElseThrow();
            helper.setBlock(pos, provider);
            var at = helper.absolutePos(pos);
            boolean blockStorage = level.getCapability(AECapabilities.ME_STORAGE, at, Direction.UP) != null;
            boolean blockInv = level.getCapability(AECapabilities.GENERIC_INTERNAL_INV, at, Direction.UP) != null;
            var partPos = pos.east();
            helper.setBlock(partPos, AEBlocks.CABLE_BUS.block());
            var bus = (CableBusBlockEntity) level.getBlockEntity(helper.absolutePos(partPos));
            bus.addPart(AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT), null, null);
            var part = (PartItem<?>) item("extendedae:ex_pattern_provider_part");
            helper.assertTrue(bus.addPart(part, Direction.UP, null) != null, "Extended pattern provider placement");
            boolean partStorage = level.getCapability(AECapabilities.ME_STORAGE, bus.getBlockPos(), Direction.UP) != null;
            boolean partInv = level.getCapability(AECapabilities.GENERIC_INTERNAL_INV, bus.getBlockPos(), Direction.UP) != null;
            GtoceumCore.LOGGER.info("ExtendedAE provider ME storage block={} part={}, internal inventory block={} part={}",
                    blockStorage, partStorage, blockInv, partInv);
            helper.assertTrue(blockInv && partInv, "Missing pattern return inventory");
            helper.assertTrue(blockStorage && partStorage, "Missing ME provider return capability");
        }
        if (mods.isLoaded("ae2wtlib") && mods.isLoaded("ae2importexportcard")) {
            for (var id : new String[]{"ae2:wireless_terminal", "ae2:wireless_crafting_terminal",
                    "ae2wtlib:wireless_pattern_encoding_terminal", "ae2wtlib:wireless_pattern_access_terminal",
                    "ae2wtlib:wireless_universal_terminal", "extendedae:wireless_ex_pat",
                    "merequester:wireless_requester_terminal", "gtoceum_core:wireless_facility_terminal"}) {
                if (!mods.isLoaded(Identifier.parse(id).getNamespace())) continue;
                var terminal = item(id);
                int in = Upgrades.getMaxInstallable(item("ae2importexportcard:import_card"), terminal);
                int out = Upgrades.getMaxInstallable(item("ae2importexportcard:export_card"), terminal);
                int quantum = Upgrades.getMaxInstallable(item("ae2wtlib:quantum_bridge_card"), terminal);
                GtoceumCore.LOGGER.info("Wireless upgrades {} import={} export={} quantum={}", id, in, out, quantum);
                if (id.equals("ae2wtlib:wireless_universal_terminal")) {
                    helper.assertTrue(in > 0 && out > 0 && quantum > 0, "Universal terminal upgrade support");
                }
            }
        }
        if (CoreAE.QUEST != null) DetectorTest.rollback(helper);
        if (mods.isLoaded("ae2importexportcard")) CardCraftingTest.check(helper);
        if (CoreAE.hasWirelessPages()) WirelessPageTest.check(helper);
        if (mods.isLoaded("extendedae")) {
            helper.assertTrue(!BuiltInRegistries.ITEM.containsKey(CoreAE.id("infinite_resource_provider")),
                    "Infinite Resource Provider must be absent");
            for (var id : List.of("extendedae:infinity_water_cell", "extendedae:infinity_cobblestone_cell",
                    "extendedae:ex_drive", "extendedae:drive_upgrade")) {
                helper.assertTrue(BuiltInRegistries.ITEM.containsKey(Identifier.parse(id)), "Missing creative item " + id);
            }
            for (var color : net.minecraft.world.item.DyeColor.values()) {
                var id = CoreAE.id("infinity_" + color.getName() + "_concrete_cell");
                helper.assertTrue(!BuiltInRegistries.ITEM.containsKey(id), id + " must be absent");
            }
            ProviderReturnTest.check(helper, pos);
        }
        else helper.succeed();
    }

    static void archaeology(GameTestHelper helper) {
        for (var name : List.of("ancient_certus", "ancient_sky_stone")) {
            helper.assertTrue(BuiltInRegistries.FEATURE.containsKey(Identifier.parse("gregtech_mineralogy:" + name))
                    && !BuiltInRegistries.FEATURE.containsKey(CoreAE.id(name)), "Mineralogy feature " + name);
        }
        var level = helper.getLevel();
        var pos = new BlockPos(2, 2, 2);
        var absolute = helper.absolutePos(pos);
        var player = FakePlayerFactory.getMinecraft(level);
        var brush = new ItemStack(Items.BRUSH);
        var params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, player)
                .withParameter(LootContextParams.ORIGIN, absolute.getCenter())
                .withParameter(LootContextParams.TOOL, brush).create(LootContextParamSets.ARCHAEOLOGY);
        var table = level.getServer().reloadableRegistries().getLootTable(SuspiciousSkyStoneBlock.LOOT_TABLE);
        var rewards = new HashSet<Item>();
        for (int i = 1; i <= 256; i++) {
            var loot = table.getRandomItems(params, i);
            helper.assertTrue(loot.size() == 1 && loot.getFirst().getCount() == 1, "Expected one archaeology reward");
            rewards.add(loot.getFirst().getItem());
        }
        helper.assertTrue(rewards.equals(Set.of(AEItems.LOGIC_PROCESSOR_PRESS.asItem(),
                AEItems.ENGINEERING_PROCESSOR_PRESS.asItem(), AEItems.CALCULATION_PROCESSOR_PRESS.asItem(),
                AEItems.SILICON_PRESS.asItem(), AEItems.FLUIX_UPGRADE_SMITHING_TEMPLATE.asItem(),
                AEItems.CERTUS_QUARTZ_CRYSTAL.asItem(), AEItems.FLUIX_CRYSTAL.asItem())), "Unexpected loot " + rewards);
        helper.setBlock(pos, AEBlocks.SUSPICIOUS_SKY_STONE.block());
        var entity = (BrushableBlockEntity) level.getBlockEntity(absolute);
        for (int i = 1; i <= 10; i++) entity.brush(level.getGameTime() + i * 20, level, player, Direction.UP, brush);
        helper.assertTrue(level.getBlockState(absolute).is(AEBlocks.SKY_STONE_BLOCK.block()), "Brushing failed");
        var structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
        var placement = (RandomSpreadStructurePlacement) structures.getValue(Identifier.parse("ae2:meteorite")).placement();
        for (int i = 0; i < 32; ++i) {
            var candidate = placement.getPotentialStructureChunk(level.getSeed(), i * 32, 0);
            helper.assertFalse(placement.isStructureChunk(level.getChunkSource().getGeneratorState(),
                    candidate.x(), candidate.z()), "Ordinary surface meteorites still generate");
        }
        helper.succeed();
    }

    static void recipes(GameTestHelper helper) {
        var manager = helper.getLevel().getServer().getRecipeManager();
        var checks = new HashSet<String>();
        var failures = new ArrayList<String>();
        for (var id : AEMaterials.RETIRED_RECIPES) {
            if (manager.byKey(ResourceKey.create(Registries.RECIPE, id)).isPresent()) failures.add("bypass " + id);
        }
        if (ModList.get().isLoaded("extendedae")) {
            var resources = helper.getLevel().getServer().getResourceManager();
            for (var path : List.of("recipe/assembler/ex_drive.json", "recipe/drive_upgrade.json",
                    "advancement/recipes/misc/drive_upgrade.json")) {
                if (resources.getResource(Identifier.fromNamespaceAndPath("extendedae", path)).isPresent())
                    failures.add("20-slot drive " + path);
            }
        }
        for (var path : List.of("shapeless/aesilicon", "macerator/silicon_dust")) {
            if (manager.byKey(ResourceKey.create(Registries.RECIPE, CoreAE.id(path))).isPresent())
                failures.add("obsolete " + path);
        }
        var silicon = TagKey.create(Registries.ITEM, Identifier.parse("c:silicon"));
        var storage = TagKey.create(Registries.ITEM, Identifier.parse("c:storage_blocks/silicon"));
        if (!item("gtceu:silicon_ingot").getDefaultInstance().is(silicon)
                || AEItems.SILICON.asItem() != item("gtceu:silicon_ingot")
                || BuiltInRegistries.ITEM.containsKey(Identifier.parse("ae2:silicon"))
                || !item("gtceu:silicon_block").getDefaultInstance().is(storage)) failures.add("silicon tags");
        var oldStorage = Identifier.parse("extendedae:silicon_block");
        if (BuiltInRegistries.ITEM.containsKey(oldStorage) || BuiltInRegistries.BLOCK.containsKey(oldStorage)) {
            failures.add("duplicate ExtendedAE silicon block");
        }
        AEProgression.replacements().forEach((original, replacement) -> {
            var id = Identifier.parse(original);
            if (!ModList.get().isLoaded(id.getNamespace())) return;
            checks.add(replacement);
            if (manager.byKey(ResourceKey.create(Registries.RECIPE, id)).isPresent()) failures.add("bypass " + id);
        });
        for (var path : new String[] {"shaped/ancient_reactor_core", "shaped/me_disk_box", "shaped/me_disk_storage",
                "shaped/me_2in1_terminal", "shaped/facility_terminal", "shaped/wireless_facility_management_terminal",
                "shaped/me_wireless_access_control", "shaped/tesseract_target_marker", "shapeless/pattern_wildcard",
                "shapeless/cell_pickup_card", "shapeless/cell_magnet_card", "shapeless/cell_restock_card",
                "shapeless/cell_deposit_card",
                "assembler/annihilation_core_better", "assembler/formation_core_better", "assembler/pattern_provider_better",
                "assembler/blank_pattern_less", "assembler/blank_pattern_better", "assembler/blank_pattern_best",
                "assembler/advanced_tesseract_generator", "assembler/me_storage_access_hatch", "assembler/me_cpu",
                "assembler/crafting_cpu_interface", "assembler/me_wildcard_pattern_buffer_v2",
                "assembler/me_catalyst_pattern_buffer_v2",
                "shaped/me_void_box", "assembler/me_export_buffer", "assembly_line/me_muffler_hatch",
                "assembler/me_tag_filter_stock_bus_part_machine", "assembler/me_tag_filter_stock_hatch_part_machine",
                "assembler/me_tag_filter_input_bus_part_machine", "assembler/me_tag_filter_input_hatch_part_machine",
                "assembly_line/me_requestable_input_bus_machine", "assembly_line/me_requestable_input_hatch_machine",
                "assembly_line/me_input_buffer_part_machine", "assembly_line/me_extend_pattern_buffer",
                "assembly_line/me_extend_pattern_buffer_ultra", "assembler/me_configurable_storage_access_hatch",
                "assembler/me_big_storage_access_hatch", "assembler/me_io_storage_access_hatch",
                "assembler/me_energy_substation", "assembler/me_energy_access_hatch",
                "shapeless/me_storage_access_hatch_replacer", "shapeless/me_bigint_storage_access_hatch_replacer",
                "shapeless/me_io_port_storage_access_hatch_replacer", "shapeless/ex_pattern_buffer_upgrader",
                "shapeless/ex_pattern_buffer_ultra_upgrader"}) checks.add(path);
        // The building worlds have their own collector and scrubber recipes.
        Map.of("gas_collector/flat", VoidTransporterMachine.FLAT, "gas_collector/void", VoidTransporterMachine.VOID,
                "air_scrubber/flat_scrubber", VoidTransporterMachine.FLAT,
                "air_scrubber/void_scrubber", VoidTransporterMachine.VOID).forEach((path, dimension) -> {
                    checks.add(path);
                    manager.byKey(ResourceKey.create(Registries.RECIPE, CoreAE.id(path))).ifPresent(holder -> {
                        if (((GTRecipe) holder.value()).conditions.stream().noneMatch(condition ->
                                condition instanceof DimensionCondition only && only.getDimension() == dimension))
                            failures.add(path + " in every dimension");
                    });
                });
        int tier = 0;
        for (int size : new int[] {1, 4, 16, 64, 256}) {
            checks.add("assembler/cell_component_" + size + "m");
            checks.add("assembler/t" + ++tier + "_me_storage_core");
            checks.add("assembler/t" + tier + "_crafting_storage_core");
        }
        if (CoreAE.QUEST != null) checks.add("shaped/quest_ae_detector");
        for (String suffix : List.of("ii", "iii", "iv", "v")) checks.add("shaped/speed_card_" + suffix);
        checks.add("shaped/exchange_storage_monitor");
        checks.add("shaped/me_pattern_content_sort_machine");
        for (var block : CoreAE.INTERFACES) {
            checks.add("shaped/" + block.getId().getPath());
            checks.add("shapeless/" + block.getId().getPath() + "_part");
            checks.add("shapeless/" + block.getId().getPath() + "_from_part");
        }
        if (ModList.get().isLoaded("extendedae") && manager.byKey(ResourceKey.create(Registries.RECIPE,
                Identifier.parse("extendedae:assembler/vacuum_interface"))).isEmpty()) failures.add("missing vacuum interface");
        for (var path : checks) {
            var holder = manager.byKey(ResourceKey.create(Registries.RECIPE, CoreAE.id(path)));
            if (holder.isEmpty()) {
                failures.add("missing " + path);
            } else if (holder.get().value() instanceof GTRecipe recipe) {
                if (path.equals("assembler/drive") && recipe.getOutputContents(ItemRecipeCapability.CAP).stream()
                        .noneMatch(out -> ItemRecipeCapability.CAP.of(out.content()).ingredient()
                                .test(AEBlocks.DRIVE.stack()))) failures.add("missing standard ME drive output");
                var siliconPrint = path.equals("laser_engraver/printed_silicon");
                boolean takesPlate = false;
                for (var content : recipe.getInputContents(ItemRecipeCapability.CAP)) {
                    var ingredient = (SizedIngredient) content.content();
                    var items = SizedIngredientExtensions.getItems(ingredient);
                    if (items.length == 0 || items[0].is(Items.BARRIER)) failures.add(path + " " + ingredient);
                    if (siliconPrint) for (var input : items) {
                        if (input.is(item("gtceu:silicon_plate"))) takesPlate = true;
                        if (input.is(item("gtceu:silicon_ingot"))) failures.add("silicon ingot in the laser engraver");
                    }
                }
                if (siliconPrint && !takesPlate) failures.add("missing GT silicon plate");
            } else if (holder.get().value() instanceof ShapedRecipe shaped) {
                for (var ingredient : shaped.getIngredients()) {
                    if (ingredient.isPresent() && (SizedIngredientExtensions.hasNoItems(ingredient.get())
                            || ingredient.get().test(new ItemStack(Items.BARRIER)))) failures.add(path + " " + ingredient);
                }
            }
        }
        helper.assertTrue(failures.isEmpty(), "AE recipe failures " + failures);
        helper.succeed();
    }
}
