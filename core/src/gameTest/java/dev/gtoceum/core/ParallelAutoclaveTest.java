// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.ArrayList;
import java.util.List;

/** Paid parallel yields from the water autoclave and the bauxite centrifuge. */
final class ParallelAutoclaveTest {
    static void check(GameTestHelper h) {
        var pos = new BlockPos(1, 2, 1);
        var centrifuge = new BlockPos(3, 2, 1);
        h.setBlock(pos, GTMachines.AUTOCLAVE[GTValues.MV].get().getBlock());
        h.setBlock(centrifuge, GTMachines.CENTRIFUGE[GTValues.MV].get().getBlock());
        h.runAfterDelay(3, () -> {
            gallium(h, (SimpleTieredMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(centrifuge)));
            start(h, (SimpleTieredMachine) MetaMachine.getMachine(h.getLevel(), h.absolutePos(pos)));
        });
    }

    private static void gallium(GameTestHelper h, SimpleTieredMachine machine) {
        var key = ResourceKey.create(Registries.RECIPE, GTCEu.id("centrifuge/bauxite_sludge_centrifuge"));
        var recipe = (GTRecipe) h.getLevel().getServer().getRecipeManager().byKey(key).orElseThrow().value();
        var dust = ChemicalHelper.get(TagPrefix.dust, GTMaterials.Gallium);
        var items = ItemRecipeCapability.CAP;
        var rolls = recipe.getOutputContents(items).stream()
                .filter(c -> items.of(c.content()).ingredient().test(dust)).toList();
        h.assertTrue(rolls.stream().map(Content::chance).toList().equals(List.of(5000, 3000, 1000)),
                "Bauxite must retain three ordered gallium rolls");
        var logic = recipe.getChanceLogicForCapability(items, IO.OUT, false);
        var counter = items.makeChanceCache();
        var first = items.of(rolls.getFirst().content());
        // The first 50% roll hits exactly at the threshold. The later 30% and 10% rolls
        // have independent outcomes and must leave the first roll's counter untouched.
        counter.put(first, 5000);
        var batch = logic.roll(items, rolls, counter, 1);
        h.assertTrue(!batch.isEmpty() && batch.getFirst().chance() == 5000 && counter.getInt(first) == 2500,
                "The later gallium rolls overwrote the counter for the first roll");

        // At 20 runs all three yields are integral, regardless of the random starting fractions.
        var products = logic.roll(items, rolls, items.makeChanceCache(), 20).stream()
                .map(c -> items.of(c.content())).toList();
        h.assertTrue(products.stream().map(SizedIngredient::count).toList().equals(List.of(10, 6, 2)),
                "Twenty bauxite charges must deliver three distinct gallium stacks");
        var out = machine.exportItems;
        int max = dust.getMaxStackSize();
        for (int i = 0; i < out.getSlots(); i++) out.setStackInSlot(i, dust.copyWithCount(i == 0 ? max - 17 : max));
        var left = out.handleRecipeInner(IO.OUT, recipe, new ArrayList<>(products), true);
        h.assertTrue(left.size() == 1 && left.getFirst().count() == 1 && out.getStackInSlot(0).getCount() == max - 17,
                "Three rolls cannot share the same seventeen free places for eighteen dust");
        out.setStackInSlot(0, dust.copyWithCount(max - 18));
        h.assertTrue(out.handleRecipeInner(IO.OUT, recipe, new ArrayList<>(products), true).isEmpty()
                        && out.handleRecipeInner(IO.OUT, recipe, new ArrayList<>(products), false).isEmpty()
                        && out.getStackInSlot(0).getCount() == max,
                "The three gallium rolls must fit and deliver at exactly eighteen free places");
        water(h, machine, recipe);
    }

    private static void water(GameTestHelper h, SimpleTieredMachine machine, GTRecipe recipe) {
        var fluid = FluidRecipeCapability.CAP;
        var water = fluid.of(recipe.getOutputContents(fluid).getFirst().content());
        var portions = List.of(water, water);
        var tank = machine.exportFluids;
        int max = tank.getTankCapacity(0);
        // The centrifuge keeps one tank per fluid. Both portions must fit in the existing water tank.
        tank.setFluidInTank(0, GTMaterials.Water.getFluid(max - 499));
        var left = tank.handleRecipeInner(IO.OUT, recipe, new ArrayList<>(portions), true);
        h.assertTrue(water.amount() == 250 && left.size() == 1 && left.getFirst().amount() == 1
                        && tank.getFluidInTank(0).getAmount() == max - 499,
                "Two water portions must report a one mB shortfall without filling the tank");
        tank.setFluidInTank(0, GTMaterials.Water.getFluid(max - 500));
        h.assertTrue(tank.handleRecipeInner(IO.OUT, recipe, new ArrayList<>(portions), true).isEmpty()
                        && tank.handleRecipeInner(IO.OUT, recipe, new ArrayList<>(portions), false).isEmpty()
                        && tank.getFluidInTank(0).getAmount() == max,
                "Both water portions must fit and deliver with exactly 500 mB free");
    }

    /** Four 75% rolls in GT's parallel OR rule guarantee exactly three gems. */
    private static void start(GameTestHelper h, SimpleTieredMachine machine) {
        var level = h.getLevel();
        var key = ResourceKey.create(Registries.RECIPE, GTCEu.id("autoclave/autoclave_dust_apatite_water"));
        var recipe = (GTRecipe) level.getServer().getRecipeManager().byKey(key).orElseThrow().value();
        var roll = recipe.getOutputContents(ItemRecipeCapability.CAP).getFirst();
        h.assertTrue(roll.chance() * 4 == roll.maxChance() * 3 && recipe.data.getBooleanOr(GTRecipe.WAIT_FOR_OUTPUTS, false),
                "The water route must keep its 75% yield and wait for its products");
        // Apply the parallel hatch modifier to the registered recipe without needing a full Crystal Builder here.
        var batch = ModifierFunction.builder().modifyAllContents(ContentModifier.multiplier(4))
                .eutMultiplier(4).parallels(4).build().apply(recipe);
        machine.importItems.setStackInSlot(0, ChemicalHelper.get(TagPrefix.dust, GTMaterials.Apatite, 4));
        machine.importFluids.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
        machine.energyContainer.changeEnergy(machine.energyContainer.getEnergyCapacity());
        var logic = machine.getRecipeLogic();
        logic.setupRecipe(batch);
        h.assertTrue(logic.isWorking() && logic.getLastRecipe().getTotalRuns() == 4
                        && machine.importItems.isEmpty() && machine.importFluids.isEmpty(),
                "The parallel job must pay the full dust and water charge");

        var gem = ChemicalHelper.get(TagPrefix.gem, GTMaterials.Apatite);
        var out = machine.exportItems;
        for (int i = 0; i < out.getSlots(); i++) {
            out.setStackInSlot(i, gem.copyWithCount(gem.getMaxStackSize() - (i == 0 ? 1 : 0)));
        }
        for (int tick = 0; tick < batch.duration; tick++) {
            machine.energyContainer.changeEnergy(machine.energyContainer.getEnergyCapacity());
            logic.serverTick();
        }
        held(h, machine, gem, batch.duration);

        machine.energyContainer.setEnergyStored(0);
        var pos = machine.getBlockPos();
        var tag = machine.saveWithFullMetadata(level.registryAccess());
        var state = machine.getBlockState();
        level.removeBlockEntity(pos);
        var loaded = (SimpleTieredMachine) BlockEntity.loadStatic(pos, state, tag, level.registryAccess());
        h.assertTrue(loaded != null && loaded != machine, "Restore the blocked autoclave in a fresh block entity");
        level.setBlockEntity(loaded);
        h.runAfterDelay(3, () -> {
            held(h, loaded, gem, batch.duration);
            loaded.exportItems.setStackInSlot(0, gem.copyWithCount(gem.getMaxStackSize() - 3));
            for (int tick = 0; tick < 3; tick++) loaded.getRecipeLogic().serverTick();
            var delivered = loaded.exportItems.getStackInSlot(0);
            h.assertTrue(loaded.getRecipeLogic().isIdle() && loaded.energyContainer.getEnergyStored() == 0
                            && delivered.is(gem.getItem()) && delivered.getCount() == gem.getMaxStackSize(),
                    "Release exactly three paid gems without drawing power or repeating delivery");
            h.succeed();
        });
    }

    private static void held(GameTestHelper h, SimpleTieredMachine machine, ItemStack gem, int ticks) {
        var logic = machine.getRecipeLogic();
        h.assertTrue(logic.isWaiting() && logic.getProgress() == ticks && logic.getMaxProgress() == ticks
                        && machine.exportItems.getStackInSlot(0).getCount() == gem.getMaxStackSize() - 1
                        && machine.importItems.isEmpty() && machine.importFluids.isEmpty(),
                "One free gem slot must hold the entire paid batch without spilling or refunding it");
    }
}
