// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.block.MaterialBlock;
import dev.gtoceum.core.common.block.BlockMap;
import dev.gtoceum.core.common.building.BuildingBlocks;
import dev.gtoceum.core.common.building.BuildingSigns;
import dev.gtoceum.core.common.building.BuildingFamily;
import dev.gtoceum.core.common.building.BuildingFamily.Form;
import dev.gtoceum.core.common.building.QuarterSlabBlock;
import dev.gtoceum.core.common.building.VerticalSlabBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

final class BuildingBlocksTest {
    private static final TagKey<Block> QUARTERS = TagKey.create(Registries.BLOCK, GtoceumCore.id("quarter_slabs"));

    private BuildingBlocksTest() {}

    static void check(GameTestHelper h) {
        checkSources(h);
        var level = h.getLevel();
        var manager = level.getServer().getRecipeManager();
        var pos = h.absolutePos(new BlockPos(1, 1, 1));
        int count = 0;
        int cuts = 0;
        int crafts = 0;
        for (var entry : BuildingBlocks.entries()) {
            var block = entry.block();
            var item = block.asItem();
            var id = entry.id();
            h.assertTrue(BuiltInRegistries.BLOCK.getValue(id) == block && BuiltInRegistries.ITEM.getValue(id) == item &&
                    Block.byItem(item) == block, "Block and item for " + id);
            h.assertTrue(id.equals(item.components().get(DataComponents.ITEM_MODEL)), "Item model for " + id);
            var state = block.defaultBlockState();
            drops(h, state, pos, 1);
            switch (entry.form()) {
                case WALL -> h.assertTrue(state.is(BlockTags.WALLS), "Wall connection tag for " + id);
                case BUTTON -> h.assertTrue(state.is(BlockTags.BUTTONS), "Button tag for " + id);
                case PRESSURE_PLATE -> h.assertTrue(state.is(BlockTags.PRESSURE_PLATES), "Plate tag for " + id);
                case STAIRS -> h.assertTrue(state.is(BlockTags.STAIRS), "Stair tag for " + id);
                case SLAB -> {
                    h.assertTrue(state.is(BlockTags.SLABS), "Slab tag for " + id);
                    drops(h, state.setValue(SlabBlock.TYPE, SlabType.DOUBLE), pos, 2);
                }
                case VERTICAL_SLAB -> drops(h, state.setValue(VerticalSlabBlock.DOUBLE, true), pos, 2);
                case QUARTER_SLAB -> h.assertTrue(block instanceof QuarterSlabBlock && state.is(QUARTERS),
                        "Quarter slab tag and behavior for " + id);
                case SIGN, HANGING_SIGN -> {
                    var type = entry.form() == Form.SIGN ? BlockEntityType.SIGN : BlockEntityType.HANGING_SIGN;
                    var wall = BuiltInRegistries.BLOCK.getValue(BuildingSigns.wallId(entry));
                    h.assertTrue(type.isValid(state) && type.isValid(wall.defaultBlockState()) && wall.asItem() == item,
                            "Both sign placements for " + id);
                    drops(h, wall.defaultBlockState(), pos, 1);
                }
                case SHELF -> h.assertTrue(BlockEntityType.SHELF.isValid(state), "Shelf inventory for " + id);
                default -> {}
            }
            if (entry.form() == Form.LOG || entry.form() == Form.BARK) {
                h.assertTrue(state.is(BlockTags.PREVENTS_NEARBY_LEAF_DECAY), "Leaf support for " + id);
            }
            if (entry.form() == Form.LOG || entry.form() == Form.BARK && id.getPath().startsWith("stripped_")) {
                var bark = entry.form() == Form.LOG ? entry.source() : find(id.getPath().substring("stripped_".length()));
                var strip = BuiltInRegistries.BLOCK.wrapAsHolder(bark).getData(NeoForgeDataMaps.STRIPPABLES);
                h.assertTrue(strip != null && strip.strippedBlock() == block, "Axe stripping for " + id);
            }
            if (entry.source() == Blocks.REDSTONE_BLOCK) {
                for (var variant : block.getStateDefinition().getPossibleStates()) {
                    for (var side : Direction.values()) {
                        h.assertTrue(variant.isSignalSource() && variant.getSignal(level, pos, side) == 15,
                                "Constant redstone output for " + variant);
                    }
                }
            }
            if (entry.source() instanceof WeatheringCopper copper) {
                var waxed = HoneycombItem.getWaxed(state).orElseThrow();
                h.assertTrue(waxed.is(find("waxed_" + id.getPath())) && !(waxed.getBlock() instanceof WeatheringCopper),
                        "Wax " + id);
                if (copper.getAge() != WeatheringCopper.WeatherState.OXIDIZED) {
                    var next = WeatheringCopper.getNext(block).orElseThrow();
                    h.assertTrue(WeatheringCopper.getPrevious(next).orElseThrow() == block, "Scrape " + id);
                }
            }
            var input = entry.form() != Form.BLOCK && entry.family().forms().contains(Form.BLOCK)
                    ? entry.family().id(Form.BLOCK) : entry.family().source();
            h.assertTrue(BuiltInRegistries.ITEM.containsKey(input), "No source item for " + id);
            var recipeId = id.withPrefix("building/");
            var recipe = manager.byKey(ResourceKey.create(Registries.RECIPE, recipeId)).orElseThrow(
                    () -> new IllegalStateException("Missing recipe " + recipeId)).value();
            if (recipe instanceof StonecutterRecipe cutting) {
                var in = new SingleRecipeInput(new ItemStack(BuiltInRegistries.ITEM.getValue(input)));
                var result = cutting.assemble(in);
                int amount = switch (entry.form()) {
                    case SLAB, VERTICAL_SLAB -> 2;
                    case QUARTER_SLAB -> 4;
                    default -> 1;
                };
                h.assertTrue(cutting.matches(in, level) && result.is(item) && result.getCount() == amount,
                        "One-way cut " + recipeId);
                ++cuts;
            } else {
                h.assertTrue(recipe.getType() == RecipeType.CRAFTING, "No machine route for " + id);
                var wood = new ItemStack(BuiltInRegistries.ITEM.getValue(input));
                var stick = new ItemStack(Items.STICK);
                var in = switch (entry.form()) {
                    case DOOR -> CraftingInput.of(2, 3, List.of(wood, wood, wood, wood, wood, wood));
                    case HANGING_SIGN -> {
                        var logId = entry.family().name().equals("archwood")
                                ? Identifier.parse("ars_nouveau:stripped_blue_archwood_log")
                                : GtoceumCore.id("stripped_" + input.getPath().replace("_planks", "_log"));
                        var log = new ItemStack(BuiltInRegistries.ITEM.getValue(logId));
                        var chain = new ItemStack(Items.IRON_CHAIN);
                        yield CraftingInput.of(3, 3, List.of(chain, ItemStack.EMPTY, chain, log, log, log, log, log, log));
                    }
                    case BARK -> CraftingInput.of(2, 2, List.of(wood, wood, wood, wood));
                    case FENCE -> CraftingInput.of(3, 2, List.of(wood, stick, wood, wood, stick, wood));
                    case FENCE_GATE -> CraftingInput.of(3, 2, List.of(stick, wood, stick, stick, wood, stick));
                    default -> throw new IllegalStateException("Unexpected crafting recipe " + id);
                };
                var match = manager.getRecipeFor(RecipeType.CRAFTING, in, level).orElseThrow();
                var result = match.value().assemble(in);
                int amount = entry.form() == Form.FENCE_GATE ? 1 : entry.form() == Form.HANGING_SIGN ? 6 : 3;
                h.assertTrue(match.id().identifier().equals(recipeId) && result.is(item) && result.getCount() == amount,
                        "Crafting recipe shadowed or wrong output " + recipeId + " by " + match.id());
                ++crafts;
            }
            count++;
        }
        h.assertTrue(find("smooth_stone_stairs") != Blocks.AIR && find("smooth_stone_wall") != Blocks.AIR,
                "Vanilla building families present");
        h.assertTrue(!BuiltInRegistries.BLOCK.containsKey(GtoceumCore.id("smooth_stone_slab")),
                "Keep the original smooth stone slab");
        woodcutting(h);
        glass(h, pos);
        verticalSlabs(h, pos);
        quarterSlabs(h, pos);
        waterAndFire(h, pos);
        furnace(h, pos, "oak_vertical_slab", 150);
        furnace(h, pos, "oak_quarter_slab", 100);
        copperControls(h, pos);
        var wall = find("stone_wall");
        for (var state : Blocks.COBBLESTONE_WALL.getStateDefinition().getPossibleStates()) {
            var copy = wall.withPropertiesOf(state);
            h.assertTrue(Shapes.equal(state.getShape(level, pos), copy.getShape(level, pos)) &&
                    Shapes.equal(state.getCollisionShape(level, pos), copy.getCollisionShape(level, pos)),
                    "Wall geometry for " + copy);
        }
        GtoceumCore.LOGGER.info("Checked {} building blocks, their items, drops, {} cutting and {} crafting recipes",
                count, cuts, crafts);
        h.succeed();
    }

    private static void drops(GameTestHelper h, BlockState state, BlockPos pos, int expected) {
        var stacks = Block.getDrops(state, h.getLevel(), pos, null);
        h.assertTrue(stacks.size() == 1 && stacks.getFirst().is(state.getBlock().asItem()) &&
                stacks.getFirst().getCount() == expected, "Self-drop x" + expected + " for " + state);
    }

    private static Block find(String name) {
        return BuiltInRegistries.BLOCK.getValue(GtoceumCore.id(name));
    }

    private static void woodcutting(GameTestHelper h) {
        var level = h.getLevel();
        var manager = level.getServer().getRecipeManager();
        var items = BuiltInRegistries.ITEM;
        int loaded = 0;
        for (var cut : BuildingFamily.WOODCUTS) {
            var key = ResourceKey.create(Registries.RECIPE, cut.recipeId());
            var recipe = manager.byKey(key);
            if (!items.containsKey(cut.input()) || !items.containsKey(cut.result())) {
                h.assertTrue(recipe.isEmpty(), "Skip missing wood materials for " + key);
                continue;
            }
            var name = cut.result().getPath();
            h.assertTrue(!name.endsWith("_planks") && !name.endsWith("_hanging_sign") &&
                    !name.endsWith("_door") && !name.endsWith("_fence_gate"), "Protected wood recipe " + key);
            var input = new SingleRecipeInput(new ItemStack(items.getValue(cut.input())));
            var result = items.getValue(cut.result());
            var cutting = (StonecutterRecipe) recipe.orElseThrow(() -> new IllegalStateException("Missing " + key)).value();
            var stack = cutting.assemble(input);
            h.assertTrue(cutting.matches(input, level) && stack.is(result) && stack.getCount() == cut.count(),
                    "Wood cut " + key);
            var matches = manager.stonecutterRecipes().selectByInput(input.item()).entries().stream()
                    .map(entry -> entry.recipe().recipe().orElseThrow())
                    .filter(holder -> holder.value().assemble(input).is(result)).map(holder -> holder.id()).toList();
            h.assertTrue(matches.equals(List.of(key)), "Stonecutter should show " + key + " once, got " + matches);
            ++loaded;
        }
        h.assertTrue(loaded > 0, "Woodcuts available for vanilla wood");
        GtoceumCore.LOGGER.info("Checked {} additional wood recipes in the stonecutter menu", loaded);
    }

    private static void furnace(GameTestHelper h, BlockPos pos, String name, int ticks) {
        var level = h.getLevel();
        var previous = level.getBlockState(pos);
        level.setBlock(pos, Blocks.FURNACE.defaultBlockState(), Block.UPDATE_CLIENTS);
        var furnace = (FurnaceBlockEntity) level.getBlockEntity(pos);
        try {
            var fuel = new ItemStack(find(name), 2);
            h.assertTrue(furnace.canPlaceItem(1, fuel)
                    && !furnace.canPlaceItem(1, new ItemStack(find("warped_quarter_slab")))
                    && !furnace.canPlaceItem(1, new ItemStack(find("stone_vertical_slab"))), "Fuel slot for " + name);
            furnace.setItem(0, new ItemStack(Items.POTATO));
            furnace.setItem(1, fuel);
            for (int tick = 1; tick <= 200; tick++) {
                AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
                h.assertTrue(furnace.getItem(1).getCount() == (tick <= ticks ? 1 : 0),
                        "Fuel consumption at tick " + tick + " for " + name);
            }
            h.assertTrue(furnace.getItem(2).is(Items.BAKED_POTATO), "Cook a potato with two " + name);
        } finally {
            furnace.clearContent();
            level.setBlock(pos, previous, Block.UPDATE_CLIENTS);
        }
    }

    private static void waterAndFire(GameTestHelper h, BlockPos pos) {
        var level = h.getLevel();
        int waterloggable = 0, combustible = 0, spreading = 0;
        var fuels = new EnumMap<Form, Map<Integer, Integer>>(Form.class);
        for (var entry : BuildingBlocks.entries()) {
            var state = entry.block().defaultBlockState();
            var material = entry.source().defaultBlockState();
            var face = Direction.UP;
            var id = entry.id();
            int ticks = new ItemStack(entry.block()).getBurnTime(RecipeType.SMELTING, level.fuelValues());
            if (ticks > 0) fuels.computeIfAbsent(entry.form(), key -> new TreeMap<>()).merge(ticks, 1, Integer::sum);
            if (entry.form() == Form.VERTICAL_SLAB || entry.form() == Form.QUARTER_SLAB) {
                var slabId = entry.family().woodenSlab();
                int expected = 0;
                if (slabId != null) {
                    var slab = new ItemStack(BuiltInRegistries.ITEM.getValue(slabId));
                    h.assertTrue(!slab.isEmpty() && Block.byItem(slab.getItem()) instanceof SlabBlock,
                            "Horizontal wood slab " + slabId + " for " + id);
                    if (!slab.is(ItemTags.NON_FLAMMABLE_WOOD)) {
                        expected = slab.getBurnTime(RecipeType.SMELTING, level.fuelValues());
                        if (entry.form() == Form.QUARTER_SLAB && expected > 0) expected = 100;
                    }
                }
                h.assertTrue(ticks == expected, "Fuel for " + id + ": expected " + expected + ", got " + ticks);
            }
            if (entry.source() == Blocks.NETHER_BRICKS && entry.form() == Form.FENCE_GATE) {
                h.assertTrue(state.is(BlockTags.FENCE_GATES) && ticks == 0, "Nether brick gate connects without burning");
            }
            if (state.isFlammable(level, pos, face)) combustible++;
            if (state.getFireSpreadSpeed(level, pos, face) > 0) spreading++;
            switch (entry.form()) {
                case STAIRS, SLAB, VERTICAL_SLAB, QUARTER_SLAB, WALL, PANE, FENCE, SHELF -> {
                    h.assertTrue(entry.block() instanceof SimpleWaterloggedBlock &&
                            state.hasProperty(BlockStateProperties.WATERLOGGED), "Waterlogging for " + id);
                    var wet = state.setValue(BlockStateProperties.WATERLOGGED, true);
                    h.assertTrue(wet.getFluidState().is(Fluids.WATER) && !wet.isFlammable(level, pos, face)
                            && wet.getFlammability(level, pos, face) == 0 && wet.getFireSpreadSpeed(level, pos, face) == 0
                            && !wet.ignitedByLava(level, pos, face), "Water suppresses fire for " + id);
                    ++waterloggable;
                }
                default -> {}
            }
            // Controls, signs and doors follow the corresponding vanilla blocks.
            if (EnumSet.of(Form.BUTTON, Form.PRESSURE_PLATE, Form.SIGN, Form.HANGING_SIGN, Form.DOOR,
                    Form.TRAPDOOR).contains(entry.form())) continue;
            h.assertTrue(state.isFlammable(level, pos, face) == material.isFlammable(level, pos, face)
                    && state.getFlammability(level, pos, face) == material.getFlammability(level, pos, face)
                    && state.getFireSpreadSpeed(level, pos, face) == material.getFireSpreadSpeed(level, pos, face),
                    "Dry fire behavior for " + id);
        }
        for (String wood : List.of("oak", "bamboo_mosaic", "crimson", "warped")) {
            boolean burns = wood.equals("oak") || wood.equals("bamboo_mosaic");
            var vertical = new ItemStack(find(wood + "_vertical_slab"));
            var quarter = new ItemStack(find(wood + "_quarter_slab"));
            h.assertTrue(vertical.getBurnTime(RecipeType.SMELTING, level.fuelValues()) == (burns ? 150 : 0) &&
                    quarter.getBurnTime(RecipeType.SMELTING, level.fuelValues()) == (burns ? 100 : 0),
                    "Wood fuel times for " + wood);
        }
        var previous = level.getBlockState(pos);
        var fire = (FireBlock) Blocks.FIRE;
        try {
            for (var name : List.of("oak_vertical_slab", "oak_quarter_slab", "white_wool_stairs", "white_wool_slab",
                    "hay_wall", "coal_quarter_slab", "dried_kelp_slab", "stone_wall", "crimson_wall", "warped_quarter_slab")) {
                var block = find(name);
                boolean burns = !name.equals("stone_wall") && !name.equals("crimson_wall") && !name.equals("warped_quarter_slab");
                var dry = block.defaultBlockState();
                level.setBlock(pos, dry, Block.UPDATE_CLIENTS);
                var container = (SimpleWaterloggedBlock) block;
                h.assertTrue(fire.canCatchFire(level, pos, Direction.NORTH) == burns, "Dry " + name);
                h.assertTrue(container.placeLiquid(level, pos, dry, Fluids.WATER.getSource(false)), "Fill " + name);
                var wet = level.getBlockState(pos);
                h.assertTrue(wet.getFluidState().is(Fluids.WATER) && !fire.canCatchFire(level, pos, Direction.NORTH)
                        && wet.getFireSpreadSpeed(level, pos, Direction.NORTH) == 0, "Wet " + name);
                h.assertTrue(container.pickupBlock(null, level, pos, wet).is(Items.WATER_BUCKET)
                        && level.getFluidState(pos).isEmpty() && fire.canCatchFire(level, pos, Direction.NORTH) == burns,
                        "Drain " + name);
            }
        } finally {
            level.setBlock(pos, previous, Block.UPDATE_CLIENTS);
        }
        GtoceumCore.LOGGER.info("Building materials: {} waterloggable, {} flammable, {} spread fire, fuel ticks by form {}",
                waterloggable, combustible, spreading, fuels);
    }

    private static void glass(GameTestHelper h, BlockPos pos) {
        var glass = find("chromatic_glass_block");
        var state = glass.defaultBlockState();
        var level = h.getLevel();
        h.assertTrue(glass instanceof MaterialBlock && state.propagatesSkylightDown() &&
                state.getLightDampening() == 0 && !state.canOcclude() && !state.isSolidRender() &&
                !state.isSuffocating(level, pos) && !state.isRedstoneConductor(level, pos) &&
                state.skipRendering(state, Direction.EAST) && state.isCollisionShapeFullBlock(level, pos),
                "Chromatic glass keeps its GT material and collision, with clear glass lighting");
        checkPlate(h, pos, "gtceu:glass_plate", "minecraft:glass_pane");
        checkPlate(h, pos, "gtoceum_core:chromatic_glass_plate", "gtoceum_core:chromatic_glass_pane");
        for (var material : List.of("elf_glass", "mana_glass")) {
            var pane = "botania:" + material + "_pane";
            if (BuiltInRegistries.BLOCK.containsKey(Identifier.parse(pane))) {
                checkPlate(h, pos, "gtoceum_core:" + material + "_plate", pane);
            }
        }
        int families = 0;
        int shapes = 0;
        for (var family : BuildingFamily.load()) {
            if (!family.glass()) continue;
            var source = family.source();
            if (!BuiltInRegistries.BLOCK.containsKey(source)) continue;
            var needed = EnumSet.of(Form.STAIRS, Form.SLAB, Form.VERTICAL_SLAB, Form.QUARTER_SLAB, Form.WALL, Form.PANE);
            if (!family.forms().contains(Form.PANE)) {
                var existing = source.withPath(source.getPath().equals("bifrost_perm") ? "bifrost_pane" : source.getPath() + "_pane");
                h.assertTrue(BuiltInRegistries.BLOCK.containsKey(existing), "Existing pane for " + source);
                needed.remove(Form.PANE);
            }
            h.assertTrue(needed.equals(EnumSet.copyOf(family.forms())), "Complete glass family " + source);
            families++;
        }
        var paneTag = TagKey.create(Registries.BLOCK, Identifier.parse("c:glass_panes"));
        var paneIngredient = TagKey.create(Registries.ITEM, paneTag.location());
        for (var entry : BuildingBlocks.entries()) {
            if (!entry.family().glass()) continue;
            var block = entry.block();
            if (entry.form() == Form.PANE) {
                h.assertTrue(block instanceof IronBarsBlock pane && block.defaultBlockState().is(paneTag) &&
                                pane.attachsTo(Blocks.GLASS_PANE.defaultBlockState(), false) &&
                                pane.attachsTo(block.defaultBlockState(), false),
                        "Pane geometry and tags for " + entry.id());
                boolean component = switch (BuiltInRegistries.BLOCK.getKey(entry.source()).toString()) {
                    case "minecraft:tinted_glass", "ae2:quartz_glass", "ae2:quartz_vibrant_glass" -> true;
                    default -> false;
                };
                h.assertTrue(new ItemStack(block).is(paneIngredient) == component,
                        "GT terminal and solar panel ingredients for " + entry.id());
            }
            h.assertTrue(!block.defaultBlockState().hasBlockEntity() &&
                    BlockMap.GLASSMAP.values().stream().noneMatch(value -> value.get() == block),
                    "Decorative glass cannot replace tiered casings: " + entry.id());
            boolean tinted = entry.source() == Blocks.TINTED_GLASS;
            for (var variant : block.getStateDefinition().getPossibleStates()) {
                if (!variant.getFluidState().isEmpty()) continue;
                h.assertTrue(!variant.canOcclude() && variant.propagatesSkylightDown() != tinted &&
                        variant.getLightDampening() == (tinted ? 15 : 0), "Glass lighting for " + variant);
            }
            shapes++;
        }
        GtoceumCore.LOGGER.info("Verified {} glass families, {} new shapes and independent plate / pane items", families, shapes);
    }

    private static void checkPlate(GameTestHelper h, BlockPos pos, String plateName, String paneName) {
        var pane = BuiltInRegistries.BLOCK.getOptional(Identifier.parse(paneName)).orElseThrow();
        var plate = BuiltInRegistries.ITEM.getOptional(Identifier.parse(plateName)).orElseThrow();
        h.assertTrue(Block.byItem(pane.asItem()) == pane && pane.asItem() != plate && Block.byItem(plate) == Blocks.AIR,
                "Independent items for " + plateName + " and " + paneName);
        h.assertTrue(Block.getDrops(pane.defaultBlockState(), h.getLevel(), pos, null).stream()
                        .noneMatch(drop -> drop.is(plate)), "No processing plate from " + paneName);
        var level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var hand = InteractionHand.MAIN_HAND;
        var held = player.getItemInHand(hand);
        var before = level.getBlockState(pos);
        var support = level.getBlockState(pos.below());
        var hit = new BlockHitResult(pos.getBottomCenter(), Direction.UP, pos.below(), false);
        try {
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            player.setItemInHand(hand, new ItemStack(plate));
            plate.useOn(new UseOnContext(player, hand, hit));
            h.assertTrue(level.isEmptyBlock(pos) && player.getItemInHand(hand).is(plate),
                    "The crafting plate must stay in hand: " + plateName);
            player.setItemInHand(hand, new ItemStack(pane));
            pane.asItem().useOn(new UseOnContext(player, hand, hit));
            h.assertTrue(level.getBlockState(pos).is(pane), "Window placement for " + paneName);
        } finally {
            player.setItemInHand(hand, held);
            level.setBlock(pos, before, Block.UPDATE_CLIENTS);
            level.setBlock(pos.below(), support, Block.UPDATE_CLIENTS);
        }
    }

    /** Check the finished registries independently of the order in which mods registered their blocks. */
    private static void checkSources(GameTestHelper h) {
        int expected = 0;
        for (var family : BuildingFamily.load()) {
            var name = family.name();
            h.assertTrue(!name.contains("red_nether_brick") && !name.contains("red_nether_tile")
                    && !name.contains("petrified_oak"), "Excluded legacy family " + name);
            h.assertTrue(!family.forms().contains(Form.STAIRS) || family.forms().contains(Form.QUARTER_SLAB),
                    "Quarter slab for every new stair family " + family.name());
            boolean available = BuiltInRegistries.BLOCK.containsKey(family.source());
            for (var form : family.forms()) {
                var id = family.id(form);
                h.assertTrue(BuiltInRegistries.BLOCK.containsKey(id) == available
                                && BuiltInRegistries.ITEM.containsKey(id) == available,
                        "Registration for " + id + " must follow the source registry " + family.source());
                if (available) expected++;
            }
        }
        h.assertTrue(expected == BuildingBlocks.entries().size(), "One entry for every available building form");
    }

    private static void copperControls(GameTestHelper h, BlockPos pos) {
        var level = h.getLevel();
        var before = level.getBlockState(pos);
        try {
            for (var suffix : List.of("_button", "_pressure_plate")) {
                var pressed = find("copper" + suffix).defaultBlockState().setValue(BlockStateProperties.POWERED, true);
                var aged = WeatheringCopper.getNext(pressed.getBlock()).orElseThrow().withPropertiesOf(pressed);
                var waxed = HoneycombItem.getWaxed(aged).orElseThrow();
                for (var state : List.of(pressed, aged, waxed)) {
                    level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                    h.assertTrue(state.getValue(BlockStateProperties.POWERED)
                            && level.getBlockTicks().hasScheduledTick(pos, state.getBlock()),
                            "Schedule a release after changing copper state " + state);
                }
            }
        } finally {
            level.setBlock(pos, before, Block.UPDATE_CLIENTS);
        }
    }

    private static void quarterSlabs(GameTestHelper h, BlockPos pos) {
        var level = h.getLevel();
        var piece = find("stone_quarter_slab");
        h.assertTrue(piece instanceof QuarterSlabBlock, "Existing stone stairs have a quarter slab");
        for (var state : piece.getStateDefinition().getPossibleStates()) {
            var shape = state.getShape(level, pos);
            var half = state.getValue(StairBlock.HALF);
            int eighths = switch (state.getValue(StairBlock.SHAPE)) {
                case STRAIGHT -> 2;
                case OUTER_LEFT, OUTER_RIGHT -> 1;
                case INNER_LEFT, INNER_RIGHT -> 3;
            };
            double volume = shape.toAabbs().stream().mapToDouble(b -> b.getXsize() * b.getYsize() * b.getZsize()).sum();
            h.assertTrue(volume == eighths / 8.0 && shape.min(Direction.Axis.Y) == (half == Half.BOTTOM ? 0 : 0.5)
                    && Shapes.equal(shape, state.getCollisionShape(level, pos)), "Tread geometry for " + state);
            drops(h, state, pos, 1);
        }
        var before = level.getBlockState(pos);
        var north = level.getBlockState(pos.north());
        var south = level.getBlockState(pos.south());
        try {
            for (var half : Half.values()) {
                level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
                var hit = new BlockHitResult(pos.getCenter(), half == Half.BOTTOM ? Direction.UP : Direction.DOWN, pos, false);
                var context = new BlockPlaceContext(level, null, InteractionHand.MAIN_HAND, new ItemStack(piece), hit);
                var straight = piece.getStateForPlacement(context);
                h.assertTrue(straight.getValue(StairBlock.HALF) == half && straight.getValue(StairBlock.WATERLOGGED)
                        && straight.getValue(StairBlock.FACING) == Direction.NORTH, "Waterlogged quarter slab " + half);
                level.setBlock(pos, straight, Block.UPDATE_CLIENTS);
                for (var shape : StairsShape.values()) {
                    if (shape == StairsShape.STRAIGHT) continue;
                    boolean outer = shape == StairsShape.OUTER_LEFT || shape == StairsShape.OUTER_RIGHT;
                    boolean left = shape == StairsShape.OUTER_LEFT || shape == StairsShape.INNER_LEFT;
                    var neighborPos = outer ? pos.north() : pos.south();
                    var neighbor = find("granite_quarter_slab").defaultBlockState()
                            .setValue(StairBlock.FACING, left ? Direction.WEST : Direction.EAST);
                    level.setBlock(neighborPos, neighbor.setValue(StairBlock.HALF, half), Block.UPDATE_ALL);
                    h.assertTrue(level.getBlockState(pos).getValue(StairBlock.SHAPE) == shape, "Joined " + half + " " + shape);
                    level.setBlock(neighborPos, Blocks.STONE_STAIRS.withPropertiesOf(neighbor).setValue(StairBlock.HALF, half),
                            Block.UPDATE_ALL);
                    h.assertTrue(level.getBlockState(pos).getValue(StairBlock.SHAPE) == shape, "Joined vanilla stair " + shape);
                    level.setBlock(neighborPos, neighbor.setValue(StairBlock.HALF, half == Half.TOP ? Half.BOTTOM : Half.TOP),
                            Block.UPDATE_ALL);
                    h.assertTrue(level.getBlockState(pos).getValue(StairBlock.SHAPE) == StairsShape.STRAIGHT,
                            "Separate opposite halves");
                    level.setBlock(neighborPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        } finally {
            level.setBlock(pos.north(), north, Block.UPDATE_CLIENTS);
            level.setBlock(pos.south(), south, Block.UPDATE_CLIENTS);
            level.setBlock(pos, before, Block.UPDATE_CLIENTS);
        }
    }

    private static void verticalSlabs(GameTestHelper h, BlockPos pos) {
        var level = h.getLevel();
        var slab = find("raw_iron_vertical_slab");
        var before = level.getBlockState(pos);
        try {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2);
                var hit = new BlockHitResult(pos.getCenter(), side, pos, false);
                var context = new BlockPlaceContext(level, null, InteractionHand.MAIN_HAND, new ItemStack(slab), hit);
                var first = slab.getStateForPlacement(context);
                h.assertTrue(first.getValue(VerticalSlabBlock.FACING) == side.getOpposite() &&
                        first.getValue(BlockStateProperties.WATERLOGGED), "Submerged vertical slab " + side);
                level.setBlock(pos, first, 2);
                var second = new BlockPlaceContext(level, null, InteractionHand.MAIN_HAND, new ItemStack(slab), hit);
                var both = slab.getStateForPlacement(second);
                h.assertTrue(second.replacingClickedOnBlock() && both.getValue(VerticalSlabBlock.DOUBLE) &&
                        both.getFluidState().isEmpty(), "Double vertical slab " + side);
            }
        } finally {
            level.setBlock(pos, before, 2);
        }
    }
}
