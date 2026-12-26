// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.machines.MagicMultiblocks;
import dev.gtoceum.core.common.data.machines.ManaMachine;
import dev.gtoceum.core.common.machine.mana.ManaHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.HeatHatchPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.gregtechceu.gtceu.api.GTValues.L;
import static com.gregtechceu.gtceu.api.GTValues.MV;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.dust;
import static com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys.GAS;
import static dev.gtoceum.core.common.data.GTOMaterials.*;

final class AlchemyTest {
    static void check(GameTestHelper helper) {
        var cauldron = (WorkableMultiblockMachine) MachinePortTest.form(helper,
                MagicMultiblocks.ALCHEMY_CAULDRON.get(), new BlockPos(2, 2, 2));
        var level = helper.getLevel();
        var heatPos = cauldron.getParts().stream().filter(HeatHatchPartMachine.class::isInstance)
                .findFirst().orElseThrow().getBlockPos();
        var manaPos = cauldron.getParts().stream().filter(ManaHatchPartMachine.class::isInstance)
                .findFirst().orElseThrow().getBlockPos();
        var inputPos = cauldron.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(ItemBusPartMachine.class::cast).filter(bus -> bus.getInventory().getHandlerIO() == IO.IN)
                .findFirst().orElseThrow().getBlockPos();
        level.setBlockAndUpdate(inputPos, GTMachines.ITEM_IMPORT_BUS[MV].getBlock().defaultBlockState());
        level.setBlockAndUpdate(heatPos, GTOMachines.ADVANCED_HEAT_HATCH.getBlock().defaultBlockState());
        level.setBlockAndUpdate(manaPos, ManaMachine.MANA_INPUT_HATCH[MV]
                .getBlock().defaultBlockState());
        var bath = (HeatHatchPartMachine) MetaMachine.getMachine(level, heatPos);
        var mana = MetaMachine.getMachine(level, manaPos).getTraitOrThrow(NotifiableManaContainer.class);
        var blossoms = recipe(helper, "cycle_of_blossoms_solvent");
        assertChance(helper, blossoms, IO.IN, FractalPetalSolvent.getFluid(), 2000, 10000);
        assertChance(helper, blossoms, IO.OUT, FractalPetalSolvent.getFluid(), 250, 10000);
        assertChance(helper, blossoms, IO.OUT, CycleofBlossomsSolvent.getFluid(), 1000, 10000);
        var job = recipe(helper, "phantomic_electrolyte_buffer");
        assertChance(helper, job, IO.IN, Animium.getFluid(), 1000, 500);
        assertChance(helper, job, IO.OUT, PhantomicElectrolyteBuffer.getFluid(), 300, 5000);
        assertChance(helper, job, IO.OUT, Ethylenediamine.getFluid(), 50, 500);
        lavaHeatRecipes(helper, cauldron);
        var work = cauldron.getRecipeLogic();
        helper.startSequence().thenIdle(3).thenExecute(() -> {
            cauldron.checkAndFormStructure();
            helper.assertTrue(cauldron.isFormed(), "Alchemy Cauldron forms with advanced heat and MV mana hatches");
            var feed = ((ItemBusPartMachine) MetaMachine.getMachine(level, inputPos)).getInventory().storage;
            feed.setStackInSlot(0, ChemicalHelper.get(dust, EDTA));
            feed.setStackInSlot(1, new ItemStack(Items.PHANTOM_MEMBRANE, 4));
            var in = hatches(cauldron, IO.IN);
            helper.assertTrue(in.size() >= 2 && hatches(cauldron, IO.OUT).size() >= 2, "Preview places two tanks in each direction");
            in.get(0).tank.setFluidInTank(0, CycleofBlossomsSolvent.getFluid(500));
            in.get(1).tank.setFluidInTank(0, Animium.getFluid(1000));
            mana.insert(19_200, false);
            bath.tank.setFluidInTank(0, new FluidStack(Fluids.WATER, 1000));
            work.findAndHandleRecipe();
            helper.assertFalse(work.isActive(), "A cold bath cannot start the 1200 K recipe");
            helper.assertValueEqual(feed.getStackInSlot(1).getCount(), 4, "Cold machine does not consume inputs");
            bath.tank.setFluidInTank(0, new FluidStack(Fluids.LAVA, 1000));
            helper.assertTrue(bath.temperature() >= 1200, "A full lava bath provides at least 1200 K");
            work.findAndHandleRecipe();
            helper.assertTrue(work.isWorking(), "A hot bath starts the loaded buffer recipe");
            helper.assertTrue(feed.getStackInSlot(0).isEmpty() && feed.getStackInSlot(1).isEmpty(), "Required solids are spent");
            helper.assertTrue(in.get(0).tank.getFluidInTank(0).isEmpty(), "Blossoms Solvent is spent");
        }).thenIdle(10).thenExecute(() -> bath.tank.setFluidInTank(0, FluidStack.EMPTY))
                .thenIdle(3).thenExecute(() -> {
                    helper.assertTrue(work.isWaiting(), "Removing the bath pauses an active recipe");
                    helper.assertTrue(mana.getStored() > 0 && mana.getStored() < 19_200, "A partial batch has spent mana");
                }).thenIdle(3).thenExecute(() -> {
                    helper.assertTrue(work.isWaiting(), "The bath is still too cold");
                    bath.tank.setFluidInTank(0, new FluidStack(Fluids.LAVA, 1000));
                }).thenWaitUntil(() -> {
                    helper.assertFalse(work.isActive(), "Wait for one complete batch");
                    helper.assertValueEqual(mana.getStored(), 0L, "One batch spends exactly 19,200 mana");
                    helper.assertValueEqual(bath.tank.getFluidInTank(0).getAmount(), 1000, "Heat-transfer fluid is not a reagent");
                    int amount = hatches(cauldron, IO.OUT).stream().map(hatch -> hatch.tank.getFluidInTank(0))
                            .filter(fluid -> fluid.is(PhantomicElectrolyteBuffer.getFluid())).mapToInt(FluidStack::getAmount).sum();
                    helper.assertTrue(amount == 0 || amount == 300, "A single chance roll yields either zero or 300 mB");
                }).thenSucceed();
    }

    // The recipes a lava bath can heat. Tuned placeholders are fixed yields; real chances keep their base values.
    private static void lavaHeatRecipes(GameTestHelper helper, WorkableMultiblockMachine cauldron) {
        helper.assertTrue(cauldron.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .anyMatch(bus -> ((ItemBusPartMachine) bus).getInventory().getHandlerIO() == IO.OUT),
                "The cauldron takes an item output bus for its ingot, dust and eye recipes");
        var gas = recipe(helper, "alchemy_salamander4_gas");
        assertChance(helper, gas, IO.OUT, Salamander.getFluid(GAS), 8 * L, 10000);
        assertChance(helper, gas, IO.OUT, CycleofBlossomsSolvent.getFluid(), 900, 9500);
        var gaiaBuffer = recipe(helper, "phantomic_electrolyte_buffer1");
        assertChance(helper, gaiaBuffer, IO.IN, Animium.getFluid(), 40_000, 1);
        assertChance(helper, gaiaBuffer, IO.OUT, PhantomicElectrolyteBuffer.getFluid(), 4_500, 10000);
        assertChance(helper, recipe(helper, "gaia_solvent_slow"), IO.OUT, GaiaSolvent.getFluid(), 1000, 10000);
        for (String name : List.of("alchemy1", "alchemy8", "final_purifier")) recipe(helper, name);
        // Each elemental dike carries two parts Perditio for one of each elemental crystal.
        var random = helper.getLevel().getRandom();
        var veins = helper.getLevel().registryAccess().lookupOrThrow(GTRegistries.Keys.ORE_VEIN);
        var crystals = Map.of("earth", Set.of(PerditioCrystal.get(), GnomeCrystal.get(), SylphCrystal.get()),
                "water", Set.of(PerditioCrystal.get(), SalamanderCrystal.get(), UndineCrystal.get()));
        crystals.forEach((name, expected) -> {
            var vein = veins.getValue(Identifier.parse("gregtech_mineralogy:overworld/" + name));
            helper.assertTrue(vein != null && vein.dimensionFilter().equals(Set.of(Level.OVERWORLD)) &&
                    vein.weight() == 20 && vein.layer().getSerializedName().equals("gtoceum_core:overworld") &&
                    vein.layer().getTarget().test(Blocks.STONE.defaultBlockState(), random) &&
                    vein.layer().getTarget().test(Blocks.DEEPSLATE.defaultBlockState(), random) &&
                    !vein.layer().getTarget().test(Blocks.NETHERRACK.defaultBlockState(), random),
                    "Wrong Overworld crystal hosts or weight for " + name);
            var entries = vein.veinGenerator().getAllEntries();
            helper.assertTrue(Set.copyOf(vein.veinGenerator().getAllMaterials()).equals(expected) &&
                    entries.stream().mapToInt(entry -> entry.chance()).sum() == 4 &&
                    entries.stream().filter(entry -> entry.mapToMaterial() == PerditioCrystal.get())
                            .mapToInt(entry -> entry.chance()).sum() == 2, "Wrong crystal mix for " + name);
        });
        if (Boolean.getBoolean("gtoceum.smoke.reload")) {
            for (String name : List.of("alchemy_herbs_ingot", "wilden_essence_1", "blaze_rod", "alchemy_ender_eye")) {
                recipe(helper, name);
            }
        }
    }

    private static GTRecipe recipe(GameTestHelper helper, String name) {
        return (GTRecipe) helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE,
                GtoceumCore.id("alchemy_cauldron/" + name))).orElseThrow().value();
    }

    private static List<FluidHatchPartMachine> hatches(WorkableMultiblockMachine machine, IO io) {
        return machine.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).filter(hatch -> hatch.tank.getHandlerIO() == io).toList();
    }

    private static void assertChance(GameTestHelper helper, GTRecipe job, IO io, Fluid fluid, int amount, int chance) {
        var contents = io == IO.IN ? job.getInputContents(FluidRecipeCapability.CAP) : job.getOutputContents(FluidRecipeCapability.CAP);
        helper.assertTrue(contents.stream().anyMatch(content -> content.chance() * 10000L == (long) chance * content.maxChance() &&
                Arrays.stream(SizedIngredientExtensions.getFluids(FluidRecipeCapability.CAP.of(content.content())))
                        .anyMatch(stack -> stack.is(fluid) && stack.getAmount() == amount)), "Expected " + fluid + " chance " + chance);
    }
}
