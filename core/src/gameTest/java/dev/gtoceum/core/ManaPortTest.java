// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableManaContainer;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import dev.gtoceum.core.common.data.machines.MagicPorts;
import dev.gtoceum.core.common.data.machines.ManaMachine;
import dev.gtoceum.core.common.machine.mana.ManaEnergyConverter;
import dev.gtoceum.core.integration.magic.BotaniaManaPort;
import dev.gtoceum.core.integration.magic.ManaUnification;
import dev.gtoceum.core.integration.magic.SourceManaPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import velrondevs.botania.api.BotaniaAPI;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.api.mana.spark.SparkUpgradeType;
import velrondevs.botania.registry.BotaniaEntities;

import java.util.List;

final class ManaPortTest {
    static void check(GameTestHelper helper) {
        source(helper);
        botania(helper);
    }

    private static void source(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 4));
        level.setBlockAndUpdate(pos, BlockRegistry.SOURCE_JAR.get().defaultBlockState());
        var jar = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos, Direction.NORTH);
        helper.assertTrue(jar != null, "The native Source Jar exposes its capability");
        jar.setSource(400);
        var inputPos = pos.east();
        var outputPos = pos.west();
        var input = place(helper, inputPos, MagicPorts.SOURCE_INPUT_HATCH[GTValues.LV].getBlock(), Direction.NORTH);
        var output = place(helper, outputPos, MagicPorts.SOURCE_OUTPUT_HATCH[GTValues.LV].getBlock(), Direction.NORTH);
        var in = input.getTraitOrThrow(NotifiableManaContainer.class);
        var out = output.getTraitOrThrow(NotifiableManaContainer.class);
        var inlet = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, inputPos, Direction.NORTH);
        var outlet = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, outputPos, Direction.NORTH);
        helper.assertTrue(inlet != null && outlet != null, "GT hatches expose native Ars capabilities");
        helper.assertValueEqual(ManaUnification.transferSource(jar, inlet, 63, true), 63L, "simulated amount");
        helper.assertValueEqual(in.getStored(), 0L, "simulation does not charge the GT buffer");
        helper.assertValueEqual(jar.getSourceLong(), 400L, "simulation does not drain the Source Jar");
        helper.assertValueEqual(ManaUnification.transferSource(jar, inlet, 63, false), 63L, "source into GT");
        helper.assertValueEqual(in.getStored(), 63L, "no rounding or conversion losses");
        helper.assertValueEqual(inlet.extractSource(63L, false), 0L, "Ars cannot drain a recipe input");
        helper.assertTrue(in.handleRecipeInner(IO.IN, null, List.of(63L), false).isEmpty(), "recipe input fits");
        helper.assertTrue(out.handleRecipeInner(IO.OUT, null, List.of(63L), false).isEmpty(), "recipe output fits");
        helper.assertValueEqual(outlet.receiveSource(63L, false), 0L, "Ars cannot fill a recipe output");
        helper.assertValueEqual(ManaUnification.transferSource(outlet, new SourceManaPort(out), 63, false), 0L,
                "rejects multiple views of one storage");
        helper.assertValueEqual(ManaUnification.transferSource(outlet, jar, 63, false), 63L, "source back to Ars");
        helper.assertValueEqual(jar.getSourceLong(), 400L, "round trip conserves Source");
        jar.setSource(jar.getSourceCapacityLong());
        var large = new NotifiableManaContainer(IO.OUT, Long.MAX_VALUE);
        large.insert(Integer.MAX_VALUE + 7L, false);
        var largeOutlet = new SourceManaPort(large);
        helper.assertValueEqual(ManaUnification.transferSource(largeOutlet, jar, 63, false), 0L, "blocked output");
        helper.assertValueEqual(largeOutlet.getSourceLong(), Integer.MAX_VALUE + 7L, "blocked output retains 64-bit balance");
        helper.assertValueEqual(largeOutlet.getSource(), Integer.MAX_VALUE, "legacy Ars read is clamped");
    }

    private static void botania(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 1, 1));
        var receiver = pool(helper, pos);
        var input = place(helper, pos.east(), ManaMachine.MANA_INPUT_HATCH[GTValues.LV].getBlock(), Direction.NORTH);
        var output = place(helper, pos.west(), ManaMachine.MANA_OUTPUT_HATCH[GTValues.LV].getBlock(), Direction.EAST);
        var in = input.getTraitOrThrow(NotifiableManaContainer.class);
        var out = output.getTraitOrThrow(NotifiableManaContainer.class);
        var inlet = level.getCapability(BotaniaCapabilities.MANA_RECEIVER, pos.east(), Direction.UP);
        var attachable = level.getCapability(BotaniaCapabilities.SPARK_ATTACHABLE, pos.east(), Direction.UP);
        helper.assertTrue(inlet != null && inlet == attachable, "The hatch exposes both Botania capabilities");
        var network = BotaniaAPI.instance().getManaNetworkInstance();
        var poolSpark = helper.spawn(BotaniaEntities.SPARK, 2.5f, 2.25f, 1.5f);
        var hatchSpark = helper.spawn(BotaniaEntities.SPARK, 3.5f, 2.25f, 1.5f);
        helper.runAfterDelay(3, () -> {
            receiver.receiveMana(500);
            hatchSpark.setUpgrade(SparkUpgradeType.DOMINANT);
        });
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(network.getAllPoolsInWorld(level).contains(inlet), "The loaded hatch joins the network");
            helper.assertTrue(hatchSpark.getAttachedManaReceiver() == inlet, "The spark attaches to the registered port");
            helper.assertValueEqual(in.getStored(), 500L, "A dominant spark fills the input hatch from the native pool");
            inlet.receiveMana(-17);
            helper.assertValueEqual(in.getStored(), 500L, "Botania cannot drain a recipe input");
            hatchSpark.setUpgrade(SparkUpgradeType.NONE);
            poolSpark.setUpgrade(SparkUpgradeType.DOMINANT);
        });
        helper.runAfterDelay(40, () -> {
            helper.assertValueEqual(receiver.getCurrentMana(), 0, "A dominant spark cannot duplicate mana from the input");
            helper.assertTrue(in.handleRecipeInner(IO.IN, null, List.of(500L), false).isEmpty(), "Recipe consumes mana");
            helper.assertTrue(out.handleRecipeInner(IO.OUT, null, List.of(500L), false).isEmpty(), "Recipe produces mana");
            var outlet = level.getCapability(BotaniaCapabilities.MANA_RECEIVER, pos.west(), Direction.UP);
            outlet.receiveMana(17);
            level.setBlockAndUpdate(pos.east(), Blocks.AIR.defaultBlockState());
            helper.assertFalse(network.getAllPoolsInWorld(level).contains(inlet), "Removed hatch leaves the network");
            var large = new NotifiableManaContainer(IO.OUT, Long.MAX_VALUE);
            var largeOutlet = new BotaniaManaPort(large, level, pos.west());
            large.insert(Integer.MAX_VALUE + 7L, false);
            helper.assertValueEqual(largeOutlet.getCurrentMana(), Integer.MAX_VALUE, "Botania read cannot wrap negative");
            largeOutlet.receiveMana(Integer.MIN_VALUE);
            helper.assertValueEqual(large.getStored(), 6L, "Signed int extraction widens before negation");
        });
        helper.runAfterDelay(60, () -> {
            helper.assertValueEqual(out.getStored(), 0L, "The output hatch empties into its adjacent pool");
            helper.assertValueEqual(receiver.getCurrentMana(), 500, "The Botania round trip conserves mana");
            poolSpark.discard();
            if (!hatchSpark.isRemoved()) hatchSpark.discard();
            helper.succeed();
        });
    }

    static void conversion(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 1, 1));
        var receiver = pool(helper, pos);
        var generator = place(helper, pos.south(), ManaMachine.MANA_GENERATOR[GTValues.LV].getBlock(), Direction.NORTH);
        var absorber = (ManaEnergyConverter) place(helper, pos.south(2),
                ManaMachine.PRIMITIVE_MAGIC_ENERGY[GTValues.LV].getBlock(), Direction.NORTH);
        var intake = level.getCapability(BotaniaCapabilities.MANA_RECEIVER, absorber.getBlockPos(), Direction.UP);
        var charge = generator.getTraitOrThrow(NotifiableEnergyContainer.class);
        var absorberMana = absorber.getTraitOrThrow(NotifiableManaContainer.class);
        var absorberEnergy = absorber.getTraitOrThrow(NotifiableEnergyContainer.class);
        long roundTrip = 3 * GTValues.V[GTValues.LV];
        charge.addEnergy(roundTrip);
        helper.runAfterDelay(10, () -> {
            helper.assertValueEqual(receiver.getCurrentMana(), (int) roundTrip, "EU becomes the same quantity of mana");
            receiver.receiveMana(-(int) roundTrip);
            intake.receiveMana((int) roundTrip);
            absorber.setWorkingEnabled(true);
        });
        helper.runAfterDelay(15, () -> {
            helper.assertValueEqual(absorberMana.getStored(), roundTrip, "No conversion without the End Crystal catalyst");
            helper.assertValueEqual(absorberEnergy.getEnergyStored(), 0L, "No EU without the catalyst");
            helper.setBlock(new BlockPos(2, 2, 3), Blocks.OBSIDIAN);
            helper.spawn(EntityType.END_CRYSTAL, 2.5f, 3f, 3.5f);
        });
        helper.runAfterDelay(32, () -> {
            helper.assertValueEqual(receiver.getCurrentMana(), (int) roundTrip, "Mana to EU and back conserves the balance");
            helper.assertValueEqual(charge.getEnergyStored(), 0L, "No stray EU in the generator");
            helper.assertValueEqual(absorberEnergy.getEnergyStored(), 0L, "No stray EU in the absorber");
            helper.assertValueEqual(absorberMana.getStored(), 0L, "No stray mana in the absorber");
            helper.succeed();
        });
    }

    private static MetaMachine place(GameTestHelper helper, BlockPos pos, Block block, Direction front) {
        helper.getLevel().setBlockAndUpdate(pos, block.defaultBlockState());
        var machine = MetaMachine.getMachine(helper.getLevel(), pos);
        machine.setFrontFacing(front);
        return machine;
    }

    private static velrondevs.botania.api.mana.ManaReceiver pool(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel();
        var block = BuiltInRegistries.BLOCK.getValue(Identifier.parse("botania:mana_pool"));
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        var receiver = level.getCapability(BotaniaCapabilities.MANA_RECEIVER, pos, Direction.UP);
        helper.assertTrue(receiver != null, "The native Mana Pool exposes its capability");
        return receiver;
    }
}
