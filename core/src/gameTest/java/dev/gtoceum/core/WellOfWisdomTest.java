// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.WorkableTieredMachine;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import velrondevs.botania.api.mana.ManaReceiver;

import java.util.UUID;

final class WellOfWisdomTest {
    static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var branchPos = helper.absolutePos(new BlockPos(1, 1, 1));
        var extractorPos = helper.absolutePos(new BlockPos(3, 1, 1));
        var branch = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("masterfulbotany:yggdrasil_branch")).orElseThrow();
        var empty = BuiltInRegistries.ITEM.getOptional(Identifier.parse("masterfulbotany:gjallar_horn_empty")).orElseThrow();
        var full = BuiltInRegistries.ITEM.getOptional(Identifier.parse("masterfulbotany:gjallar_horn_full")).orElseThrow();
        level.setBlockAndUpdate(branchPos, branch.defaultBlockState());
        level.setBlockAndUpdate(extractorPos, GTMachines.EXTRACTOR[GTValues.LV].getBlock().defaultBlockState());
        var extractor = (WorkableTieredMachine) MetaMachine.getMachine(level, extractorPos);
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "HornTester"));
        var hand = InteractionHand.MAIN_HAND;
        var hit = new BlockHitResult(branchPos.getCenter(), Direction.UP, branchPos, false);
        var state = level.getBlockState(branchPos);
        var receiver = (ManaReceiver) level.getBlockEntity(branchPos);
        helper.runAfterDelay(2, () -> {
            player.setItemInHand(hand, new ItemStack(empty));
            state.useItemOn(player.getItemInHand(hand), level, player, hand, hit);
            helper.assertTrue(player.getItemInHand(hand).isEmpty(), "The native Yggdrasil Branch accepts the empty horn");
            receiver.receiveMana(6100);
        });
        helper.runAfterDelay(610, () -> {
            state.useItemOn(player.getItemInHand(hand), level, player, hand, hit);
            helper.assertTrue(player.getItemInHand(hand).is(full), "Masterful Botany fills the horn with mana over time");
            extractor.energyContainer.addEnergy(1000);
            extractor.importItems.setStackInSlot(0, player.getItemInHand(hand).copy());
            player.setItemInHand(hand, ItemStack.EMPTY);
        });
        helper.runAfterDelay(650, () -> {
            helper.assertTrue(extractor.importItems.getStackInSlot(0).isEmpty(), "Extractor consumes the full horn");
            helper.assertTrue(extractor.exportItems.getStackInSlot(0).is(empty), "Extractor returns the reusable empty horn");
            var water = extractor.exportFluids.getFluidInTank(0);
            helper.assertTrue(water.is(GTOMaterials.TheWaterFromTheWellOfWisdom.getFluid()) && water.getAmount() == 250,
                    "One horn yields exactly 250 mB of Well of Wisdom water");
            helper.succeed();
        });
    }
}
