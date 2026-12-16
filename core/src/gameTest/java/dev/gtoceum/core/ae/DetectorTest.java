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
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

final class DetectorTest {
    private DetectorTest() {}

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
