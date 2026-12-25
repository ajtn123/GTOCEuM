// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.hollingsworth.arsnouveau.ArsNouveau;
import com.hollingsworth.arsnouveau.api.ANFakePlayer;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.hollingsworth.arsnouveau.api.util.BlockUtil;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectPlaceBlock;
import com.hollingsworth.arsnouveau.setup.registry.ModPotions;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.UUID;

/** Checks of what the Ars Nouveau fork changes for the pack. */
final class ArsForkTest {
    private ArsForkTest() {}

    static void check(GameTestHelper h) {
        flight(h);
        turretHand(h);
        h.succeed();
    }

    /** The Ritual of Flight can be made, and flying ends when its effect is cured. */
    private static void flight(GameTestHelper h) {
        var id = ArsNouveau.prefix("ritual_flight");
        h.assertTrue(RitualRegistry.getRitual(id) != null, "The Ritual of Flight is registered");
        h.assertTrue(h.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id)).isPresent(),
                "Its tablet has a recipe");
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "ritual_flight"));
        h.assertTrue(player.addEffect(new MobEffectInstance(ModPotions.FLIGHT_EFFECT, 1200)), "The effect applies");
        h.assertTrue(player.getAttributeValue(NeoForgeMod.CREATIVE_FLIGHT) > 0, "It lets the player fly");
        player.removeAllEffects();
        h.assertTrue(player.getAttributeValue(NeoForgeMod.CREATIVE_FLIGHT) == 0, "Milk ends it");
    }

    /** All turrets share one fake player, so a spell must not leave its items in that player's hand. */
    private static void turretHand(GameTestHelper h) {
        var level = h.getLevel();
        var turret = ANFakePlayer.getPlayer(level);
        var floor = h.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(floor, Blocks.DIRT.defaultBlockState());
        var stones = new ItemStack(Items.STONE, 4);
        var hit = new BlockHitResult(Vec3.upFromBottomCenterOf(floor, 1), Direction.UP, floor, false);
        EffectPlaceBlock.attemptPlace(level, stones, (BlockItem) Items.STONE, hit, turret);
        h.assertTrue(level.getBlockState(floor.above()).is(Blocks.STONE) && stones.getCount() == 3,
                "Place Block uses one stone, left " + stones);
        h.assertTrue(turret.getMainHandItem().isEmpty(), "The stones stay with their owner, not in " + turret.getMainHandItem());
        var pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        h.assertTrue(BlockUtil.breakExtraBlock(level, floor.above(), pickaxe, null, false), "Break takes the stone away");
        h.assertTrue(level.getBlockState(floor.above()).isAir() && turret.getMainHandItem().isEmpty(),
                "The pickaxe leaves the hand, which holds " + turret.getMainHandItem());
    }
}
