// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.common.data.machines.MagicMultiblocks;
import dev.gtoceum.core.common.data.machines.MultiBlockC;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The Resonance Flower and the machines around it. Machines find their hatches two ticks after they form. The tests that
 * wait for this have their own environments, so that no other test builds over their structures meanwhile.
 */
public final class ResonanceTest {
    private ResonanceTest() {}

    /** GTOCore's level curves join up, and grow at every level. */
    public static void levels(GameTestHelper helper) {
        for (int level = 1; level < ResonanceFlowerMachine.MAX_LEVEL; level++) {
            helper.assertTrue(ResonanceFlowerMachine.parallel(level + 1) > ResonanceFlowerMachine.parallel(level) &&
                    ResonanceFlowerMachine.requirement(level + 1) > ResonanceFlowerMachine.requirement(level) &&
                    ResonanceFlowerMachine.durationFactor(level + 1) <= ResonanceFlowerMachine.durationFactor(level),
                    "Level " + (level + 1) + " is better and costs more than the one before");
        }
        helper.succeed();
    }

    /** The flower takes resonance ingredients on the beat, waits for a missing one, and learns the recipe. */
    public static void flower(GameTestHelper helper) {
        var flower = (ResonanceFlowerMachine) form(helper, MagicMultiblocks.RESONANCE_FLOWER.get());
        var recipe = recipe(helper, "elemental_resonance/fluctuation");
        var dust = item("gtoceum_core:livingrock_dust");
        helper.startSequence().thenExecuteAfter(2, checked(helper, () -> {
            helper.assertTrue(flower.pulse(recipe, 0) == null && flower.pulse(recipe, 4) == null &&
                    flower.pulse(recipe, 5) != null, "Resonance every fifth tick");
            var input = input(flower);
            input.setStackInSlot(0, IntCircuitBehaviour.stack(32));
            input.setStackInSlot(1, MagicMultiblocks.RESONANCE_FLOWER.asStack());
            ManaHatches.inputs(flower).forEach(hatch -> hatch.insert(Long.MAX_VALUE, false));
            var logic = flower.getRecipeLogic();
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking(), "The fluctuation recipe starts: " + logic.getBestFailureReason());
            int duration = logic.getDuration();
            for (int tick = 0; tick < 5; tick++) logic.serverTick();
            long before = ManaHatches.stored(ManaHatches.inputs(flower));
            for (int tick = 0; tick < 3; tick++) logic.serverTick();
            helper.assertTrue(logic.isWaiting() && logic.getProgress() == 5, "Without resonance the flower waits in place");
            helper.assertValueEqual(ManaHatches.stored(ManaHatches.inputs(flower)), before, "Waiting costs no mana");
            input.setStackInSlot(2, new ItemStack(dust, 64));
            for (int tick = 0; tick < 2 * duration && flower.level(recipe.id) == 0; tick++) logic.serverTick();
            helper.assertValueEqual(flower.level(recipe.id), 1, "A finished run teaches the recipe");
            helper.assertValueEqual(input.getStackInSlot(2).getCount(), 63, "One beat in ten ticks");
            helper.assertTrue(flower.timeFluctuation() != 1 && flower.elementFluctuation() != 1,
                    "A run without a stable operation shifts both factors");

            // Levels raise parallel and shorten the recipe, and the dropped machine keeps them.
            flower.learn(recipe.id, 10_000);
            int level = flower.level(recipe.id);
            helper.assertTrue(level > 8, "Operations raise the level to " + level);
            var kept = new ItemStack(MagicMultiblocks.RESONANCE_FLOWER.asItem());
            kept.applyComponents(flower.collectComponents());
            var other = (ResonanceFlowerMachine) place(helper, helper.absolutePos(new BlockPos(1, 2, 1)),
                    MagicMultiblocks.RESONANCE_FLOWER.get());
            other.applyComponentsFromItemStack(kept);
            helper.assertValueEqual(other.level(recipe.id), level, "The item keeps the levels");
            for (int i = 0; i < ResonanceFlowerMachine.MAX_RECIPES; i++) other.learn(GtoceumCore.id("test_" + i), 1);
            helper.assertValueEqual(other.level(recipe.id), 0, "The oldest recipe makes room for an eleventh");
            for (int i = 0; i < 100; i++) other.fluctuate(RandomSource.create(i));
            helper.assertTrue(other.timeFluctuation() >= 0.05 && other.timeFluctuation() <= 20 &&
                    other.elementFluctuation() >= 0.1 && other.elementFluctuation() <= 16, "The factors stay in bounds");
        })).thenSucceed();
    }

    /** The spire pays for its light once, for every run at once, and overclocks on mana. */
    public static void spire(GameTestHelper helper) {
        var spire = (CelestialSpireMachine) form(helper, MagicMultiblocks.COSMIC_CELESTIAL_SPIRE_OF_CONVERGENCE.get());
        var silver = recipe(helper, "celestial_condenser/astral_silver");
        helper.startSequence().thenExecuteAfter(2, checked(helper, () -> {
            var light = spire.light();
            light.add(CelestialLight.LUNARA, -light.held(CelestialLight.LUNARA));
            helper.assertTrue(spire.getOwnModifier(silver).apply(silver) == null, "No moonlight, no Astral Silver");
            light.add(CelestialLight.LUNARA, 10L * silver.data.getIntOr(CelestialLight.LUNARA, 0));
            input(spire).setStackInSlot(0, new ItemStack(item("gtceu:silver_ingot"), 64));
            var modified = spire.getOwnModifier(silver).apply(silver);
            helper.assertTrue(modified != null && modified.parallels == 10, "Light for ten runs at once");
            helper.assertTrue(spire.beforeWorking(modified), "The recipe starts");
            helper.assertValueEqual(light.held(CelestialLight.LUNARA), 0L, "Ten runs spend ten times the light");

            long total = light.total();
            spire.gatherLight();
            long plain = light.total() - total;
            helper.assertTrue(plain > 0, "The spire gathers light");
            spire.setOverclock(1);
            ManaHatches.inputs(spire).forEach(hatch -> hatch.insert(Long.MAX_VALUE, false));
            long mana = ManaHatches.stored(ManaHatches.inputs(spire));
            total = light.total();
            spire.gatherLight();
            if (mana >= CelestialSpireMachine.mana(1)) {
                helper.assertValueEqual(light.total() - total, 32 * plain, "An overclock gathers 32 times as much");
                helper.assertValueEqual(mana - ManaHatches.stored(ManaHatches.inputs(spire)), CelestialSpireMachine.mana(1),
                        "The overclock's mana");
            }
            ManaHatches.drain(ManaHatches.inputs(spire), ManaHatches.stored(ManaHatches.inputs(spire)));
            spire.setOverclock(4);
            spire.gatherLight();
            helper.assertValueEqual(spire.overclock(), 0, "Without mana the overclock switches off");
        })).thenSucceed();
    }

    public static void reconstructor(GameTestHelper helper) {
        var machine = (PrimordialReconstructorMachine) form(helper, MagicMultiblocks.THE_PRIMORDIAL_RECONSTRUCTOR.get());
        helper.startSequence().thenExecuteAfter(2, checked(helper, () -> {
            var input = input(machine);
            input.setStackInSlot(0, new ItemStack(item("apotheosis:gem_dust"), 1));
            helper.assertTrue(machine.createCustomRecipe() == null, "Without a circuit the machine does nothing");
            input.setStackInSlot(0, IntCircuitBehaviour.stack(9));
            input.setStackInSlot(1, dev.gtoceum.core.integration.apotheosis.Reconstruction.gem("apotheosis:core/brawlers"));
            var logic = machine.getRecipeLogic();
            logic.findAndHandleRecipe();
            helper.assertTrue(logic.isWorking(), "The machine crushes a gem: " + logic.getBestFailureReason());
            for (int tick = 0; tick <= 10; tick++) logic.serverTick();
            var output = machine.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                    .map(part -> ((ItemBusPartMachine) part).getInventory()).filter(items -> items.getHandlerIO() == IO.OUT)
                    .findFirst().orElseThrow(() -> helper.assertionException("No output bus")).storage;
            helper.assertTrue(output.getStackInSlot(0).is(item("apotheosis:gem_dust")) &&
                    output.getStackInSlot(0).getCount() == 10, "A perfect gem gives 10 dust");
        })).thenSucceed();
    }

    public static void module(GameTestHelper helper) {
        form(helper, MultiBlockC.MAGICA_MODULE.get());
        helper.succeed();
    }

    private static MultiblockControllerMachine form(GameTestHelper helper, MultiblockMachineDefinition definition) {
        var machine = MachinePortTest.form(helper, definition, new BlockPos(24, 26, 24));
        helper.assertTrue(machine.isFormed(), definition.getId() + " forms");
        replace(helper, machine, PartAbility.MAINTENANCE, GTMachines.AUTO_MAINTENANCE_HATCH.get());
        replace(helper, machine, PartAbility.IMPORT_ITEMS, GTMachines.ITEM_IMPORT_BUS[GTValues.LV].get());
        machine.checkAndFormStructure();
        helper.assertTrue(machine.isFormed(), definition.getId() + " forms again");
        return machine;
    }

    private static void replace(GameTestHelper helper, MultiblockControllerMachine machine, PartAbility ability,
                                com.gregtechceu.gtceu.api.machine.MachineDefinition hatch) {
        machine.getParts().stream().map(part -> part.self().getBlockPos())
                .filter(pos -> ability.isApplicable(helper.getLevel().getBlockState(pos).getBlock())).toList()
                .forEach(pos -> place(helper, pos, hatch));
    }

    /** Fails the test on any exception. The server would stop at one that is not a failed assertion. */
    private static Runnable checked(GameTestHelper helper, Runnable test) {
        return () -> {
            try {
                test.run();
            } catch (net.minecraft.gametest.framework.GameTestException failed) {
                throw failed;
            } catch (RuntimeException failed) {
                GtoceumCore.LOGGER.error("A resonance test stopped", failed);
                throw helper.assertionException(failed.toString());
            }
        };
    }

    private static MetaMachine place(GameTestHelper helper, BlockPos pos,
                                     com.gregtechceu.gtceu.api.machine.MachineDefinition definition) {
        helper.getLevel().setBlockAndUpdate(pos, definition.getBlock().defaultBlockState());
        return MetaMachine.getMachine(helper.getLevel(), pos);
    }

    private static com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler input(MultiblockControllerMachine machine) {
        return machine.getParts().stream().filter(ItemBusPartMachine.class::isInstance)
                .map(part -> ((ItemBusPartMachine) part).getInventory()).filter(items -> items.getHandlerIO() == IO.IN)
                .findFirst().orElseThrow(() -> new IllegalStateException("No input bus in " + machine.getDefinition().getId() + ", formed " +
                        machine.isFormed() + ", parts " + machine.getParts().stream().map(part -> part.getDefinition().getName()).toList())).storage;
    }

    private static Item item(String id) { return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElseThrow(); }

    private static GTRecipe recipe(GameTestHelper helper, String path) {
        return (GTRecipe) helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, GtoceumCore.id(path))).orElseThrow().value();
    }
}
