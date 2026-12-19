// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import com.hollingsworth.arsnouveau.common.block.LargeSourceJar;
import com.hollingsworth.arsnouveau.common.items.data.BlockFillContents;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.common.data.machines.MagicMultiblocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.api.block_entity.SpecialFlowerBlockEntity;
import velrondevs.botania.api.mana.ManaReceiver;
import velrondevs.botania.api.mana.spark.SparkUpgradeType;
import velrondevs.botania.common.block.block_entity.mana.ManaPoolBlockEntity;
import velrondevs.botania.common.entity.ManaSparkEntity;
import velrondevs.botania.registry.BotaniaBlocks;
import velrondevs.botania.registry.BotaniaFlowerBlocks;
import velrondevs.botania.registry.BotaniaItems;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The large and Laureril mana pools and source jars, and flowers inside multiblocks. */
public final class MagicStorageTest {
    private static final long UNIT = ManaPools.LARGE_CAPACITY;

    private MagicStorageTest() {}

    /** Pools place as a whole, merge, and split without making or losing mana. */
    public static void merging(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = site(helper, 90);
        var east = pos.east(3);
        var south = pos.south(3);
        var corner = pos.offset(3, 0, 3);
        helper.assertTrue(place(level, ManaPools.LARGE, pos.below(), Direction.UP), "The pool places on a block");
        for (var cell : LargeManaPool.cells(pos))
            helper.assertTrue(level.getBlockState(cell).is(ManaPools.LARGE), "The pool has nine cells");
        level.setBlockAndUpdate(east.north(), Blocks.STONE.defaultBlockState());
        helper.assertFalse(place(level, ManaPools.LARGE, pos.east(), Direction.EAST), "A pool needs space for all cells");
        helper.assertTrue(level.getBlockState(east).isAir(), "A refused pool places nothing");
        level.removeBlock(east.north(), false);

        var first = pool(level, pos);
        helper.assertValueEqual(first.capacity(), UNIT, "One unit's capacity");
        receiver(level, pos.offset(-1, 0, 1)).receiveMana(1_000_001);
        helper.assertValueEqual(first.storedMana(), 1_000_001L, "Mana sent to a corner reaches the pool");
        first.setColor(Optional.of(DyeColor.RED));
        first.onUsedByWand(null, ItemStack.EMPTY, Direction.UP);

        // Clicking any cell's side lines the new unit up.
        helper.assertTrue(place(level, ManaPools.LARGE, pos.offset(1, 0, 1), Direction.EAST), "The second unit places");
        helper.assertTrue(place(level, ManaPools.LARGE, pos.offset(-1, 0, 1), Direction.SOUTH), "The third unit places");
        helper.assertTrue(level.getBlockState(corner).isAir(), "The diagonal is still free");
        helper.startSequence().thenIdle(3).thenExecute(() -> {
            var other = pool(level, east);
            helper.assertTrue(other.group() == pool(level, pos).group() && other.group() == pool(level, south).group(),
                    "Aligned pools merge");
            helper.assertValueEqual(other.capacity(), 3 * UNIT, "Merged capacity");
            helper.assertValueEqual(other.storedMana(), 1_000_001L, "Merging keeps the mana");
            helper.assertTrue(other.isOutputtingPower() && other.getColor().equals(Optional.of(DyeColor.RED)),
                    "The filled pool decides color and direction");
            var edge = level.getBlockState(pos.offset(1, 0, 1));
            helper.assertTrue(edge.getValue(LargeManaPool.MERGED_X) && edge.getValue(LargeManaPool.MERGED_Z) &&
                    !edge.getValue(LargeManaPool.MERGED_CORNER), "The walls open, and a post fills the inner corner");
            helper.assertFalse(level.getBlockState(pos.offset(-1, 0, -1)).getValue(LargeManaPool.MERGED_X), "Outer walls stay");
            place(level, ManaPools.LARGE, east.south(), Direction.SOUTH);
        }).thenIdle(3).thenExecute(() -> {
            helper.assertValueEqual(pool(level, pos).group().units(), 4, "The fourth unit joins");
            helper.assertTrue(level.getBlockState(pos.offset(1, 0, 1)).getValue(LargeManaPool.MERGED_CORNER), "The post goes");

            var saved = pool(level, pos).saveWithFullMetadata(level.registryAccess());
            var loaded = new LargeManaPoolEntity(pos, level.getBlockState(pos));
            loaded.readPacketNBT(saved, level.registryAccess());
            helper.assertTrue(loaded.mana >= 250_000 && loaded.mana <= 250_001 && loaded.outputting &&
                    loaded.color == DyeColor.RED, "A unit saves its own share and the settings");

            level.destroyBlock(corner.offset(1, 0, 1), true);
            for (var cell : LargeManaPool.cells(corner))
                helper.assertTrue(level.getBlockState(cell).isAir(), "Breaking one cell takes the whole unit");
            helper.assertValueEqual(count(level, corner, ManaPools.LARGE), 1, "The unit drops one pool");
            long left = pool(level, pos).storedMana();
            helper.assertTrue(left == 1_000_001 - loadedShare(left), "The broken unit loses an even share, not " + left);
            helper.assertValueEqual(pool(level, pos).capacity(), 3 * UNIT, "The others stay merged");
            // Without the unit between them, the other two no longer touch.
            level.destroyBlock(pos, false);
            long east1 = pool(level, east).storedMana(), south1 = pool(level, south).storedMana();
            helper.assertTrue(pool(level, east).group() != pool(level, south).group() && Math.abs(east1 - south1) <= 1 &&
                    east1 + south1 <= left && east1 + south1 >= left * 2 / 3, "The rest splits evenly");
        }).thenIdle(3).thenExecute(() -> {
            helper.assertFalse(level.getBlockState(east.west()).getValue(LargeManaPool.MERGED_X), "Walls close again");
            pool(level, east).receiveMana(Integer.MAX_VALUE);
            helper.assertTrue(pool(level, east).isFull() && pool(level, east).comparatorLevel() == 15, "A pool fills up");
            clear(level, pos);
        }).thenSucceed();
    }

    /** 1,000,001 mana in four units: one of them has 250,001. */
    private static long loadedShare(long left) {
        return left == 750_000 ? 250_001 : 250_000;
    }

    /** Infusion, charging and sparks work nine times as fast as in one pool, and Laureril eight times again. */
    public static void working(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = site(helper, 100);
        var far = pos.offset(0, 0, 5);
        var small = pos.offset(-5, 0, 0);
        place(level, ManaPools.LARGE, pos.below(), Direction.UP);
        place(level, ManaPools.LARGE_LAURERIL, far.below(), Direction.UP);
        level.setBlockAndUpdate(small, ManaPools.LAURERIL.get().defaultBlockState());
        var target = spark(level, pos.offset(1, 0, -1), SparkUpgradeType.DOMINANT);
        var source = spark(level, far.offset(-1, 0, 1), SparkUpgradeType.NONE);
        long[] start = new long[2];
        helper.startSequence().thenIdle(3).thenExecute(() -> {
            var pool = pool(level, pos);
            helper.assertTrue(pool.getAttachedSpark() == target && pool(level, pos.offset(-1, 0, 1)).getAttachedSpark() == target,
                    "A spark on one cell belongs to the unit");
            helper.assertValueEqual(pool(level, far).capacity(), 8 * UNIT, "Laureril capacity");
            helper.assertTrue(pool(level, far).group() != pool.group(), "Different pools do not merge");

            // Diamonds: 10,000 mana each.
            pool.receiveMana(10_000 * 12);
            var diamonds = drop(level, pos.offset(1, 0, 1), new ItemStack(Items.DIAMOND, 16));
            var cell = pool(level, pos.offset(1, 0, 1));
            helper.assertFalse(pool.collideEntityItem(diamonds), "Only the cell under the item infuses it");
            helper.assertTrue(cell.collideEntityItem(diamonds), "The pool infuses diamonds");
            helper.assertTrue(diamonds.getItem().getCount() == 7 && pool.storedMana() == 30_000, "Nine items at once");
            cell.collideEntityItem(diamonds);
            helper.assertTrue(diamonds.getItem().getCount() == 4 && pool.storedMana() == 0, "Never more than the mana allows");
            helper.assertValueEqual(count(level, pos, BotaniaItems.manaDiamond), 12, "Every paid diamond comes out");
            diamonds.discard();

            var laureril = (ManaPoolBlockEntity) level.getBlockEntity(small);
            helper.assertValueEqual(laureril.getMaxMana(), 8_000_000, "Laureril pool capacity");
            laureril.receiveMana(1_000_000);
            var more = drop(level, small, new ItemStack(Items.DIAMOND, 10));
            laureril.collideEntityItem(more);
            helper.assertTrue(more.getItem().getCount() == 2 && laureril.getCurrentMana() == 920_000, "Eight items at once");
            more.discard();
            helper.assertTrue(receiver(level, small) == laureril, "The Laureril pool takes mana");

            // The catalyst lies under the center, not under the cell.
            level.setBlockAndUpdate(pos.below(), BotaniaBlocks.alchemyCatalyst.defaultBlockState());
            pool.receiveMana(1_000_000);
            var rod = new ItemStack(Items.BLAZE_ROD);
            helper.assertTrue(cell.getMatchingRecipeHolder(rod, Blocks.STONE.defaultBlockState()) != null,
                    "A cell uses the catalyst under the center");
            pool.receiveMana(-1_000_000);

            // A tablet in a pool that gives mana.
            pool(level, far).receiveMana(100_000_000);
            var giver = pool(level, far);
            giver.onUsedByWand(null, ItemStack.EMPTY, Direction.UP);
            var tablet = drop(level, far, new ItemStack(BotaniaItems.manaTablet));
            long before = giver.storedMana();
            giver.serverTick();
            helper.assertValueEqual(before - giver.storedMana(), 9_000L, "Mana an item takes in a tick");
            helper.assertValueEqual(tablet.getItem().getCapability(BotaniaCapabilities.MANA_ITEM).getMana(), 9_000, "The tablet has it");
            tablet.discard();
            start[0] = pool.storedMana();
            start[1] = giver.storedMana();
        }).thenIdle(45).thenExecute(() -> {
            long gained = pool(level, pos).storedMana() - start[0], given = start[1] - pool(level, far).storedMana();
            helper.assertTrue(gained > 0 && gained % 180_000 == 0, "A spark moves 180,000 mana a second, not " + gained);
            helper.assertValueEqual(gained, given, "Sparks move mana without loss");
            target.discard();
            source.discard();
            level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            clear(level, pos);
        }).thenSucceed();
    }

    /** Ars Nouveau's jars with eight times the capacity keep their contents and stack only with their own kind. */
    public static void jars(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = site(helper, 110);
        level.setBlockAndUpdate(pos, SourceJars.LAURERIL.get().defaultBlockState());
        var jar = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos, null);
        helper.assertTrue(jar != null && jar.getSourceCapacity() == SourceJars.CAPACITY, "Laureril jar capacity");
        helper.assertValueEqual(jar.receiveSource(100_000, false), 80_000, "The jar fills up");
        helper.startSequence().thenIdle(3).thenExecute(() -> {
            level.destroyBlock(pos, true);
            var drops = items(level, pos, SourceJars.LAURERIL);
            helper.assertTrue(drops.size() == 1 && BlockFillContents.getLong(drops.getFirst().getItem()) == 80_000,
                    "A broken jar keeps its Source");
            var bottom = pos.east(3);
            helper.assertTrue(place(level, SourceJars.LARGE_LAURERIL, bottom.below(), Direction.UP), "The large jar places");
            helper.assertTrue(place(level, SourceJars.LARGE_LAURERIL, bottom.above(2), Direction.UP), "A second one stacks");
            for (var part : List.of(bottom.offset(1, 0, 1), bottom.offset(-1, 4, 0))) {
                helper.assertTrue(level.getBlockState(part).getBlock() instanceof LargeSourceJar, "All parts are there");
                var column = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, part, null);
                helper.assertTrue(column != null && column.getSourceCapacityLong() == 2 * SourceJars.LARGE_CAPACITY,
                        "Two Laureril units share their capacity");
            }
            var column = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, bottom, null);
            for (int unit = 0; unit < 2; unit++) // As with Ars Nouveau's large jar
                helper.assertValueEqual(column.receiveSource(Long.MAX_VALUE, false), SourceJars.LARGE_CAPACITY, "One transfer fills one unit");
            helper.assertValueEqual(column.getSourceLong(), 2 * SourceJars.LARGE_CAPACITY, "The column fills up");
        }).thenExecute(() -> {
            clear(level, pos);
        }).thenSucceed();
    }

    /** Flowers in a formed multiblock work once a second, others every tick. */
    public static void flowers(GameTestHelper helper) {
        var level = helper.getLevel();
        var garden = MachinePortTest.form(helper, MagicMultiblocks.MANA_GARDEN.get(), new BlockPos(24, 90, 24));
        var at = garden.getBlockPos();
        force(level, at);
        var inside = new ArrayList<SpecialFlowerBlockEntity>();
        var alone = at.above(30);
        level.setBlockAndUpdate(alone.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(alone, BotaniaFlowerBlocks.endoflame.defaultBlockState());
        var free = (SpecialFlowerBlockEntity) level.getBlockEntity(alone);
        var start = new ArrayList<Integer>();
        int[] freeStart = {0};
        // Forced chunks take a moment to tick, longer on a busy server
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.isPositionEntityTicking(alone) &&
                BlockPos.betweenClosedStream(at.offset(-20, -10, -20), at.offset(20, 20, 20)).anyMatch(pos ->
                        level.isLoaded(pos) && level.getBlockEntity(pos) instanceof SpecialFlowerBlockEntity &&
                                level.isPositionEntityTicking(pos)), "The garden's flowers tick"))
                // A flower finds out on its first turn that it is built in, or that it no longer is
                .thenIdle(FlowerTicking.INTERVAL + 2).thenExecute(() -> {
            helper.assertTrue(garden.isFormed(), "The garden stays formed");
            for (var pos : BlockPos.betweenClosed(at.offset(-20, -10, -20), at.offset(20, 20, 20))) {
                if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof SpecialFlowerBlockEntity flower &&
                        level.isPositionEntityTicking(pos)) inside.add(flower);
            }
            helper.assertTrue(!inside.isEmpty(), "The garden has flowers");
            for (var flower : inside) {
                helper.assertTrue(FlowerTicking.isBuiltIn(level, flower.getBlockPos()), "The garden's flowers are part of it");
                start.add(flower.ticksExisted);
            }
            freeStart[0] = free.ticksExisted;
        }).thenIdle(2 * FlowerTicking.INTERVAL).thenExecute(() -> {
            for (int i = 0; i < inside.size(); i++) {
                int worked = inside.get(i).ticksExisted - start.get(i); // Twice a turn on enchanted soil
                helper.assertTrue(worked >= 1 && worked <= 6, "A built-in flower worked " + worked + " times in two seconds");
            }
            helper.assertTrue(free.ticksExisted - freeStart[0] >= 2 * FlowerTicking.INTERVAL - 1, "Other flowers work every tick");
            level.removeBlock(at, false);
        }).thenIdle(FlowerTicking.INTERVAL + 2).thenExecute(() -> {
            for (int i = 0; i < inside.size(); i++) start.set(i, inside.get(i).ticksExisted);
        }).thenIdle(FlowerTicking.INTERVAL).thenExecute(() -> {
            for (int i = 0; i < inside.size(); i++) {
                helper.assertTrue(inside.get(i).ticksExisted - start.get(i) >= FlowerTicking.INTERVAL - 1,
                        "Without the controller the flowers work every tick");
            }
            level.removeBlock(alone, false);
            level.removeBlock(alone.below(), false);
        }).thenSucceed();
    }

    private static BlockPos site(GameTestHelper helper, int y) {
        var pos = helper.absolutePos(new BlockPos(1, y, 1)); // Above the structures that neighbouring tests build
        force(helper.getLevel(), pos);
        for (var floor : BlockPos.betweenClosed(pos.offset(-6, -1, -2), pos.offset(6, -1, 8)))
            helper.getLevel().setBlockAndUpdate(floor.immutable(), Blocks.STONE.defaultBlockState());
        return pos;
    }

    private static void force(ServerLevel level, BlockPos pos) {
        for (int x = (pos.getX() - 8) >> 4; x <= (pos.getX() + 8) >> 4; x++) {
            for (int z = (pos.getZ() - 8) >> 4; z <= (pos.getZ() + 8) >> 4; z++) {
                level.setChunkForced(x, z, true);
                level.getChunk(x, z);
            }
        }
    }

    private static void clear(ServerLevel level, BlockPos pos) {
        for (var at : BlockPos.betweenClosed(pos.offset(-6, -1, -2), pos.offset(6, 6, 8))) level.removeBlock(at.immutable(), false);
        level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(10)).forEach(ItemEntity::discard);
    }

    private static boolean place(ServerLevel level, ItemLike block, BlockPos clicked, Direction side) {
        var hit = new BlockHitResult(Vec3.atCenterOf(clicked).relative(side, 0.5), side, clicked, false);
        return ((BlockItem) block.asItem()).place(new BlockPlaceContext(level, null, InteractionHand.MAIN_HAND,
                new ItemStack(block), hit)).consumesAction();
    }

    private static LargeManaPoolEntity pool(ServerLevel level, BlockPos pos) {
        return (LargeManaPoolEntity) level.getBlockEntity(pos);
    }

    private static ManaReceiver receiver(ServerLevel level, BlockPos pos) {
        return level.getCapability(BotaniaCapabilities.MANA_RECEIVER, pos, Direction.UP);
    }

    private static ManaSparkEntity spark(ServerLevel level, BlockPos pos, SparkUpgradeType upgrade) {
        var spark = new ManaSparkEntity(level);
        spark.setPos(pos.getX() + 0.5, pos.getY() + 1.25, pos.getZ() + 0.5);
        spark.setUpgrade(upgrade);
        level.addFreshEntity(spark);
        return spark;
    }

    private static ItemEntity drop(ServerLevel level, BlockPos pos, ItemStack stack) {
        var item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, stack, 0, 0, 0);
        level.addFreshEntity(item);
        return item;
    }

    private static List<ItemEntity> items(ServerLevel level, BlockPos pos, ItemLike item) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3), found -> found.getItem().is(item.asItem()));
    }

    private static int count(ServerLevel level, BlockPos pos, ItemLike item) {
        return items(level, pos, item).stream().mapToInt(found -> found.getItem().getCount()).sum();
    }
}
