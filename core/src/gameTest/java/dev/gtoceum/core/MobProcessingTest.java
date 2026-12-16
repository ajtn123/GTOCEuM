// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.common.data.machines.MultiBlockD;
import dev.gtoceum.core.common.data.machines.MultiBlockG;
import dev.gtoceum.core.common.machine.multiblock.electric.adventure.BossSummonerMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.adventure.SlaughterhouseMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.UUID;

final class MobProcessingTest {
    static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var farm = (SlaughterhouseMachine) MachinePortTest.form(helper, MultiBlockD.SLAUGHTERHOUSE.get(),
                new BlockPos(19, 8, 18));
        var summoner = (BossSummonerMachine) MachinePortTest.form(helper, MultiBlockG.BOSS_SUMMONER.get(),
                new BlockPos(30, 8, 18));
        helper.assertTrue(farm.isFormed() && summoner.isFormed(), "Mob machines " + farm.getDefaultPatternState().getErrors()
                + " / " + summoner.getDefaultPatternState().getErrors());
        var inventory = farm.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast).filter(b -> b.getInventory().getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().getInventory().storage;
        helper.assertTrue(farm.createCustomRecipe() == null, "A circuit is required");
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Farmer"));
        var pos = farm.getBlockPos();
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHICKEN_SPAWN_EGG));
        farm.onUse(new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND, hit));
        inventory.setStackInSlot(0, IntCircuitBehaviour.stack(1));
        var recipe = farm.createCustomRecipe();
        helper.assertTrue(recipe != null && recipe.duration == 600 && recipe.getInputEUt().getTotalEU() > 0 &&
                RecipeHelper.getOutputItems(recipe).stream().anyMatch(s -> s.is(Items.CHICKEN)),
                "Installed egg selects a real loot table without spawning a mob");
        farm.onUse(new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(player.getMainHandItem().is(Items.CHICKEN_SPAWN_EGG), "The selector is reusable");
        inventory.setStackInSlot(0, IntCircuitBehaviour.stack(2));
        helper.assertTrue(farm.createCustomRecipe() != null, "Hostile selection");
        inventory.setStackInSlot(0, IntCircuitBehaviour.stack(3));
        helper.assertTrue(farm.createCustomRecipe() == null, "Unsupported circuit refused");
        var job = summoner.createCustomRecipe();
        if (ModList.get().isLoaded("apotheosis") && level.getDifficulty() != Difficulty.PEACEFUL) {
            helper.assertTrue(job != null && job.getInputEUt().getTotalEU() > 0, "Powered summoning job");
            var space = new AABB(summoner.arrival()).inflate(3);
            var logic = summoner.getRecipeLogic();
            logic.setupRecipe(job);
            helper.assertTrue(level.getEntitiesOfClass(Mob.class, space).isEmpty(), "No early spawn");
            for (int tick = 0; tick < job.duration + 2; tick++) {
                summoner.getEnergyContainer().changeEnergy(job.getInputEUt().getTotalEU());
                logic.serverTick();
            }
            var mobs = level.getEntitiesOfClass(Mob.class, space);
            helper.assertTrue(!mobs.isEmpty(), "Completed job spawns an eligible Apotheosis invader " + logic.getBestFailureReason());
            mobs.forEach(Mob::discard);
        } else {
            helper.assertTrue(job == null, "No summoning without Apotheosis or on peaceful");
        }
        helper.succeed();
    }
}
