// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.machine.noenergy.PlatformDeploymentMachine;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

final class PlatformTest {
    static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var anchor = new BlockPos(54, 9, 7);
        helper.setBlock(anchor, GTOMachines.INDUSTRIAL_PLATFORM_DEPLOYMENT_TOOLS.get().getBlock());
        var pos = helper.absolutePos(anchor);
        var machine = (PlatformDeploymentMachine) MetaMachine.getMachine(level, pos);
        machine.setFrontFacing(Direction.SOUTH);
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Builder"));
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
        var first = pos.offset(-48, 0, 1);
        var components = new ItemStack(GTOItems.INDUSTRIAL_COMPONENTS[0][0].asItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, components);
        machine.setOwnerUUID(UUID.randomUUID());
        machine.onUse(new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(components.getCount() == 1, "A stranger cannot load or operate the deployer");
        machine.setOwnerUUID(player.getUUID());
        machine.onUse(new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(components.isEmpty(), "Deposit one small standard component");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        machine.onUse(new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND, hit));
        level.setBlockAndUpdate(first, Blocks.BRICKS.defaultBlockState());
        machine.advance(player, 2);
        helper.assertTrue(level.getBlockState(first).is(Blocks.BRICKS) && level.isEmptyBlock(first.east()),
                "Deployment stops before an existing build");
        level.removeBlock(first, false);
        machine.onUse(new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND, hit));
        machine.advance(player, 2);
        helper.assertTrue(level.getBlockState(first).is(Blocks.LIGHT_BLUE_CONCRETE)
                && level.getBlockState(first.east()).is(Blocks.LIGHT_BLUE_CONCRETE),
                "Resume prepaid placement from the first cell");
        if (net.neoforged.fml.ModList.get().isLoaded("openpartiesandclaims")) {
            checkClaim(helper, machine, player, first.east(2));
        }
        helper.succeed();
    }

    private static void checkClaim(GameTestHelper helper, PlatformDeploymentMachine machine,
                                   net.minecraft.server.level.ServerPlayer player, BlockPos target) {
        var level = helper.getLevel();
        var claims = xaero.pac.common.server.api.OpenPACServerAPI.get(level.getServer()).getServerClaimsManager();
        var world = level.dimension().identifier();
        var chunk = level.getChunkAt(target).getPos();
        helper.assertTrue(claims.get(world, target) == null, "Deployment test starts outside claims");
        claims.claim(world, UUID.randomUUID(), 0, chunk.x(), chunk.z(), false);
        try {
            machine.advance(player, 1);
            helper.assertTrue(level.isEmptyBlock(target), "Foreign claim denies deployment");
        } finally {
            claims.unclaim(world, chunk.x(), chunk.z());
        }
    }
}
