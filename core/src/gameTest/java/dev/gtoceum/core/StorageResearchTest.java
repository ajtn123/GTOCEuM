// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.api.research.DataCrystal;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.machines.ExResearchMachines;
import dev.gtoceum.core.common.machine.multiblock.electric.research.DataFormTestingPlantMachine;
import dev.gtoceum.core.common.machine.multiblock.part.research.DataFormTestingPart;
import dev.gtoceum.core.common.machine.multiblock.part.research.SimpleResearchTagPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;

import java.util.UUID;

final class StorageResearchTest {
    static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var plant = (DataFormTestingPlantMachine) MachinePortTest.form(helper,
                ExResearchMachines.DATA_FORM_TESTING_PLANT.get(), new BlockPos(12, 5, 10));
        helper.assertTrue(plant.isFormed(), "Storage plant must form");
        var owner = UUID.randomUUID();
        plant.setOwnerUUID(owner);
        var port = plant.getParts().stream().filter(DataFormTestingPart.class::isInstance)
                .map(DataFormTestingPart.class::cast).findFirst().orElseThrow();
        var holder = plant.getParts().stream().filter(SimpleResearchTagPartMachine.class::isInstance)
                .map(SimpleResearchTagPartMachine.class::cast).findFirst().orElseThrow();
        holder.setOwnerUUID(owner);
        holder.getInventory().setStackInSlot(0, GTOItems.DATA_CRYSTAL_MK1.asStack());
        var back = plant.getFrontFacing().getOpposite();
        port.setFrontFacing(back);
        var supply = port.getBlockPos().relative(back);
        helper.assertTrue(level.isEmptyBlock(supply), "ME port must face outward");
        level.setBlockAndUpdate(supply, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        helper.runAfterDelay(65, () -> {
            helper.assertTrue(port.isOnline(), "The testing interface must be online");
            var storage = port.getMainNode().getGrid().getStorageService().getInventory();
            var source = IActionSource.empty();
            var iron = AEItemKey.of(Items.IRON_INGOT);
            var gold = AEItemKey.of(Items.GOLD_INGOT);
            helper.assertTrue(storage.insert(iron, 1, Actionable.MODULATE, source) == 0, "Idle plant must reject writes");
            var bus = plant.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                    .map(ItemBusPartMachine.class::cast).findFirst().orElseThrow().getInventory().storage;
            bus.insertItem(0, AEItems.CELL_COMPONENT_1K.stack(), false);
            bus.insertItem(1, IntCircuitBehaviour.stack(1), false);
            var logic = plant.getRecipeLogic();
            var power = plant.getEnergyContainer();
            power.changeEnergy(power.getEnergyCapacity());
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking() && bus.getStackInSlot(0).isEmpty(),
                    "Consume a 1k component on circuit 1 " + logic.getBestFailureReason());
            helper.assertTrue(storage.insert(iron, Long.MAX_VALUE, Actionable.SIMULATE, source) == 8192 &&
                    storage.insert(iron, 1, Actionable.MODULATE, source) == 1 &&
                    storage.insert(gold, 8192, Actionable.MODULATE, source) == 8184 &&
                    storage.insert(iron, 1, Actionable.MODULATE, source) == 0, "Account for a partial byte exactly once");
            int ticks = logic.getMaxProgress();
            for (int i = 0; i < ticks; i++) {
                power.changeEnergy(power.getEnergyCapacity());
                logic.serverTick();
            }
            helper.assertTrue(logic.isWorking() && logic.getMaxProgress() == 1700 &&
                    storage.insert(iron, 1, Actionable.MODULATE, source) == 0 &&
                    DataCrystal.read(holder.getInventory().getStackInSlot(0)) == null,
                    "Analysis costs 400 ticks plus 65 fragmentation units");
            for (int i = 0; i < 1700; i++) {
                power.changeEnergy(power.getEnergyCapacity());
                logic.serverTick();
            }
            var sample = DataCrystal.read(holder.getInventory().getStackInSlot(0));
            helper.assertTrue(sample != null && sample.points().get(ResearchTag.DATA_STORAGE) == 20 &&
                    logic.isIdle(), "Two keys at full 1k capacity produce 20 storage points once");
            helper.succeed();
        });
    }
}
