// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/noenergy/AlgaeFarmMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and built on GregTech Modern 8's workable multiblock with the core's
//   custom recipe logic in place of GTOLib's.
package dev.gtoceum.core.common.machine.multiblock.noenergy;

import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.common.data.GTOItems;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * The Algae Farm: every 10 seconds it grows 1 to 9 algae from 5,000 to 9,900 mB of water, ten times as many with
 * 10,000 mB of fermented biomass. An alga in the input buses picks the kind and, by fours, multiplies the harvest;
 * without one the kind is random.
 */
public final class AlgaeFarmMachine extends WorkableMultiblockMachine
                                    implements CustomRecipeLogic.Holder, IOwnRecipeModifier {

    private static final int BIOMASS = 10000;

    public AlgaeFarmMachine(BlockEntityCreationInfo info) {
        super(info, new CustomRecipeLogic());
    }

    public static List<Item> algae() {
        return List.of(GTOItems.BLUE_ALGAE.get(), GTOItems.BROWN_ALGAE.get(), GTOItems.GOLD_ALGAE.get(),
                GTOItems.GREEN_ALGAE.get(), GTOItems.RED_ALGAE.get());
    }

    private static GTRecipe recipe(boolean raise, ItemStack output) {
        var builder = GTRecipeBuilder.ofRaw().duration(200)
                .inputFluids(new FluidStack(Fluids.WATER, 100 * GTValues.random().nextInt(50) + 5000))
                .outputItems(output);
        if (raise) builder.inputFluids(GTMaterials.FermentedBiomass.getFluid(BIOMASS));
        return builder.build();
    }

    @Override
    public GTRecipe createCustomRecipe() {
        boolean raise = RecipeHelper.matchContents(this,
                GTRecipeBuilder.ofRaw().inputFluids(GTMaterials.FermentedBiomass.getFluid(BIOMASS)).build())
                .isSuccess();
        var random = GTValues.random();
        int amount = raise ? 10 : 1;
        amount += random.nextInt(9 * amount);
        List<Item> algae = algae();
        Item[] kind = new Item[1];
        long[] count = new long[1];
        forEachInputItem(stack -> {
            if (kind[0] == null && algae.contains(stack.getItem())) kind[0] = stack.getItem();
            if (stack.getItem() == kind[0]) count[0] += stack.getCount();
        });
        if (kind[0] != null) {
            return recipe(raise, new ItemStack(kind[0], (int) Math.min(Integer.MAX_VALUE,
                    amount * Math.max(1, count[0] / 4))));
        }
        return recipe(raise, new ItemStack(algae.get(random.nextInt(algae.size())), amount));
    }

    @Override
    public ModifierFunction getOwnModifier(GTRecipe recipe) {
        return ModifierFunction.IDENTITY;
    }
}
