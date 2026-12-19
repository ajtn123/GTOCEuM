// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.fluid.potion.PotionFluidHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.HashSet;

/** Checks of what the GregTech fork changes for the pack, in the machines the pack plays with. */
final class GregTechForkTest {
    private GregTechForkTest() {}

    static void check(GameTestHelper h) {
        var brewery = new BlockPos(1, 2, 1);
        h.setBlock(brewery, GTMachines.BREWERY[GTValues.MV].get().getBlock());
        h.setBlock(new BlockPos(8, 5, 8), GTMultiMachines.ACTIVE_TRANSFORMER.get().getBlock());
        h.runAfterDelay(2, () -> {
            potions(h, (SimpleTieredMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(brewery)));
            transformer(h, (MultiblockControllerMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(new BlockPos(8, 5, 8))));
            h.succeed();
        });
    }

    /** A potion fluid keeps which potion it is through a brewery. */
    private static void potions(GameTestHelper h, SimpleTieredMachine brewery) {
        brewery.importItems.setStackInSlot(0, new ItemStack(Items.SUGAR));
        brewery.importFluids.setFluidInTank(0, PotionFluidHelper.getFluidFromPotion(Potions.AWKWARD, 1000));
        var found = brewery.getRecipeLogic().searchRecipe();
        h.assertTrue(found.hasNext(), "Sugar goes into an Awkward Potion");
        var recipe = found.next();
        h.assertTrue(holds(RecipeHelper.getOutputFluids(recipe).getFirst(), Potions.SWIFTNESS),
                "It makes a Potion of Swiftness: " + RecipeHelper.getOutputFluids(recipe));
        var logic = brewery.getRecipeLogic();
        brewery.energyContainer.changeEnergy(brewery.energyContainer.getEnergyCapacity());
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking(), "The brewery starts: " + logic.getBestFailureReason());
        for (int tick = 0; tick <= 400 && brewery.exportFluids.getFluidInTank(0).isEmpty(); tick++) {
            brewery.energyContainer.changeEnergy(brewery.energyContainer.getEnergyCapacity());
            logic.serverTick();
        }
        h.assertTrue(holds(brewery.exportFluids.getFluidInTank(0), Potions.SWIFTNESS),
                "The tank holds that potion: " + brewery.exportFluids.getFluidInTank(0));

        // The recipe viewers show each brew once.
        GTRecipeTypes.BREWING_RECIPES.get().buildRepresentativeRecipes();
        var ids = new HashSet<>();
        int brews = 0;
        for (GTRecipe shown : GTRecipeTypes.BREWING_RECIPES.get().getRecipesInCategory(GTRecipeTypes.BREWING_RECIPES.get().getCategory())) {
            if (!shown.getId().getPath().contains("potion/")) continue;
            brews++;
            ids.add(shown.getId());
        }
        h.assertTrue(brews > 30 && ids.size() == brews, brews + " brews have " + ids.size() + " names");
    }

    private static boolean holds(FluidStack fluid, Holder<Potion> potion) {
        return fluid.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(potion);
    }

    /** An Active Transformer that lost its outputs forms again once it has them back. */
    private static void transformer(GameTestHelper h, MultiblockControllerMachine transformer) {
        var level = h.getLevel();
        var controller = transformer.getBlockPos();
        var center = controller.relative(transformer.getFrontFacing().getOpposite());
        for (var pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            if (!pos.equals(controller)) level.setBlockAndUpdate(pos, (pos.equals(center) ? GTBlocks.SUPERCONDUCTING_COIL :
                    GTBlocks.HIGH_POWER_CASING).getDefaultState());
        }
        var output = center.above();
        level.setBlockAndUpdate(center.below(), GTMachines.ENERGY_INPUT_HATCH[GTValues.HV].get().getBlock().defaultBlockState());
        transformer.checkAndFormStructure();
        h.assertFalse(transformer.isFormed(), "Without an output it does not form");
        level.setBlockAndUpdate(output, GTMachines.ENERGY_OUTPUT_HATCH[GTValues.HV].get().getBlock().defaultBlockState());
        transformer.checkAndFormStructure();
        h.assertTrue(transformer.isFormed(), "With one it does: " + transformer.getDefaultPatternState().getErrors());
        level.setBlockAndUpdate(output, GTBlocks.HIGH_POWER_CASING.getDefaultState());
        transformer.checkAndFormStructure();
        h.assertFalse(transformer.isFormed(), "It stops without the output");
        level.setBlockAndUpdate(output, GTMachines.ENERGY_OUTPUT_HATCH[GTValues.HV].get().getBlock().defaultBlockState());
        transformer.checkAndFormStructure();
        h.assertTrue(transformer.isFormed(), "It forms again with it back: " + transformer.getDefaultPatternState().getErrors());
    }
}
