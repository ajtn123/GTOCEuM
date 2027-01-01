// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import dev.gtoceum.core.common.machine.multiblock.electric.miner.SingleDigitalMiner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.UUID;

/** Server-side fixtures use the same work cursor, energy payment, storage and world edits as player orders. */
public final class MiningFixtures {
    private MiningFixtures() {}

    public static void shaft(RecipeLogic logic, ServerLevel level, BlockPos centre, int radius) {
        assign(logic, level, centre, radius, 1, MinePlan.Method.SHAFT);
    }

    public static MinePlan preview(RecipeLogic logic, ServerLevel level) {
        var rig = new MiningRig(logic, level);
        var method = rig.raise() ? MinePlan.Method.RAISE : MinePlan.Method.SHAFT;
        var site = assign(logic, level, rig.origin(method, 2), 2, 3, method);
        site.work.paused = true;
        return site.work.plan;
    }

    private static MineBook.Site assign(RecipeLogic logic, ServerLevel level, BlockPos centre, int radius,
                                        int depth, MinePlan.Method method) {
        var machine = logic.getMachine();
        if (machine.getOwnerUUID() == null) machine.setOwnerUUID(UUID.randomUUID());
        var owner = machine.getOwnerUUID();
        var plan = new MinePlan(centre.getX(), centre.getY(), centre.getZ(), radius, depth, method);
        if (!new MiningRig(logic, level).permitted(level, plan)) throw new IllegalArgumentException("Invalid test mine");
        var work = new Excavation(plan, new long[0]);
        var site = new MineBook.Site(UUID.randomUUID(), owner, level.dimension(), work);
        var book = MineBook.get(level);
        var queue = book.open(machine, owner);
        queue.sites.clear();
        queue.sites.add(site);
        book.save(machine, queue);
        work.start();
        logic.setWorkingEnabled(true);
        logic.updateTickSubscription();
        return site;
    }

    public static boolean waiting(RecipeLogic logic, ServerLevel level, String reason) {
        var queue = MineBook.get(level).bound(logic.getMachine());
        return queue != null && queue.sites.getFirst().reason.equals(reason);
    }

    public static void pit(GameTestHelper helper, SingleDigitalMiner miner) {
        var level = helper.getLevel();
        var logic = miner.getRecipeLogic();
        var controller = miner.getBlockPos();
        var centre = controller.offset(0, -1, 4);
        var top = centre.west();
        var bottom = top.below();
        var occupied = centre.east();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                level.setBlockAndUpdate(centre.offset(x, 0, z), Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(centre.offset(x, -1, z), Blocks.AIR.defaultBlockState());
            }
        }
        level.setBlockAndUpdate(top, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(bottom, Blocks.COAL_ORE.defaultBlockState());
        level.setBlockAndUpdate(occupied, Blocks.STONE.defaultBlockState());
        miner.energyContainer.changeEnergy(8192);
        var site = assign(logic, level, centre, 1, 2, MinePlan.Method.PIT);
        site.work.phase = Excavation.Phase.SURVEY;
        logic.serverTick();
        helper.assertTrue(site.work.phase == Excavation.Phase.READY && site.assay.ore == 1 && site.assay.rock == 2
                        && site.work.mined == 0 && level.getBlockState(bottom).is(Blocks.COAL_ORE),
                "A survey must count live blocks without mining them");
        helper.assertTrue(site.work.start(), "Survey must return to an unapproved plan");
        var output = logic.getCachedItemHandler();
        var dirt = ItemResource.of(Items.DIRT);
        try (var tx = Transaction.openRoot()) {
            // Empty the previous shaft's drops before filling the same miner for the pit test.
            for (int slot = 0; slot < output.size(); slot++) {
                int count = output.getAmountAsInt(slot);
                if (count > 0) helper.assertValueEqual(output.extract(slot, output.getResource(slot), count, tx),
                        count, "Collect the previous shaft's output");
            }
            helper.assertValueEqual(output.insert(dirt, Integer.MAX_VALUE, tx), 64 * output.size(),
                    "Fill every output slot before the storage test");
            tx.commit();
        }
        logic.serverTick();
        helper.assertTrue(level.getBlockState(top).is(Blocks.STONE) && site.work.cuts.remaining() == 0 &&
                        site.reason.equals("storage"),
                "Full storage must not remove any block");
        try (var tx = Transaction.openRoot()) {
            helper.assertValueEqual(output.extract(dirt, Integer.MAX_VALUE, tx), 64 * output.size(),
                    "Free the output slots after the blocked cut");
            tx.commit();
        }
        site.retry = 0;
        for (int i = 0; i < 8 && site.work.busy(); i++) logic.serverTick();
        helper.assertTrue(site.work.mined == 3 && site.work.ore == 1 && site.work.cuts.remaining() == 3 &&
                level.isEmptyBlock(top) && level.isEmptyBlock(bottom), "Cut includes only real rocks");
        var encoded = MineBook.Site.CODEC.encodeStart(NbtOps.INSTANCE, site).getOrThrow();
        site = MineBook.Site.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        MineBook.get(level).bound(miner).sites.set(0, site);
        level.setBlockAndUpdate(occupied, Blocks.GOLD_BLOCK.defaultBlockState());
        var supply = controller.above();
        site.supply = Direction.UP;
        level.setBlockAndUpdate(supply, Blocks.BARREL.defaultBlockState());
        var inventory = (Container) level.getBlockEntity(supply);
        helper.assertTrue(site.work.backfill(), "Restored cut record should be actionable");
        logic.serverTick();
        helper.assertTrue(site.work.cuts.remaining() == 3 && level.isEmptyBlock(bottom), "Empty feed must pause");
        level.setBlockAndUpdate(bottom.below(), Blocks.STONE.defaultBlockState());
        inventory.setItem(0, new ItemStack(Items.OAK_DOOR));
        site.retry = 0;
        logic.serverTick();
        helper.assertTrue(level.isEmptyBlock(top) && level.isEmptyBlock(bottom) && inventory.getItem(0).getCount() == 1
                        && site.work.cuts.remaining() == 3 && site.reason.equals("placement"),
                "Multi-cell placements must roll back both the world and the feed");
        inventory.setItem(0, new ItemStack(Items.GLASS));
        site.retry = 0;
        logic.serverTick();
        helper.assertTrue(level.getBlockState(bottom).is(Blocks.GLASS) && level.isEmptyBlock(top) &&
                inventory.getItem(0).isEmpty(), "First supplied block goes to the lowest removed cell");
        inventory.setItem(1, new ItemStack(Items.OAK_PLANKS, 3));
        site.retry = 0;
        for (int i = 0; i < 5 && site.work.busy(); i++) logic.serverTick();
        helper.assertTrue(site.work.phase == Excavation.Phase.RESTORED && level.getBlockState(top).is(Blocks.OAK_PLANKS)
                && level.getBlockState(occupied).is(Blocks.GOLD_BLOCK) && level.isEmptyBlock(centre) &&
                inventory.getItem(1).getCount() == 2 && site.work.filled == 2 && site.work.occupied == 1,
                "Mixed player blocks, no cave fill, no overwrites and no phantom consumption");
        // Disassembling a controller must not let its replacement inherit an active excavation.
        var owner = miner.getOwnerUUID();
        var book = MineBook.get(level);
        assign(logic, level, centre, 1, 2, MinePlan.Method.PIT);
        var state = level.getBlockState(controller);
        level.setBlockAndUpdate(controller, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(controller, state);
        var replacement = MetaMachine.getMachine(level, controller);
        helper.assertTrue(replacement != null && book.bound(replacement) == null &&
                book.open(replacement, UUID.randomUUID()).sites.isEmpty(), "A stranger inherited a pit");
        replacement.setOwnerUUID(owner);
        var recovered = book.open(replacement, owner);
        helper.assertTrue(recovered.sites.size() == 1 && recovered.sites.getFirst().work.paused &&
                book.bound(replacement) == recovered, "Owner must recover a paused job");
    }
}
