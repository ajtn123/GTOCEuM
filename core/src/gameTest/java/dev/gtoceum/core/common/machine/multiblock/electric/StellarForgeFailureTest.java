// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.MaintenanceHatchPartMachine;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** A Stellar Forge that loses power during a recipe explodes, through bedrock but not through claims. */
public final class StellarForgeFailureTest {

    private static final int RADIUS = 6;

    private StellarForgeFailureTest() {}

    public static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var forge = (StellarForgeMachine) MachinePortTest.form(helper, MultiBlockA.STELLAR_FORGE.get(),
                new BlockPos(35, 5, 35));
        helper.assertTrue(forge.isFormed(), "Stellar forge " + forge.getDefaultPatternState().getErrors());
        for (var part : forge.getParts())
            if (part instanceof MaintenanceHatchPartMachine hatch) hatch.setMaintenanceProblems((byte) 63);
        forge.setOverclockCountLimit(0);
        var job = (GTRecipe) level.getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("stellar_forge/neutron"))).orElseThrow().value();
        var center = forge.getBlockPos();

        // Outside the structure: two blocks in reach, one beyond it
        List<BlockPos> near = new ArrayList<>();
        List<BlockPos> far = new ArrayList<>();
        for (var pos : BlockPos.betweenClosed(center.offset(-9, 0, -9), center.offset(9, 9, 9))) {
            if (!level.getBlockState(pos).isAir() ||
                    forge.getDefaultPatternState().getCache().containsKey(pos.asLong())) continue;
            double distance = Math.sqrt(pos.distSqr(center));
            if (distance > 1 && distance < RADIUS - 1) near.add(pos.immutable());
            else if (distance > RADIUS + 1) far.add(pos.immutable());
        }
        helper.assertTrue(near.size() >= 3 && !far.isEmpty(), "Space beside the forge");
        var bedrock = near.get(0);
        var claimed = near.get(1);
        var beyond = far.getFirst();
        level.setBlockAndUpdate(bedrock, Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(claimed, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(beyond, Blocks.STONE.defaultBlockState());
        var pig = EntityType.PIG.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        pig.setNoAi(true);
        pig.setNoGravity(true);
        pig.setInvulnerable(false);
        pig.snapTo(near.get(2).getX() + 0.5, near.get(2).getY(), near.get(2).getZ() + 0.5);
        level.addFreshEntity(pig);

        Consumer<ExplosionEvent.Detonate> claim = event -> event.getAffectedBlocks().remove(claimed);
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ExplosionEvent.Detonate.class, claim);
        int usual = StellarForgeMachine.blastRadius;
        StellarForgeMachine.blastRadius = RADIUS;
        boolean[] started = new boolean[1];
        helper.onEachTick(() -> {
            var power = forge.getEnergyContainer();
            if (started[0] && !forge.isRemoved() && forge.isFormed()) power.changeEnergy(-power.getEnergyStored());
        });
        helper.startSequence().thenExecuteAfter(StellarForgeMachine.LOAD_GRACE + 10, () -> {
            var feed = forge.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                    .map(ItemBusPartMachine.class::cast).filter(bus -> bus.getInventory().getHandlerIO() == IO.IN)
                    .findFirst().orElseThrow().getInventory().storage;
            int slot = 0;
            for (var input : job.getInputContents(ItemRecipeCapability.CAP)) {
                var stack = SizedIngredientExtensions.getItems(ItemRecipeCapability.CAP.of(input.content()))[0];
                feed.setStackInSlot(slot++, stack.copy());
            }
            var power = forge.getEnergyContainer();
            power.changeEnergy(power.getEnergyCapacity());
            var logic = forge.getRecipeLogic();
            helper.assertTrue(logic.checkMatchedRecipeAvailable(job.copy()), "Start a batch " +
                    logic.getBestFailureReason());
        }).thenExecuteAfter(5, () -> {
            helper.assertTrue(forge.getRecipeLogic().isWorking() && forge.getRecipeLogic().getProgress() > 0,
                    "A powered forge keeps working");
            started[0] = true;
        }).thenWaitUntil(() -> helper.assertTrue(level.getBlockState(bedrock).isAir(), "The forge explodes"))
                .thenExecuteAfter(20, () -> {
                    helper.assertTrue(level.getBlockState(center).isAir(), "The controller goes first");
                    helper.assertTrue(level.getBlockState(claimed).is(Blocks.STONE), "Claim mods can protect blocks");
                    helper.assertTrue(level.getBlockState(beyond).is(Blocks.STONE), "Blocks out of reach stay");
                    helper.assertFalse(pig.isAlive(), "The explosion kills");
                    for (var pos : BlockPos.withinManhattan(center, 3, 3, 3)) {
                        helper.assertTrue(pos.equals(claimed) || level.getBlockState(pos).isAir(),
                                "Nothing is left at " + pos);
                    }
                    NeoForge.EVENT_BUS.unregister(claim);
                    StellarForgeMachine.blastRadius = usual;
                }).thenSucceed();
    }
}
