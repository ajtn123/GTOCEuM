// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.common.CommonEventListener;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.common.data.GTOBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.UUID;

final class SurfaceSpeedTest {
    static void check(GameTestHelper helper) {
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "Road-Tester"));
        surface(helper, player, Blocks.MUD, 0.6);
        surface(helper, player, Blocks.SOUL_SAND, 0.6);
        var efficiency = player.getAttribute(Attributes.MOVEMENT_EFFICIENCY);
        helper.assertTrue(efficiency.getValue() == 1, "Soul sand drag would apply twice");
        var soulSpeed = Identifier.withDefaultNamespace("enchantment.soul_speed");
        efficiency.addTransientModifier(new AttributeModifier(soulSpeed, 1, AttributeModifier.Operation.ADD_VALUE));
        tick(helper, player, 1, "Soul Speed exemption");
        efficiency.removeModifier(soulSpeed);
        tick(helper, player, 0.6, "Soul Speed removed");
        for (var block : new Block[] { Blocks.GRASS_BLOCK, Blocks.SAND, Blocks.RED_SAND, Blocks.GRAVEL }) {
            surface(helper, player, block, 0.8);
        }
        helper.assertTrue(efficiency.getValue() == 0, "Soul sand modifier persisted on other blocks");
        surface(helper, player, Blocks.DIRT, 1);
        surface(helper, player, Blocks.STONE, 1);
        surface(helper, player, Blocks.OAK_PLANKS, 1);
        surface(helper, player, Blocks.DIRT_PATH, 1.2);
        surface(helper, player, Blocks.STONE_BRICKS, 1.2);
        surface(helper, player, Blocks.POLISHED_ANDESITE, 1.2);
        surface(helper, player, Blocks.WHITE_CONCRETE, 1.4);
        surface(helper, player, Blocks.BLACK_CONCRETE, 1.4);
        surface(helper, player, GTBlocks.LIGHT_CONCRETE.get(), 1.6);
        surface(helper, player, GTBlocks.DARK_CONCRETE.get(), 1.6);
        surface(helper, player, GTOBlocks.HIGH_STRENGTH_CONCRETE.get(), 2);
        tick(helper, player, 2, "Standing on road for another tick");
        player.setPose(Pose.CROUCHING);
        tick(helper, player, 1, "Crouching");
        player.setPose(Pose.STANDING);
        tick(helper, player, 2, "Standing again");
        player.setOnGround(false);
        tick(helper, player, 1, "Airborne");
        helper.succeed();
    }

    private static void surface(GameTestHelper helper, ServerPlayer player, Block block, double expected) {
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var state = block.defaultBlockState();
        helper.getLevel().setBlockAndUpdate(pos, state);
        double height = state.getCollisionShape(helper.getLevel(), pos).max(Direction.Axis.Y);
        player.setPos(pos.getX() + 0.5, pos.getY() + height, pos.getZ() + 0.5);
        player.setOnGround(true);
        tick(helper, player, expected, block.toString());
    }

    private static void tick(GameTestHelper helper, ServerPlayer player, double expected, String surface) {
        CommonEventListener.playerTickEvent(new PlayerTickEvent.Pre(player));
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        double ratio = speed.getValue() / speed.getBaseValue();
        helper.assertTrue(Math.abs(ratio - expected) < 0.00001, surface + ": expected " + expected + ", got " + ratio);
    }
}
