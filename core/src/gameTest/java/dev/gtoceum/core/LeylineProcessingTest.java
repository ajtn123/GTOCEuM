// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.WorkableTieredMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.common.data.GTMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.Arrays;

import static com.gregtechceu.gtceu.api.GTValues.LV;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;
import static dev.gtoceum.core.common.data.GTOItems.*;
import static dev.gtoceum.core.common.data.GTOMaterials.*;

final class LeylineProcessingTest {
    static void check(GameTestHelper helper) {
        String[] ores = {"origin_core_crystal", "star_blood_crystal", "soul_jade_crystal", "remnant_spirit_stone"};
        var washed = new ItemStack[] {SOURCE_SPIRIT_DEBRIS.asStack(), STAR_DEBRIS_SAND.asStack(),
                SOUL_SHADOW_DUST.asStack(), BONE_ASH_GRANULE.asStack()};
        var separated = new ItemStack[] {HOLY_ROOT_MYCELIUM.asStack(), VEIN_BLOOD_MUCUS.asStack(),
                CONSCIOUSNESS_THREAD.asStack(), SPIRIT_BONE_FRAGMENT.asStack()};
        var recipes = helper.getLevel().getServer().getRecipeManager();
        for (int i = 0; i < ores.length; i++) {
            var bath = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id(
                    "chemical_bath/" + ores[i] + "_crushed_ore_to_purified_ore"))).orElseThrow().value();
            var water = FluidRecipeCapability.CAP.of(bath.getInputContents(FluidRecipeCapability.CAP).getFirst().content());
            var fluids = SizedIngredientExtensions.getFluids(water);
            helper.assertTrue(water.amount() == 1000 && fluids.length > 0 && Arrays.stream(fluids)
                    .allMatch(stack -> stack.is(TheWaterFromTheWellOfWisdom.getFluid())),
                    ores[i] + " needs one bucket of Well of Wisdom water");
            assertByproduct(helper, bath, washed[i], 5000);
            var separator = (GTRecipe) recipes.byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id(
                    "electromagnetic_separator/" + ores[i] + "_pure_dust_to_dust"))).orElseThrow().value();
            assertByproduct(helper, separator, separated[i], 1000);
        }

        var bath = place(helper, 1, GTMachines.CHEMICAL_BATH[LV].getBlock());
        var separator = place(helper, 3, GTMachines.ELECTROMAGNETIC_SEPARATOR[LV].getBlock());
        bath.importItems.setStackInSlot(0, ChemicalHelper.get(crushed, OriginCoreCrystal));
        bath.importFluids.setFluidInTank(0, TheWaterFromTheWellOfWisdom.getFluid(1000));
        separator.importItems.setStackInSlot(0, ChemicalHelper.get(dustPure, OriginCoreCrystal));
        helper.onEachTick(() -> {
            bath.energyContainer.addEnergy(bath.energyContainer.getEnergyCapacity());
            separator.energyContainer.addEnergy(separator.energyContainer.getEnergyCapacity());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(has(bath, ChemicalHelper.get(crushedPurified, OriginCoreCrystal)), "Chemical Bath purifies Origin Core Crystal");
            helper.assertTrue(bath.importFluids.getFluidInTank(0).isEmpty(), "Chemical Bath spends Well of Wisdom water");
            helper.assertTrue(has(separator, ChemicalHelper.get(dust, OriginCoreCrystal)), "Separator produces Origin Core Crystal dust");
        });
    }

    private static void assertByproduct(GameTestHelper helper, GTRecipe recipe, ItemStack expected, int chance) {
        helper.assertTrue(recipe.getOutputContents(ItemRecipeCapability.CAP).stream().anyMatch(content ->
                content.chance() * 10000L == (long) chance * content.maxChance() && Arrays.stream(
                        SizedIngredientExtensions.getItems(ItemRecipeCapability.CAP.of(content.content())))
                        .anyMatch(stack -> stack.is(expected.getItem()) && stack.getCount() == 1)),
                "Expected one " + expected.getItem() + " with chance " + chance + "/10000");
    }

    private static WorkableTieredMachine place(GameTestHelper helper, int x, Block block) {
        var pos = helper.absolutePos(new BlockPos(x, 1, 1));
        helper.getLevel().setBlockAndUpdate(pos, block.defaultBlockState());
        return (WorkableTieredMachine) MetaMachine.getMachine(helper.getLevel(), pos);
    }

    private static boolean has(WorkableTieredMachine machine, ItemStack item) {
        for (int slot = 0; slot < machine.exportItems.getSlots(); slot++) {
            if (machine.exportItems.getStackInSlot(slot).is(item.getItem())) return true;
        }
        return false;
    }
}
