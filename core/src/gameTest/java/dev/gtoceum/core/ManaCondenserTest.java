// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.api.pattern.StructureModules;
import dev.gtoceum.core.common.data.machines.MagicMultiblocks;
import dev.gtoceum.core.common.data.machines.ManaMachine;
import dev.gtoceum.core.common.machine.mana.ManaCondenserMachine;
import dev.gtoceum.core.common.machine.mana.ManaHatchPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static com.gregtechceu.gtceu.api.GTValues.HV;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.gem;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.ingot;
import static dev.gtoceum.core.common.data.GTOMaterials.*;

final class ManaCondenserTest {
    static void check(GameTestHelper helper) {
        var condenser = (ManaCondenserMachine) MachinePortTest.form(helper, MagicMultiblocks.MANA_CONDENSER.get(),
                new BlockPos(24, 26, 24)); // The root reaches 21 blocks below.
        helper.assertTrue(StructureModules.has(condenser, ManaCondenserMachine.STANDARD_FORM.nameKey()) &&
                !StructureModules.has(condenser, ManaCondenserMachine.ALFHEIM_FORM.nameKey()),
                "The preview builds the standard form");
        helper.assertTrue(condenser.requiredForm() == ManaCondenserMachine.STANDARD_FORM,
                "Outside Alfheim the condenser needs the standard form");
        if (!Boolean.getBoolean("gtoceum.smoke.reload")) {
            helper.succeed();
            return;
        }
        var gaiasteel = recipe(helper, "mana_condenser/gaiasteel_ingot");
        helper.assertTrue(RecipeHelper.getOutputItems(gaiasteel).getFirst().getCount() == 9 &&
                RecipeHelper.getInputFluids(gaiasteel).stream().anyMatch(fluid -> fluid.is(Gaiasteel.getFluid()) &&
                        fluid.getAmount() == 576), "Gaiasteel needs 576 mB of its own fluid to make nine ingots");
        recipe(helper, "assembler/mana_condenser");
        var level = helper.getLevel();
        var manaPos = condenser.getParts().stream().filter(ManaHatchPartMachine.class::isInstance).findFirst()
                .orElseThrow().getBlockPos();
        level.setBlockAndUpdate(manaPos, ManaMachine.MANA_INPUT_HATCH[HV].getBlock().defaultBlockState());
        var inputPos = bus(condenser, IO.IN).getBlockPos();
        level.setBlockAndUpdate(inputPos, GTMachines.ITEM_IMPORT_BUS[HV].getBlock().defaultBlockState());
        // The structure is too tall for the test's own chunk to hold, so tick the controller's. The runner releases it
        // after the batch; releasing it here would stop neighbouring tests in the same chunk.
        int chunkX = condenser.getBlockPos().getX() >> 4, chunkZ = condenser.getBlockPos().getZ() >> 4;
        level.setChunkForced(chunkX, chunkZ, true);
        helper.startSequence().thenIdle(3).thenExecute(() -> {
            condenser.checkAndFormStructure();
            helper.assertTrue(condenser.isFormed(), "The condenser forms with HV mana and item hatches");
            var input = ((ItemBusPartMachine) MetaMachine.getMachine(level, inputPos)).getInventory().storage;
            input.setStackInSlot(0, stack("botania:ender_air_bottle", 2));
            input.setStackInSlot(1, ChemicalHelper.get(gem, Dragonstone, 2));
            input.setStackInSlot(2, new ItemStack(Items.PHANTOM_MEMBRANE, 2));
            catalyst(condenser).tank.setFluidInTank(0, Aerialite.getFluid(144));
            helper.assertValueEqual(mana(condenser).insert(51_200L, false), 51_200L, "One 256/t batch fits");
            condenser.getRecipeLogic().findAndHandleRecipe();
            helper.assertTrue(condenser.getRecipeLogic().isActive(), "The Aerialite recipe starts in the standard form");
        }).thenWaitUntil(() -> {
            var result = bus(condenser, IO.OUT).getInventory().storage.getStackInSlot(0);
            helper.assertTrue(result.is(ChemicalHelper.get(ingot, Aerialite).getItem()) && result.getCount() == 3,
                    "The condenser makes three Aerialite ingots");
            helper.assertValueEqual(mana(condenser).getStored(), 0L, "The batch consumes exactly 51,200 mana");
            helper.assertValueEqual(catalyst(condenser).tank.getFluidInTank(0).getAmount(), 144,
                    "The Aerialite fluid is a catalyst and stays in the hatch");
        }).thenSucceed();
    }

    private static ItemBusPartMachine bus(ManaCondenserMachine machine, IO io) {
        return machine.getParts().stream().filter(ItemBusPartMachine.class::isInstance).map(ItemBusPartMachine.class::cast)
                .filter(part -> part.getInventory().getHandlerIO() == io).findFirst().orElseThrow();
    }

    private static FluidHatchPartMachine catalyst(ManaCondenserMachine machine) {
        return machine.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(hatch -> hatch.tank.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow();
    }

    private static NotifiableManaContainer mana(ManaCondenserMachine machine) {
        return machine.getParts().stream().filter(ManaHatchPartMachine.class::isInstance).findFirst().orElseThrow()
                .getTraitOrThrow(NotifiableManaContainer.class);
    }

    private static GTRecipe recipe(GameTestHelper helper, String path) {
        return (GTRecipe) helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id(path))).orElseThrow().value();
    }

    private static ItemStack stack(String id, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElseThrow(), count);
    }
}
