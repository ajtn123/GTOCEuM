// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.common.data.machines.MultiBlockG;
import dev.gtoceum.core.common.data.machines.GeneratorMultiblock;
import dev.gtoceum.core.common.machine.multiblock.generator.GeneratorArrayMachine;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.processing.ProcessingArrayMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.UUID;

public final class ArrayTest {
    private static ProcessingArrayMachine build(net.minecraft.server.level.ServerLevel level, BlockPos base, int tier) {
        for (int x = -1; x <= 1; x++) for (int z = 0; z <= 2; z++) for (int y = 0; y <= 2; y++) {
            if (x == 0 && z == 1 && y == 1) continue;
            var block = y == 1 ? GTBlocks.CASING_TEMPERED_GLASS.get() : ProcessingArrayMachine.getCasingState(tier);
            if (y == 0 && z == 0) block = switch (x) {
                case -1 -> GTMachines.ITEM_IMPORT_BUS[GTValues.MV].get().getBlock();
                case 1 -> GTMachines.ITEM_EXPORT_BUS[GTValues.MV].get().getBlock();
                default -> MultiBlockG.PROCESSING_ARRAY[tier].get().getBlock();
            };
            if (x == 0 && z == 2 && y == 0) block = GTMachines.ENERGY_INPUT_HATCH[GTValues.MV].get().getBlock();
            if (x == 0 && z == 0 && y == 2)
                block = dev.gtoceum.core.common.data.GTOMachines.MACHINE_ACCESS_INTERFACE.get().getBlock();
            if (x == 0 && z == 2 && y == 2) block = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock();
            level.setBlockAndUpdate(base.offset(x, y, z), block.defaultBlockState());
        }
        var array = (ProcessingArrayMachine) MetaMachine.getMachine(level, base);
        array.setFrontFacing(Direction.NORTH);
        array.checkAndFormStructure();
        return array;
    }

    public static void restart(net.minecraft.server.level.ServerLevel level, boolean restored) {
        var base = new BlockPos(516, 271, 523);
        var repair = base.east().south(2);
        if (!restored) {
            var array = build(level, base, GTValues.IV);
            var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Factory-Tester"));
            player.setItemInHand(InteractionHand.MAIN_HAND, GTMachines.MACERATOR[GTValues.LV].get().asStack(4));
            array.onUse(new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(base), Direction.NORTH, base, false)));
            var input = ((ItemBusPartMachine) MetaMachine.getMachine(level, base.west())).getInventory().storage;
            input.setStackInSlot(0, new ItemStack(Items.WHEAT, 4));
            array.getEnergyContainer().changeEnergy(array.getEnergyContainer().getEnergyCapacity());
            var logic = array.getRecipeLogic();
            logic.findAndHandleRecipe();
            for (int i = 0; i < 7; i++) logic.serverTick();
            if (!logic.isWorking() || logic.getProgress() != 7 || !input.getStackInSlot(0).isEmpty())
                throw new IllegalStateException("Processing array did not consume its four inputs");
            level.removeBlock(repair, false);
            if (array.isFormed()) throw new IllegalStateException("Processing array did not pause for repair");
        } else {
            var array = (ProcessingArrayMachine) MetaMachine.getMachine(level, base);
            level.setBlockAndUpdate(repair, ProcessingArrayMachine.getCasingState(GTValues.IV).defaultBlockState());
            array.checkStructurePattern(com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine.DEFAULT_STRUCTURE);
            array.checkAndFormStructure();
            var logic = array.getRecipeLogic();
            if (!array.isFormed() || array.getParallelLimit() != 4 || logic.getProgress() != 7)
                throw new IllegalStateException("Lost array or paid work across restart: " + logic.getProgress());
            for (int i = 0; i < 210; i++) logic.serverTick();
            var result = ((ItemBusPartMachine) MetaMachine.getMachine(level, base.east())).getInventory().storage.getStackInSlot(0);
            if (!result.is(Items.WHEAT_SEEDS) || result.getCount() != 32)
                throw new IllegalStateException("Interrupted job must resume once: " + result);
        }
    }

    static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Array-Tester"));
        for (int tier : new int[]{GTValues.IV, GTValues.LuV}) {
            var base = helper.absolutePos(new BlockPos(tier == GTValues.IV ? 4 : 10, 2, 3));
            var array = build(level, base, tier);
            var machine = GTMachines.MACERATOR[GTValues.LV].get();
            helper.assertTrue(array.isFormed() && array.accepts(machine.asStack(ProcessingArrayMachine.getMachineLimit(tier)))
                    && !array.accepts(machine.asStack(ProcessingArrayMachine.getMachineLimit(tier) + 1))
                    && !array.accepts(GTMachines.MACERATOR[GTValues.HV].get().asStack()), "Array slot and glass limits");
            var hit = new BlockHitResult(Vec3.atCenterOf(base), Direction.NORTH, base, false);
            player.setItemInHand(InteractionHand.MAIN_HAND, machine.asStack(4));
            var access = (dev.gtoceum.core.common.machine.multiblock.part.MachineAccessInterfacePartMachine)
                    MetaMachine.getMachine(level, base.above(2));
            access.onUse(new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND, hit));
            var port = level.getCapability(Capabilities.Item.BLOCK, base.above(2), Direction.UP);
            var macerator = ItemResource.of(machine.asStack());
            helper.assertTrue(port != null && port.size() == 1 && port.getResource(0).equals(macerator),
                    "Pipes must see the installed macerators");
            try (var tx = Transaction.openRoot()) {
                helper.assertTrue(port.extract(0, macerator, 2, tx) == 2, "Simulated machine removal");
                try (var nested = Transaction.open(tx)) {
                    helper.assertTrue(port.insert(0, macerator, 1, nested) == 1 && port.getAmountAsLong(0) == 3,
                            "Nested insertion must see the pending removal");
                }
                helper.assertTrue(port.getAmountAsLong(0) == 2, "Aborting the inner transfer changed the outer one");
                try (var nested = Transaction.open(tx)) {
                    helper.assertTrue(port.insert(0, macerator, 1, nested) == 1, "Retry the inner transfer");
                    nested.commit();
                }
                helper.assertTrue(port.getAmountAsLong(0) == 3, "The inner commit should be visible to the outer transfer");
            }
            helper.assertTrue(port.getAmountAsLong(0) == 4 && array.getParallelLimit() == 4,
                    "Rolled-back removal lost machines");
            try (var tx = Transaction.openRoot()) {
                helper.assertTrue(port.insert(0, ItemResource.of(Items.WHEAT), 1, tx) == 0 &&
                        port.extract(0, macerator, 2, tx) == 2, "Only machines can transfer");
                tx.commit();
            }
            try (var tx = Transaction.openRoot()) {
                helper.assertTrue(array.getParallelLimit() == 2 && port.insert(0, macerator, 2, tx) == 2,
                        "Pipes share the controller stack");
                tx.commit();
            }
            helper.assertTrue(player.getMainHandItem().isEmpty() && array.getParallelLimit() == 4 &&
                    array.getRecipeType() == GTRecipeTypes.MACERATOR_RECIPES.get(), "Four installed macerators");
            var input = ((ItemBusPartMachine) MetaMachine.getMachine(level, base.west())).getInventory().storage;
            var output = ((ItemBusPartMachine) MetaMachine.getMachine(level, base.east())).getInventory().storage;
            input.setStackInSlot(0, new ItemStack(Items.WHEAT, 4));
            var energy = array.getEnergyContainer();
            energy.changeEnergy(energy.getEnergyCapacity());
            var logic = array.getRecipeLogic();
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking() && logic.getLastRecipe().parallels == 4, "Start four parallel operations");
            try (var tx = Transaction.openRoot()) {
                helper.assertTrue(port.extract(0, macerator, 4, tx) == 0 && port.insert(0, macerator, 1, tx) == 0,
                        "Lock the machine stack during work");
                tx.commit();
            }
            for (int t = 0; t < 210 && output.getStackInSlot(0).isEmpty(); t++) logic.serverTick();
            helper.assertTrue(output.getStackInSlot(0).is(Items.WHEAT_SEEDS) && output.getStackInSlot(0).getCount() == 32
                    && input.getStackInSlot(0).isEmpty(), "Four wheat become 32 seeds");
            player.setShiftKeyDown(true);
            array.onUse(new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND, hit));
            player.setShiftKeyDown(false);
            helper.assertTrue(player.getMainHandItem().getCount() == 4 && array.getRecipeType() == GTRecipeTypes.DUMMY_RECIPES.get(),
                    "Return installed machines after completion");
        }
        var base = helper.absolutePos(new BlockPos(16, 2, 3));
        for (int x = -1; x <= 1; x++) for (int z = 0; z <= 2; z++) for (int y = 0; y <= 2; y++) {
            if (x == 0 && z == 1 && y == 1) continue;
            var block = y == 1 ? GTBlocks.CASING_TEMPERED_GLASS.get() : GTBlocks.CASING_STEEL_SOLID.get();
            if (y == 0 && z == 0) block = switch (x) {
                case -1 -> GTMachines.FLUID_IMPORT_HATCH[GTValues.HV].get().getBlock();
                case 1 -> GTMachines.ENERGY_OUTPUT_HATCH[GTValues.HV].get().getBlock();
                default -> GeneratorMultiblock.GENERATOR_ARRAY.get().getBlock();
            };
            if (x == 0 && z == 2 && y == 2) block = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock();
            level.setBlockAndUpdate(base.offset(x, y, z), block.defaultBlockState());
        }
        var generator = (GeneratorArrayMachine) MetaMachine.getMachine(level, base);
        generator.setFrontFacing(Direction.NORTH);
        generator.checkAndFormStructure();
        var turbine = GTMachines.STEAM_TURBINE[GTValues.LV].get();
        helper.assertTrue(generator.accepts(turbine.asStack(4)) && !generator.accepts(turbine.asStack(5)) &&
                !generator.accepts(GTMachines.MACERATOR[GTValues.LV].get().asStack()), "Generator filter and limit");
        var hit = new BlockHitResult(Vec3.atCenterOf(base), Direction.NORTH, base, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, turbine.asStack(4));
        generator.onUse(new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND, hit));
        var input = ((FluidHatchPartMachine) MetaMachine.getMachine(level, base.west())).tank;
        input.setFluidInTank(0, GTMaterials.Steam.getFluid(6400));
        var logic = generator.getRecipeLogic();
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isWorking() && logic.getLastRecipe().parallels == 5, "Four LV turbines run five batches");
        for (int i = 0; i < 21; i++) logic.serverTick();
        helper.assertTrue(input.getFluidInTank(0).isEmpty() && generator.getEnergyContainer().getEnergyStored() == 3200,
                "6,400 mB steam must yield 3,200 EU");
        helper.succeed();
    }
}
