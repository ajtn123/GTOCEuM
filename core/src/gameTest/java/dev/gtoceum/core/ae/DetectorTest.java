// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.List;
import java.util.UUID;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import com.mojang.authlib.GameProfile;
import dev.ftb.mods.ftbquests.quest.task.ItemTask;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

public final class DetectorTest {
    private DetectorTest() {}

    public static void filters(GameTestHelper helper, ItemTask exact, ItemTask tag, ItemTask compound) {
        var stock = new KeyCounter();
        var apple = AEItemKey.of(Items.APPLE);
        var white = AEItemKey.of(Items.WHITE_WOOL);
        var red = AEItemKey.of(Items.RED_WOOL);
        stock.add(apple, 2);
        stock.add(white, 3);
        stock.add(red, 4);
        stock.add(AEItemKey.of(Items.STONE), 64);
        stock.add(AEFluidKey.of(Fluids.WATER), 1000);
        var storage = new MEStorage() {
            @Override public Component getDescription() { return Component.literal("Quest stock"); }
            @Override public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
                helper.assertTrue(mode == Actionable.SIMULATE, "Planning spent stock without consent");
                return Math.min(amount, stock.get(what));
            }
        };
        var source = IActionSource.empty();
        helper.assertTrue(QuestDetector.planItems(exact, stock, storage, source, 2)
                .equals(List.of(new GenericStack(apple, 2))), "Exact detector item");
        var wool = QuestDetector.planItems(tag, stock, storage, source, 7);
        helper.assertTrue(wool.size() == 2 && wool.contains(new GenericStack(white, 3))
                && wool.contains(new GenericStack(red, 4)), "Detector must combine both wool colors");
        helper.assertTrue(QuestDetector.planItems(tag, stock, storage, source, 8).isEmpty(),
                "Detector counted unrelated items toward a tag");
        var both = QuestDetector.planItems(compound, stock, storage, source, 9);
        helper.assertTrue(both.size() == 3 && both.containsAll(wool) && both.contains(new GenericStack(apple, 2)),
                "Detector must honor both branches of a compound filter");
        helper.assertTrue(QuestDetector.planItems(compound, stock, storage, source, 10).isEmpty(),
                "Detector accepted partial or unrelated stock");
    }

    /** Storage changed after simulation. Only part of the refund can go back into the network. */
    static void rollback(GameTestHelper helper) {
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "ME-Detector"));
        var crystal = AEItemKey.of(Items.EMERALD);
        var water = AEFluidKey.of(Fluids.WATER);
        var stock = new KeyCounter();
        stock.add(crystal, 4);
        stock.add(water, 800);
        var limited = new MEStorage() {
            @Override public Component getDescription() { return Component.literal("Limited returns"); }
            @Override public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
                long paid = Math.min(amount, stock.get(what));
                if (mode == Actionable.MODULATE) stock.add(what, -paid);
                return paid;
            }
            @Override public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
                long restored = Math.min(amount, what.equals(crystal) ? 2 : 300);
                if (mode == Actionable.MODULATE) stock.add(what, restored);
                return restored;
            }
        };
        var planned = List.of(new GenericStack(crystal, 4), new GenericStack(water, 1000));
        helper.assertFalse(QuestDetector.withdraw(player, limited, planned), "Partial turn-in accepted");
        var refund = player.getInventory().getItem(0);
        helper.assertTrue(stock.get(crystal) == 2 && stock.get(water) == 300 && refund.is(CoreAE.DRIVE.get())
                && player.getInventory().countItem(CoreAE.DRIVE.get()) == 1, "Missing quest refund");
        var pos = new BlockPos(4, 3, 4);
        helper.setBlock(pos, CoreAE.DISK.get());
        var bay = (NetworkMachine) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        bay.interact(player, refund);
        var contents = bay.disk.getAvailableStacks();
        helper.assertTrue(contents.get(crystal) == 2 && contents.get(water) == 500,
                "Recovery disk must contain only the unpaid refund");
    }
}
