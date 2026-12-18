// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.common.data.machines.MagicMultiblocks;
import dev.gtoceum.core.common.machine.mana.ManaHatchPartMachine;
import dev.gtoceum.core.common.data.machines.ManaMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import static com.gregtechceu.gtceu.api.GTValues.MV;

final class IndustrialAltarTest {
    static void check(GameTestHelper helper) {
        var altar = (WorkableMultiblockMachine) MachinePortTest.form(helper,
                MagicMultiblocks.INDUSTRIAL_ALTAR.get(), new BlockPos(2, 2, 2));
        if (!Boolean.getBoolean("gtoceum.smoke.reload")) {
            helper.succeed();
            return;
        }
        var level = helper.getLevel();
        var manaPos = manaPart(altar).getBlockPos();
        level.setBlockAndUpdate(manaPos, ManaMachine.MANA_INPUT_HATCH[MV].getBlock().defaultBlockState());
        var inputPos = bus(altar, IO.IN).getBlockPos();
        level.setBlockAndUpdate(inputPos, GTMachines.ITEM_IMPORT_BUS[MV].getBlock().defaultBlockState());
        helper.startSequence().thenIdle(3).thenExecute(() -> {
            altar.checkAndFormStructure();
            helper.assertTrue(altar.isFormed(), "Industrial Altar forms with real mana and item hatches");
            var mana = mana(altar);
            var input = ((ItemBusPartMachine) MetaMachine.getMachine(level, inputPos)).getInventory().storage;
            input.setStackInSlot(0, stack("botania:livingrock", 4));
            input.setStackInSlot(1, stack("botania:elementium_ingot", 4));
            input.setStackInSlot(2, stack("extrabotany:gilded_potato_mashed", 4));
            input.setStackInSlot(3, stack("extrabotany:spirit_fragment", 12));
            input.setStackInSlot(4, IntCircuitBehaviour.stack(1));
            helper.assertValueEqual(mana.insert(25_200L, false), 25_200L, "One 84/t batch fits in the mana hatch");
            altar.getRecipeLogic().findAndHandleRecipe();
            helper.assertTrue(altar.getRecipeLogic().isActive(), "The loaded Photonium batch starts");
        }).thenWaitUntil(() -> {
            var result = bus(altar, IO.OUT).getInventory().storage.getStackInSlot(0);
            helper.assertTrue(result.is(stack("extrabotany:photonium_ingot", 1).getItem()), "Native Photonium output");
            helper.assertValueEqual(result.getCount(), 8, "The original industrial batch yields eight ingots");
            helper.assertValueEqual(mana(altar).getStored(), 0L, "The batch consumes exactly 25,200 mana");
            for (int slot = 0; slot < 4; slot++) {
                helper.assertTrue(bus(altar, IO.IN).getInventory().storage.getStackInSlot(slot).isEmpty(), "Consumes input " + slot);
            }
        }).thenSucceed();
    }

    private static ItemBusPartMachine bus(WorkableMultiblockMachine altar, IO io) {
        return altar.getParts().stream().filter(ItemBusPartMachine.class::isInstance).map(ItemBusPartMachine.class::cast)
                .filter(part -> part.getInventory().getHandlerIO() == io).findFirst().orElseThrow();
    }

    private static NotifiableManaContainer mana(WorkableMultiblockMachine altar) {
        return manaPart(altar).getTraitOrThrow(NotifiableManaContainer.class);
    }

    private static MetaMachine manaPart(WorkableMultiblockMachine altar) {
        return altar.getParts().stream().filter(ManaHatchPartMachine.class::isInstance).findFirst().orElseThrow();
    }

    private static ItemStack stack(String id, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElseThrow(), count);
    }
}
