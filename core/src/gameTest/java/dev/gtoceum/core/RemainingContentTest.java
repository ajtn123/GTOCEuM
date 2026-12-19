// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ManaRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.WorkableTieredMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.steam.LargeBoilerMachine;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.machines.MagicMultiblocks;
import dev.gtoceum.core.common.recipe.condition.HeatCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Content that GTOCore adds in small pieces: boiler fuels in other machines and single recipes. */
final class RemainingContentTest {
    private RemainingContentTest() {}

    /** The Thermal Generator burns furnace fuels, and the Mana Garden's Endoflames do too. */
    static void fuels(GameTestHelper helper) {
        var pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, GTOMachines.THERMAL_GENERATOR[GTValues.LV].getBlock());
        // A machine collects its recipe handlers when it loads, after the tick that placed it.
        helper.startSequence().thenExecuteAfter(2, () -> burn(helper, pos)).thenSucceed();
    }

    private static void burn(GameTestHelper helper, BlockPos pos) {
        var generator = (WorkableTieredMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        var input = generator.getTraits(NotifiableItemStackHandler.class).stream()
                .filter(items -> items.getHandlerIO() == IO.IN).findFirst().orElseThrow();
        input.storage.setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET));
        helper.assertTrue(generator.hasCapabilityProxies() && search(generator) == null,
                "The generator leaves buckets alone");
        input.storage.setStackInSlot(0, new ItemStack(Items.COAL, 2));
        var coal = search(generator);
        helper.assertTrue(coal != null, "The generator takes coal");
        helper.assertTrue(coal.duration == 113 && coal.getOutputEUt().getTotalEU() == 8,
                "Coal gives 8 EU/t for " + coal.duration + " ticks");
        generator.getRecipeLogic().findAndHandleRecipe();
        // Like GregTech Modern's generators, it burns as many at once as its voltage allows: up to four at LV.
        helper.assertTrue(generator.getRecipeLogic().isWorking() && input.storage.getStackInSlot(0).isEmpty(),
                "The generator burns both coal at once");
        if (CoreRecipes.hasMods("botania")) {
            var garden = (ElectricMultiblockMachine) MachinePortTest.form(helper, MagicMultiblocks.MANA_GARDEN.get(),
                    new BlockPos(24, 26, 24));
            var items = garden.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                    .map(ItemBusPartMachine.class::cast).map(ItemBusPartMachine::getInventory)
                    .filter(found -> found.getHandlerIO() == IO.IN).findFirst().orElseThrow().storage;
            items.setStackInSlot(0, new ItemStack(Items.COAL));
            // Fuel is the garden's second mode, beside the flowers that eat other things.
            garden.cycleActiveRecipeType();
            var endoflame = search(garden);
            helper.assertTrue(endoflame != null, "The garden takes coal for its Endoflames");
            helper.assertTrue(endoflame.getInputContents(ItemRecipeCapability.CAP).size() == 2, "The recipe asks for Endoflames");
            long mana = endoflame.getTickOutputContents(ManaRecipeCapability.CAP).stream()
                    .mapToLong(content -> (long) content.content()).sum();
            helper.assertTrue(endoflame.duration == 6400 && mana > 0, "Coal feeds Endoflames for " + endoflame.duration);
        }
    }

    private static @Nullable GTRecipe search(IRecipeLogicMachine machine) {
        var found = machine.getRecipeType().searchRecipe(machine, recipe -> true);
        return found.hasNext() ? found.next() : null;
    }

    /** Coal Slurry becomes Water Gas only in a boiler that is already hot. */
    static void boiler(GameTestHelper helper) {
        var boiler = (LargeBoilerMachine) MachinePortTest.form(helper, GTMultiMachines.LARGE_BOILER_STEEL.get(),
                new BlockPos(6, 4, 6));
        var recipe = recipe(helper, "large_boiler/water_gas");
        var heat = recipe.conditions.stream().filter(HeatCondition.class::isInstance).findFirst().orElseThrow();
        helper.assertTrue(!heat.check(recipe, boiler.getRecipeLogic()), "A cold boiler makes no Water Gas");
        temperature(boiler, 725);
        helper.assertTrue(!heat.check(recipe, boiler.getRecipeLogic()), "999 K is too cold");
        temperature(boiler, 726);
        helper.assertTrue(heat.check(recipe, boiler.getRecipeLogic()), "1000 K is enough");
        helper.succeed();
    }

    private static void temperature(LargeBoilerMachine boiler, int celsius) {
        try {
            var field = LargeBoilerMachine.class.getDeclaredField("currentTemperature");
            field.setAccessible(true);
            field.setInt(boiler, celsius);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void recipes(GameTestHelper helper) {
        for (var path : List.of("alchemy_cauldron/coal_slurry", "centrifuge/water_gas", "chemical_bath/abs_red",
                "chemical_bath/abs_light_gray")) recipe(helper, path);
        if (CoreRecipes.hasMods("farmersdelight")) {
            recipe(helper, "assembly_line/transliminal_oasis");
            helper.assertTrue(helper.getLevel().getServer().getRecipeManager().getRecipes().stream()
                    .filter(holder -> holder.id().identifier().getNamespace().equals(GtoceumCore.ID))
                    .filter(holder -> holder.id().identifier().getPath().startsWith("electric_cooking/")).count() >= 40,
                    "The Electric Cooking recipes for Farmer's Delight");
        }
        if (CoreRecipes.optionalItem("stellaris_far_orbits:mercury_stone") != null)
            recipe(helper, "assembly_line/laserdrill");
        recipe(helper, "assembly_line/neutron_forging_anvil");
        helper.succeed();
    }

    /** No recipe asks for more slots or tanks than its type has, since no machine could then run it. */
    static void slots(GameTestHelper helper) {
        var tooLarge = new java.util.TreeSet<String>();
        for (var holder : helper.getLevel().getServer().getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof GTRecipe recipe) ||
                    !holder.id().identifier().getNamespace().equals(GtoceumCore.ID)) continue;
            for (RecipeCapability<?> cap : List.of(ItemRecipeCapability.CAP, FluidRecipeCapability.CAP)) {
                int in = recipe.getInputContents(cap).size(), out = recipe.getOutputContents(cap).size();
                int maxIn = recipe.recipeType.getMaxInputs(cap), maxOut = recipe.recipeType.getMaxOutputs(cap);
                if (in > maxIn || out > maxOut) tooLarge.add(recipe.id.getPath() + " " + (cap == ItemRecipeCapability.CAP ? "items " : "fluids ") + in + "/" + maxIn +
                        " in, " + out + "/" + maxOut + " out");
            }
        }
        helper.assertTrue(tooLarge.isEmpty(), tooLarge.size() + " recipes do not fit their type: " + tooLarge);
        helper.succeed();
    }

    private static GTRecipe recipe(GameTestHelper helper, String path) {
        return (GTRecipe) helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id(path)))
                .orElseThrow(() -> helper.assertionException("Missing recipe " + path)).value();
    }
}
