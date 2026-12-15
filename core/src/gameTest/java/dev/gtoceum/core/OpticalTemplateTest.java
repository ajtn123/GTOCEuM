// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.blockentity.OpticalPipeBlockEntity;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.item.GTDataComponents;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.AssemblyLineMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.research.DataBankMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.DataAccessHatchMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.OpticalDataHatchMachine;
import com.gregtechceu.gtceu.utils.ResearchManager;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.ResearchTemplate;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.machine.multiblock.part.WirelessOpticalDataHatchMachine;
import dev.gtoceum.core.common.recipe.condition.ResearchCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** Continue the export test on the same receiving team's line, replacing the local data hatch. */
final class OpticalTemplateTest {
    static void check(GameTestHelper helper, AssemblyLineMachine line, DataAccessHatchMachine local, UUID team,
                      ItemStack stick, GTRecipe motor, GTRecipe pump, GTRecipe advanced) {
        var level = helper.getLevel();
        var scannerPos = new BlockPos(4, 2, 2);
        helper.setBlock(scannerPos, GTMachines.SCANNER[GTValues.LuV].get().getBlock());
        var history = TeamResearch.get(level);
        for (int tier = GTValues.ZPM; tier <= GTValues.UHV; tier++)
            history.contribute(team, ResearchNode.component(tier), Long.MAX_VALUE);
        var module = ResearchTemplate.write(level, team, advanced, GTItems.TOOL_DATA_MODULE.asStack());
        helper.assertTrue(!module.isEmpty() && !local.importItems.insertItem(0, module, true).isEmpty(),
                "UHV data modules require a bank");
        var templates = ResearchTemplate.templates(level.recipeAccess().recipeMap())
                .filter(r -> ResearchTemplate.exportName(r).startsWith("suprachronal_assembly_line/")).toList();
        helper.assertTrue(templates.stream().filter(r -> ResearchTemplate.exportName(r).startsWith(
                        "suprachronal_assembly_line/max_")).count() == 9 &&
                        templates.stream().filter(r -> ResearchTemplate.exportName(r).startsWith(
                                "suprachronal_assembly_line/suprachronal_circuit_")).count() == 15 &&
                        ResearchTemplate.exportName(motor).equals("electric_motor_luv"),
                "List nine MAX components and fifteen suprachronal circuit templates alongside the original short names");
        var max = templates.stream().filter(r -> ResearchTemplate.exportName(r).equals(
                "suprachronal_assembly_line/max_electric_motor")).findFirst().orElseThrow();
        var blank = GTOItems.CLOSED_TIMELIKE_CURVE_GUIDANCE_UNIT.asStack();
        helper.assertTrue(ResearchTemplate.write(level, team, max, blank).isEmpty(), "MAX requires its own unlock");
        for (int tier = GTValues.UEV; tier <= GTValues.MAX; tier++)
            history.contribute(team, ResearchNode.component(tier), Long.MAX_VALUE);
        var guidance = ResearchTemplate.write(level, team, max, blank);
        helper.assertTrue(!guidance.isEmpty() && !local.importItems.insertItem(0, guidance, true).isEmpty(),
                "The MAX guidance unit is bank-only");

        var pos = local.getBlockPos();
        line.invalidateStructure();
        level.setBlockAndUpdate(pos, GTResearchMachines.DATA_HATCH_RECEIVER.get().getBlock().defaultBlockState());
        var receiver = (OpticalDataHatchMachine) MetaMachine.getMachine(level, pos);
        receiver.setFrontFacing(Direction.UP);
        line.checkAndFormStructure();
        var bank = buildBank(helper, pos.above(3).north(2));
        var power = bank.getParts().stream().filter(EnergyHatchPartMachine.class::isInstance)
                .map(p -> ((EnergyHatchPartMachine) p).energyContainer).findFirst().orElseThrow();
        var slots = bank.getParts().stream().filter(DataAccessHatchMachine.class::isInstance)
                .map(p -> ((DataAccessHatchMachine) p).importItems).findFirst().orElseThrow();
        helper.assertTrue(slots.insertItem(0, stick, false).isEmpty() && slots.insertItem(1, module, false).isEmpty() &&
                slots.insertItem(3, guidance, false).isEmpty(), "The bank must accept all three exported carriers");
        helper.assertTrue(level.isEmptyBlock(pos.above()), "Clear optical route");
        level.setBlockAndUpdate(pos.above(), GTBlocks.OPTICAL_PIPES[0].get().defaultBlockState());
        var pipe = (OpticalPipeBlockEntity) level.getBlockEntity(pos.above());
        helper.runAfterDelay(3, () -> {
            var scanner = (SimpleTieredMachine) MetaMachine.getMachine(level, helper.absolutePos(scannerPos));
            checkCopies(helper, scanner, module, stick);
            helper.assertTrue(line.isFormed() && bank.isFormed(), "Bank and optical assembly line must remain formed");
            pipe.setConnection(Direction.DOWN, true, false);
            pipe.setConnection(Direction.UP, true, false);
            helper.assertFalse(allowed(line, advanced), "An unpowered bank cannot serve a template");
            power.changeEnergy(power.getEnergyCapacity());
        });
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(bank.getRecipeLogic().isWorking(), "The data bank must draw power");
            helper.assertTrue(allowed(line, motor) && allowed(line, advanced) && !allowed(line, pump),
                    "The remote line must see the stored motor recipes only");
            helper.assertTrue(allowed(line, max) && receiver.isRecipeAvailable(max) &&
                    templates.stream().filter(receiver::isRecipeAvailable).count() == 1,
                    "One guidance unit must supply only its own MAX template over the same cable");
            slots.extractItem(3, 1, false);
            helper.assertFalse(allowed(line, max), "Removing the guidance unit revokes its template");
            slots.insertItem(2, stick.copy(), false);
            slots.extractItem(0, 1, false);
            helper.assertTrue(allowed(line, motor), "A duplicate template keeps the recipe available");
            slots.extractItem(2, 1, false);
            helper.assertTrue(!allowed(line, motor) && allowed(line, advanced), "Revoke only the last removed template");
            power.changeEnergy(-power.getEnergyStored());
        });
        helper.runAfterDelay(14, () -> {
            helper.assertFalse(allowed(line, advanced), "Power loss revokes access");
            power.changeEnergy(power.getEnergyCapacity());
        });
        helper.runAfterDelay(18, () -> {
            helper.assertTrue(allowed(line, advanced), "Power restoration reconnects templates");
            level.removeBlock(pos.above(), false);
        });
        helper.runAfterDelay(22, () -> {
            helper.assertFalse(allowed(line, advanced), "Removing the optical pipe revokes access");
            line.invalidateStructure();
            bank.invalidateStructure();
            level.setBlockAndUpdate(pos, GTOMachines.WIRELESS_DATA_HATCH_RECEIVER.get().getBlock().defaultBlockState());
            level.setBlockAndUpdate(pos.above(2), GTOMachines.WIRELESS_DATA_HATCH_TRANSMITTER.get().getBlock().defaultBlockState());
            var rx = (WirelessOpticalDataHatchMachine) MetaMachine.getMachine(level, pos);
            var tx = (WirelessOpticalDataHatchMachine) MetaMachine.getMachine(level, pos.above(2));
            rx.setOwnerUUID(team);
            tx.setOwnerUUID(team);
            line.checkAndFormStructure();
            bank.checkAndFormStructure();
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(bank.isFormed() && line.isFormed() && allowed(line, advanced),
                        "The same powered bank must serve a wireless line");
                rx.setChannel(3);
                helper.assertFalse(allowed(line, advanced), "Channel isolation");
                tx.setChannel(3);
                helper.assertTrue(allowed(line, advanced), "Retuning reconnects the bank");
                tx.setOwnerUUID(UUID.randomUUID());
                helper.assertFalse(allowed(line, advanced), "Reassigning a transmitter revokes access immediately");
                helper.succeed();
            });
        });
    }

    private static void checkCopies(GameTestHelper helper, SimpleTieredMachine scanner, ItemStack module, ItemStack stick) {
        var copier = GTRecipeTypes.SCANNER_RECIPES.get().getCustomRecipeLogicRunners().stream()
                .filter(ResearchManager.DataStickCopyScannerLogic.class::isInstance).findFirst().orElseThrow();
        var input = scanner.importItems;
        input.setStackInSlot(0, GTItems.TOOL_DATA_STICK.asStack());
        input.setStackInSlot(1, module.copy());
        helper.assertTrue(copier.createCustomRecipe(scanner) == null, "A scanner cannot downgrade a bank-only template");
        input.setStackInSlot(0, stick.copy());
        helper.assertTrue(copier.createCustomRecipe(scanner) == null, "A scanner cannot overwrite another template");
        input.setStackInSlot(0, GTItems.TOOL_DATA_MODULE.asStack());
        helper.assertTrue(copier.createCustomRecipe(scanner) != null, "Allow a backup on matching blank media");
        var ordinary = GTItems.TOOL_DATA_STICK.asStack();
        ordinary.set(GTDataComponents.RESEARCH_ITEM,
                new ResearchManager.ResearchItem("gtceu:test_backup", GTRecipeTypes.ASSEMBLY_LINE_RECIPES.get()));
        input.setStackInSlot(0, ordinary);
        input.setStackInSlot(1, GTItems.TOOL_DATA_STICK.asStack());
        helper.assertTrue(copier.createCustomRecipe(scanner) != null, "Ordinary GregTech backups must still work");
    }

    private static boolean allowed(AssemblyLineMachine line, GTRecipe recipe) {
        var gate = recipe.conditions.stream().filter(ResearchCondition.class::isInstance).findFirst().orElseThrow();
        return gate.check(recipe, line.getRecipeLogic());
    }

    static DataBankMachine buildBank(GameTestHelper helper, BlockPos center) {
        return buildBank(helper, center, false);
    }

    static DataBankMachine buildBank(GameTestHelper helper, BlockPos center, boolean wireless) {
        var level = helper.getLevel();
        for (int x = -2; x <= 2; x++) for (int y = -1; y <= 1; y++) for (int z = 0; z <= 2; z++) {
            var pos = center.offset(x, y, z);
            var block = Math.abs(x) == 2 ? GTBlocks.COMPUTER_HEAT_VENT.get() :
                    z == 0 ? GTBlocks.HIGH_POWER_CASING.get() : GTBlocks.COMPUTER_CASING.get();
            if (y == 0 && z == 0) {
                if (x == 0) block = GTResearchMachines.DATA_BANK.get().getBlock();
                if (x == 1) block = GTMachines.ENERGY_INPUT_HATCH[GTValues.LuV].get().getBlock();
                if (x == -1) block = GTMachines.AUTO_MAINTENANCE_HATCH.get().getBlock();
            }
            if (x == 0 && z == 2) {
                if (y == -1) block = wireless ? GTOMachines.WIRELESS_DATA_HATCH_TRANSMITTER.get().getBlock() :
                        GTResearchMachines.DATA_HATCH_TRANSMITTER.get().getBlock();
                if (y == 0) block = GTResearchMachines.DATA_ACCESS_HATCH.get().getBlock();
            }
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            var part = MetaMachine.getMachine(level, pos);
            if (part != null) part.setFrontFacing(z == 0 ? Direction.NORTH : y == -1 ? Direction.DOWN : Direction.SOUTH);
        }
        var bank = (DataBankMachine) MetaMachine.getMachine(level, center);
        bank.checkAndFormStructure();
        helper.assertTrue(bank.isFormed() && bank.getEnergyUsage() == 2 * DataBankMachine.EUT_PER_HATCH,
                "Form a two-hatch data bank");
        return bank;
    }
}
