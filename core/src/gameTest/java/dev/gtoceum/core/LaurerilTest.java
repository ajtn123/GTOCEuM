// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.api.machine.multiblock.ProductionModifiers;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.MagicMultiblocks;
import dev.gtoceum.core.common.data.machines.ManaMachine;
import dev.gtoceum.core.common.machine.mana.ManaHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.ACMHatchPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import velrondevs.botania.api.BotaniaCapabilities;

import java.util.List;

import static com.gregtechceu.gtceu.api.GTValues.MV;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.ingot;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.plate;

final class LaurerilTest {
    static void check(GameTestHelper helper) {
        var machine = (WorkableMultiblockMachine) MachinePortTest.form(helper,
                MagicMultiblocks.LARGE_PERFUSION_DEVICE.get(), new BlockPos(2, 2, 2));
        helper.assertTrue(machine.isFormed(), "The Large Perfusion Device must form from its actual structure");
        checkDurationModifiers(helper, machine);
        if (!Boolean.getBoolean("gtoceum.smoke.reload")) {
            helper.succeed();
            return;
        }
        var level = helper.getLevel();
        var manaPos = machine.getParts().stream().filter(ManaHatchPartMachine.class::isInstance)
                .findFirst().orElseThrow().getBlockPos();
        var inputPos = machine.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast).filter(bus -> bus.getInventory().getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().getBlockPos();
        level.setBlockAndUpdate(manaPos, ManaMachine.MANA_INPUT_HATCH[MV].getBlock().defaultBlockState());
        level.setBlockAndUpdate(inputPos, GTMachines.ITEM_IMPORT_BUS[MV].getBlock().defaultBlockState());
        helper.runAfterDelay(3, () -> {
            machine.checkAndFormStructure();
            helper.assertTrue(machine.isFormed(), "The structure accepts the MV hatch and input bus");
            var hatch = MetaMachine.getMachine(level, manaPos).getTraitOrThrow(NotifiableManaContainer.class);
            var receiver = level.getCapability(BotaniaCapabilities.MANA_RECEIVER, manaPos, Direction.UP);
            helper.assertTrue(receiver != null, "The placed hatch accepts native mana");
            var input = ((ItemBusPartMachine) MetaMachine.getMachine(level, inputPos)).getInventory().storage;
            var output = machine.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                    .map(ItemBusPartMachine.class::cast).filter(bus -> bus.getInventory().getHandlerIO() == IO.OUT)
                    .findFirst().orElseThrow().getInventory().storage;
            var ingredients = List.of(ChemicalHelper.get(plate, GTOMaterials.Runerock),
                    ChemicalHelper.get(ingot, GTOMaterials.Thaumium), ChemicalHelper.get(ingot, GTOMaterials.WhiteWax),
                    ChemicalHelper.get(ingot, GTOMaterials.InfusedGold), ChemicalHelper.get(ingot, GTOMaterials.Herbs),
                    IntCircuitBehaviour.stack(5));
            receiver.receiveMana(399);
            for (int i = 0; i < ingredients.size(); i++) input.setStackInSlot(i, ingredients.get(i));
            var logic = machine.getRecipeLogic();
            logic.findAndHandleRecipe();
            helper.assertFalse(logic.isActive(), "Laureril needs at least one tick's full mana rate to start");
            helper.assertValueEqual(hatch.getStored(), 399L, "An unsuccessful match must not debit the hatch");
            receiver.receiveMana(9_601);
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isActive(), "The loaded Laureril infusion starts at 400 mana/t");
            var viewer = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
            helper.assertValueEqual(dev.gtoceum.core.integration.jade.MachineReadings.read(machine, viewer)
                    .getLongOr("mana", 0), 400L, "Jade shows the infusion's mana use");
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(logic.isActive() && logic.getProgress() > 0, "Infusion is still running partway through");
                helper.assertValueEqual(hatch.getStored(), 10_000L - 400L * logic.getProgress(), "Mana is debited each working tick");
            });
            helper.succeedWhen(() -> {
                var result = output.getStackInSlot(0);
                helper.assertTrue(result.is(ChemicalHelper.get(ingot, GTOMaterials.Laureril).getItem()),
                        "The actual multiblock produces Laureril");
                helper.assertValueEqual(result.getCount(), 1, "One infusion yields one ingot");
                helper.assertValueEqual(hatch.getStored(), 0L, "One infusion consumes precisely 10,000 mana");
                for (int slot = 0; slot < 5; slot++) {
                    helper.assertTrue(input.getStackInSlot(slot).isEmpty(), "All five infusion ingredients are consumed");
                }
            });
        });
    }

    private static void checkDurationModifiers(GameTestHelper helper, MetaMachine machine) {
        var type = GTORecipeTypes.INFUSER_CORE_RECIPES;
        var ordinary = type.recipeBuilder(GtoceumCore.id("ordinary_duration_test")).duration(100).build();
        var magic = type.recipeBuilder(GtoceumCore.id("mana_duration_test")).duration(100).MANAt(400).MANAt(-17).build();
        helper.assertValueEqual(ProductionModifiers.SWARM.getModifier(machine, ordinary).apply(ordinary).duration,
                5, "Production modifier still speeds up ordinary recipes");
        helper.assertValueEqual(ProductionModifiers.SWARM.getModifier(machine, magic).apply(magic).duration,
                100, "Production modifier preserves the duration of recipes with tick mana");

        var pos = helper.absolutePos(new BlockPos(0, 1, 0));
        helper.getLevel().setBlockAndUpdate(pos, GTOMachines.AUTO_CONFIGURATION_MAINTENANCE_HATCH.getBlock().defaultBlockState());
        var hatch = (ACMHatchPartMachine) MetaMachine.getMachine(helper.getLevel(), pos);
        hatch.setDurationMultiplier(ACMHatchPartMachine.minMultiplier());
        helper.assertValueEqual(hatch.modifyRecipe(ordinary).duration, Math.round(100 * hatch.getDurationMultiplier()),
                "ACM still applies its duration setting to an ordinary recipe");
        helper.assertValueEqual(hatch.modifyRecipe(magic).duration, 100, "ACM preserves the tick-mana budget");
    }
}
