// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.item.tool.GTToolType;
import com.gregtechceu.gtceu.api.item.tool.ToolHelper;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.MultiBlockG;
import dev.gtoceum.core.common.machine.generator.LightningRodMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.TreeGrowthSimulator;
import dev.gtoceum.core.common.machine.multiblock.part.InfiniteParallelHatch;
import dev.gtoceum.core.common.machine.multiblock.part.MirrorHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.VoidEnergyHatch;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.ModularHatchPartMachine;
import dev.gtoceum.core.common.machine.noenergy.ExhaustFanMachine;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

final class ForestryAndPartsTest {
    static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var tree = (TreeGrowthSimulator) MachinePortTest.form(helper, MultiBlockG.TREE_GROWTH_SIMULATOR.get(),
                new BlockPos(15, 4, 15));
        var feeds = level.getServer().getRecipeManager().recipeMap().byType(GTORecipeTypes.TREE_GROWTH_SIMULATOR_RECIPES.get());
        helper.assertTrue(tree.isFormed() && !feeds.isEmpty(), "Tree simulator structure and recipes");
        var recipe = feeds.iterator().next().value();
        helper.assertTrue(tree.getOwnModifier(recipe).apply(recipe) == null &&
                !TreeGrowthSimulator.accepts(new ItemStack(Items.STICK)) &&
                TreeGrowthSimulator.accepts(ToolHelper.get(GTToolType.AXE, GTMaterials.Steel)), "Require a GT felling tool");

        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Forester"));
        var base = tree.getBlockPos();
        var hit = new BlockHitResult(Vec3.atCenterOf(base), Direction.NORTH, base, false);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, ToolHelper.get(GTToolType.AXE, GTMaterials.Steel));
        tree.onUse(new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(player.getMainHandItem().isEmpty(), "Install axe in controller");
        tree.getRecipeLogic().setupRecipe(GTRecipeBuilder.ofRaw().duration(20).inputItems(Items.DIAMOND).build());
        tree.onUse(new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(player.getMainHandItem().getDamageValue() == 0, "Failed input must not damage the axe");
        tree.onUse(new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND, hit));
        tree.getRecipeLogic().setupRecipe(GTRecipeBuilder.ofRaw().duration(20).outputItems(Items.OAK_LOG).build());
        tree.onUse(new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(player.getMainHandItem().getDamageValue() == 1, "Successful input wears the axe once");

        var pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, GTOMachines.INFINITE_PARALLEL_HATCH.get().getBlock());
        var parallel = (InfiniteParallelHatch) MetaMachine.getMachine(level, helper.absolutePos(pos));
        helper.assertTrue(parallel.getCurrentParallel() == Integer.MAX_VALUE, "Uncapped parallel control");
        parallel.setCurrentParallel(0);
        helper.assertTrue(parallel.getCurrentParallel() == 1, "Minimum one operation");
        parallel.setCurrentParallel(12345678);
        helper.assertTrue(parallel.getCurrentParallel() == 12345678, "Control above standard hatch range");

        pos = new BlockPos(7, 2, 4);
        helper.setBlock(pos, GTOMachines.VOID_ENERGY_HATCH.get().getBlock());
        var sink = ((VoidEnergyHatch) MetaMachine.getMachine(level, helper.absolutePos(pos))).energyContainer;
        helper.assertTrue(sink.addEnergy(5000000000L) == 5000000000L && sink.getEnergyStored() == 0 &&
                sink.removeEnergy(10) == 0, "Voided EU must never be extractable");

        pos = new BlockPos(12, 2, 4);
        helper.setBlock(pos, GTOMachines.MODULAR_CONFIGURATION_MAINTENANCE_HATCH.get().getBlock());
        var hatch = (ModularHatchPartMachine) MetaMachine.getMachine(level, helper.absolutePos(pos));
        var duplicate = new ItemStack(GTOMachines.ELECTRIC_HEATER.asItem());
        helper.assertTrue(hatch.temperature() == -1 && !hatch.controlsGravity() &&
                hatch.install(duplicate.copy()) && !hatch.install(duplicate) && duplicate.getCount() == 1 &&
                hatch.temperature() == 293, "A single heater controls temperature");
        helper.assertTrue(hatch.install(new ItemStack(GTOMachines.GRAVITY_CONFIGURATION_HATCH.asItem())) &&
                hatch.install(new ItemStack(GTOMachines.VACUUM_CONFIGURATION_HATCH.asItem())) &&
                hatch.install(new ItemStack(GTOMachines.STERILE_CONFIGURATION_CLEANING_MAINTENANCE_HATCH.asItem())) &&
                hatch.controlsGravity() && hatch.getVacuumTier() == 4, "Independent maintenance modules");
        hatch.setTemperature(9000);
        hatch.setCurrentGravity(100);
        helper.assertTrue(hatch.temperature() == 4800 && hatch.getCurrentGravity() == 100, "Modules allow settings");
        for (int i = 0; i < 4; i++) helper.assertTrue(!hatch.removeModule().isEmpty(), "Return installed modules");
        helper.assertTrue(hatch.removeModule().isEmpty() && hatch.temperature() == -1 &&
                !hatch.controlsGravity() && hatch.getVacuumTier() == 0, "Clear all module effects");
        hatch.setCurrentGravity(0);
        helper.assertTrue(hatch.getCurrentGravity() == 100, "Gravity needs its module");

        pos = new BlockPos(21, 4, 5);
        helper.setBlock(pos, GTOMachines.EXHAUST_FAN.get().getBlock());
        var fan = (ExhaustFanMachine) MetaMachine.getMachine(level, helper.absolutePos(pos));
        helper.assertTrue(fan.isFrontFaceFree(), "Open exhaust");
        level.setBlockAndUpdate(fan.getBlockPos().relative(fan.getFrontFacing(), 3), Blocks.STONE.defaultBlockState());
        helper.assertTrue(!fan.isFrontFaceFree(), "Blocked third exhaust block");

        var mirrorPos = new BlockPos(3, 5, 20);
        var sourcePos = new BlockPos(3, 5, 25);
        helper.setBlock(mirrorPos, GTOMachines.MIRROR_HATCH.get().getBlock());
        helper.setBlock(sourcePos, GTMachines.ITEM_IMPORT_BUS[GTValues.HV].get().getBlock());
        var mirror = (MirrorHatchPartMachine) MetaMachine.getMachine(level, helper.absolutePos(mirrorPos));
        var bus = (ItemBusPartMachine) MetaMachine.getMachine(level, helper.absolutePos(sourcePos));
        var owner = UUID.randomUUID();
        mirror.setOwnerUUID(owner);
        bus.setOwnerUUID(UUID.randomUUID());
        helper.assertTrue(!mirror.bind(bus.getBlockPos()), "Cannot link another team's storage");
        bus.setOwnerUUID(owner);
        bus.getInventory().storage.setStackInSlot(0, new ItemStack(Items.DIAMOND, 3));
        helper.assertTrue(mirror.bind(bus.getBlockPos()), "Connect same-team bus");
        var handlers = mirror.getRecipeHandlers().getFirst().getCapability(ItemRecipeCapability.CAP);
        helper.assertTrue(handlers.stream().anyMatch(h -> h.getTotalContentAmount() == 3), "See real inventory");
        bus.setOwnerUUID(UUID.randomUUID());
        helper.assertTrue(handlers.stream().allMatch(h -> h.getContents().isEmpty()), "Revoke cached access on owner change");
        bus.setOwnerUUID(owner);
        helper.setBlock(sourcePos, Blocks.AIR);
        helper.assertTrue(handlers.stream().allMatch(h -> h.getContents().isEmpty()), "Removed target cannot supply items");

        pos = new BlockPos(27, 4, 6);
        helper.setBlock(pos, GTOMachines.LIGHTNING_ROD[GTValues.EV].get().getBlock());
        var rod = (LightningRodMachine) MetaMachine.getMachine(level, helper.absolutePos(pos));
        var power = rod.getTrait(NotifiableEnergyContainer.class);
        helper.assertTrue(power.getEnergyStored() == 0 && power.getOutputVoltage() == GTValues.V[GTValues.HV] &&
                power.getOutputAmperage() == 256 && power.getInputAmperage() == 0, "Lightning output ratings");
        var conductor = Blocks.LIGHTNING_ROD.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
        helper.setBlock(pos.above(), conductor);
        ((LightningRodBlock) conductor.getBlock()).onLightningStrike(conductor, level, helper.absolutePos(pos.above()));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(power.getEnergyStored() > 0 && power.getEnergyStored() <= power.getEnergyCapacity(),
                    "A powered rod charges the generator");
            helper.succeed();
        });
    }
}
