// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.api.machine.multiblock.CoilCrossRecipeMultiblockMachine;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import dev.gtoceum.core.common.machine.multiblock.part.ProgrammableHatchPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class WiremillTest {
    static void check(GameTestHelper helper) {
        var def = MultiBlockA.MEGA_WIREMILL.get();
        var pos = new BlockPos(10, 5, 10);
        helper.setBlock(pos, def.getBlock());
        var level = helper.getLevel();
        var machine = (CoilCrossRecipeMultiblockMachine) MetaMachine.getMachine(level, helper.absolutePos(pos));
        machine.setFrontFacing(Direction.NORTH);
        MachinePortTest.formPlaced(level, def, machine.getBlockPos(), false);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(machine.isFormed() && machine.threadLimit() == 4, "Form the four-thread Mega Wiremill");
            var groups = machine.getParts().stream().filter(ProgrammableHatchPartMachine.class::isInstance)
                    .map(ProgrammableHatchPartMachine.class::cast).toList();
            helper.assertTrue(groups.size() == 2, "Two independent input groups");
            machine.cycleActiveRecipeType();
            for (var group : groups) group.selectProgram(true);
            var first = groups.getFirst().getInventory().storage;
            var second = groups.getLast().getInventory().storage;
            first.insertItem(0, new ItemStack(Items.COPPER_INGOT), false);
            second.insertItem(1, IntCircuitBehaviour.stack(1), false);
            var power = machine.getEnergyContainer();
            power.changeEnergy(power.getEnergyCapacity());
            var logic = machine.getRecipeLogic();
            logic.findAndHandleRecipe();
            helper.assertTrue(!logic.isWorking(), "One input cannot borrow another group's circuit");
            first.insertItem(1, IntCircuitBehaviour.stack(1), false);
            second.insertItem(0, new ItemStack(Items.GOLD_INGOT), false);
            logic.findAndHandleRecipe();
            logic.serverTick();
            helper.assertTrue(machine.runningRecipes() == 2, "Run both pinned wiremill jobs in fiber mode, got " +
                    machine.runningRecipes() + " " + logic.getBestFailureReason());
            var lookup = level.registryAccess();
            machine.invalidateStructure();
            var saved = logic.getSyncDataHolder().serializeNBT(lookup);
            logic.getSyncDataHolder().deserializeNBT(lookup, saved);
            machine.checkAndFormStructure();
            helper.assertTrue(machine.isFormed() && machine.runningRecipes() == 2 && first.getStackInSlot(0).isEmpty()
                    && second.getStackInSlot(0).isEmpty(), "Rebuild must recover both jobs without new inputs");
            for (int i = 0; i < 250; i++) {
                power.changeEnergy(power.getEnergyCapacity());
                logic.serverTick();
            }
            int copper = 0, gold = 0;
            for (var part : machine.getParts()) {
                if (!(part instanceof ItemBusPartMachine bus) || bus.getInventory().getHandlerIO() != IO.OUT) continue;
                var inv = bus.getInventory().storage;
                for (int i = 0; i < inv.getSlots(); i++) {
                    var stack = inv.getStackInSlot(i);
                    if (stack.is(ChemicalHelper.get(TagPrefix.wireGtSingle, GTMaterials.Copper).getItem())) copper += stack.getCount();
                    if (stack.is(ChemicalHelper.get(TagPrefix.wireGtSingle, GTMaterials.Gold).getItem())) gold += stack.getCount();
                }
            }
            helper.assertTrue(copper == 2 && gold == 2 && machine.runningRecipes() == 0, "Both recipes must complete exactly once");
            helper.succeed();
        });
    }
}
