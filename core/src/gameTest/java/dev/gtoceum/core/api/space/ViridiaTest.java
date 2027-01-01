// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.google.gson.JsonParser;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.utils.GTUtil;
import com.mojang.serialization.JsonOps;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

final class ViridiaTest {
    private static final Map<String, Integer> WATER = Map.of(
            "beach", 1000, "lukewarm_ocean", 1000, "deep_lukewarm_ocean", 1000, "warm_river", 1000,
            "orchid_swamp", 800, "blooming_valley", 250, "cloud_forest", 250, "yosemite_lowlands", 250);

    static void check(GameTestHelper h, boolean terralith) {
        var level = h.getLevel();
        var server = level.getServer();
        var log = wood("log");
        var leaves = wood("leaves");
        var planks = wood("planks");
        var sapling = (SaplingBlock) wood("sapling");
        h.assertTrue(log.defaultBlockState().is(BlockTags.PREVENTS_NEARBY_LEAF_DECAY)
                        && planks.defaultBlockState().is(BlockTags.PLANKS)
                        && leaves.defaultBlockState().is(BlockTags.LEAVES)
                        && sapling.defaultBlockState().is(BlockTags.SAPLINGS), "Viridia wood tags");

        var grid = CraftingInput.of(1, 1, List.of(new ItemStack(log)));
        var recipes = server.getRecipeManager();
        var boards = recipes.getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow().value().assemble(grid);
        h.assertTrue(boards.is(planks.asItem()) && boards.getCount() == 4, "One Viridia log makes four planks");
        var incubators = level.recipeAccess().recipeMap().byType(GTORecipeTypes.INCUBATOR_RECIPES.get()).stream()
                .map(holder -> holder.value()).filter(recipe -> recipe.getInputContents(ItemRecipeCapability.CAP).stream()
                        .map(input -> ItemRecipeCapability.CAP.of(input.content()))
                        .anyMatch(input -> input.count() == 64 && Arrays.stream(SizedIngredientExtensions.getItems(input))
                                .anyMatch(stack -> stack.is(log.asItem())))).count();
        h.assertValueEqual(incubators, 2L, "Incubator recipes consuming 64 Viridia logs");

        grow(h, sapling, log, leaves);

        if (!terralith) return;
        // The flat GameTest preset omits planetary levels. Decode the active pack with the real registries.
        var registries = level.registryAccess();
        var world = SpaceBody.BARNARDA_C.surface().identifier();
        LevelStem stem;
        try (var in = server.getResourceManager().openAsReader(world.withPrefix("dimension/").withSuffix(".json"))) {
            stem = LevelStem.CODEC.parse(registries.createSerializationContext(JsonOps.INSTANCE),
                    JsonParser.parseReader(in)).getOrThrow();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        var settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS)
                .getOrThrow(ResourceKey.create(Registries.NOISE_SETTINGS, world)).value();
        h.assertTrue(!settings.oreVeinsEnabled() && settings.seaLevel() == 63, "Viridia geology");
        var gen = stem.generator();
        var random = RandomState.create(settings, registries.lookupOrThrow(Registries.NOISE), 271828L);
        h.assertTrue(gen.createState(registries.lookupOrThrow(Registries.STRUCTURE_SET), random, 271828L)
                .possibleStructureSets().isEmpty(), "No Viridia structures");
        var biomes = gen.getBiomeSource().possibleBiomes();
        h.assertValueEqual(biomes.size(), WATER.size(), "Viridia biome count");
        for (var biome : biomes) {
            var key = biome.unwrapKey().orElseThrow().identifier();
            String name = key.getPath().substring("viridia/".length());
            h.assertTrue(key.equals(GtoceumCore.id("viridia/" + name)) && WATER.containsKey(name)
                    && GTUtil.getPumpBiomeModifier(biome) == WATER.get(name), "Water yield in " + key);
            var features = biome.value().getGenerationSettings().features().stream().flatMap(set -> set.stream())
                    .map(holder -> holder.unwrapKey().orElseThrow().identifier().toString()).toList();
            h.assertTrue(features.contains("gtoceum_core:viridia/oaks") == name.equals("yosemite_lowlands")
                    && !features.contains("terralith:yosemite/oaks"), "Local lowland trees in " + key);
            h.assertTrue(features.stream().noneMatch(id -> id.contains("monster_room") || id.contains("boss_dungeon")
                    || id.contains("rogue_spawner") || id.startsWith("minecraft:ore_")), "Unwanted features in " + key);
        }
        var trees = registries.lookupOrThrow(Registries.CONFIGURED_FEATURE);
        for (String tree : List.of("oak", "oak_mega")) {
            for (boolean local : List.of(false, true)) {
                var id = local ? GtoceumCore.id("viridia/" + tree) : Identifier.parse("terralith:yosemite/" + tree);
                var entry = trees.getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, id)).value();
                var config = (TreeConfiguration) entry.config();
                h.assertTrue(config.trunkProvider.getState(level, level.getRandom(), BlockPos.ZERO).is(local ? log : Blocks.OAK_LOG)
                        && config.foliageProvider.getState(level, level.getRandom(), BlockPos.ZERO).is(local ? leaves : Blocks.OAK_LEAVES),
                        "Independent tree palette " + id);
            }
        }
    }

    private static void grow(GameTestHelper h, SaplingBlock sapling, Block log, Block leaves) {
        var level = h.getLevel();
        var at = h.absolutePos(BlockPos.ZERO).above(48);
        var ground = level.getBlockState(at.below());
        try {
            level.setBlock(at.below(), Blocks.DIRT.defaultBlockState(), 2);
            var mature = sapling.defaultBlockState().setValue(BlockStateProperties.STAGE, 1);
            level.setBlock(at, mature, 2);
            sapling.advanceTree(level, at, mature, RandomSource.create(271828L));
            h.assertTrue(level.getBlockState(at).is(log) && level.getBlockState(at.above(6)).is(log), "Regrown Viridia tree");
            var crown = BlockPos.betweenClosedStream(at.offset(-3, 4, -3), at.offset(3, 11, 3))
                    .filter(pos -> level.getBlockState(pos).is(leaves)).findFirst().orElseThrow().immutable();
            var state = level.getBlockState(crown);
            h.assertTrue(!state.getValue(BlockStateProperties.PERSISTENT) && !state.getValue(BlockStateProperties.WATERLOGGED)
                            && state.getValue(BlockStateProperties.DISTANCE) < 7, "Tree-grown leaves connected to the trunk");
            var drops = Block.getDrops(state, level, crown, null, null, new ItemStack(Items.SHEARS));
            h.assertTrue(drops.size() == 1 && drops.getFirst().is(leaves.asItem()), "Shears recover Viridia leaves");
        } finally {
            level.setBlock(at.below(), ground, 2);
            for (var pos : BlockPos.betweenClosed(at.offset(-3, 0, -3), at.offset(3, 11, 3))) {
                var state = level.getBlockState(pos);
                if (state.is(log) || state.is(leaves) || state.is(sapling)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    private static Block wood(String part) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.parse("stellaris_far_orbits:barnarda_c_" + part));
    }
}
