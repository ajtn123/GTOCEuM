// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.storage.StorageCells;
import appeng.core.definitions.AEItems;
import cc.aoii.chemistry.fluid.ChemicalPhases;
import cc.aoii.chemistry.integration.stellaris.StellarisMaterials;
import cc.aoii.chemistry.material.IndustrialGases;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.data.worldgen.bedrockfluid.BedrockFluidVeinSavedData;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.blockentity.FluidPipeBlockEntity;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterialBlocks;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.fluid.potion.PotionFluidHelper;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.mojang.serialization.JsonOps;
import dev.gtoceum.core.api.space.SpaceWorldVerification;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.List;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

/** The 7 × 11 × 7 room holds the rig at y=1..7 and a single-channel transport line at y=9. */
final class FluidTransportTest {
    private FluidTransportTest() {}

    static void check(GameTestHelper h) {
        bucket(h, Items.WATER_BUCKET.getDefaultInstance(), Fluids.WATER);
        bucket(h, Items.LAVA_BUCKET.getDefaultInstance(), Fluids.LAVA);
        bucket(h, Items.MILK_BUCKET.getDefaultInstance(), NeoForgeMod.MILK.get());
        if (ModList.get().isLoaded("stellaris")) {
            for (var name : StellarisMaterials.SOURCES.keySet()) {
                if (name.equals("oxygen")) continue;
                var item = BuiltInRegistries.ITEM.getOptional(StellarisMaterials.ITEMS.get(name + "_bucket")).orElseThrow();
                bucket(h, item.getDefaultInstance(), BuiltInRegistries.FLUID.getOptional(StellarisMaterials.fluid(name)).orElseThrow());
            }
        }

        var level = h.getLevel();
        var rig = h.absolutePos(new BlockPos(3, 1, 3));
        var link = rig.above(8);
        level.setBlockAndUpdate(link.west(), GTMachines.FLUID_EXPORT_HATCH[GTValues.MV].get().getBlock().defaultBlockState());
        level.setBlockAndUpdate(link.east(), GTMachines.FLUID_IMPORT_HATCH[GTValues.MV].get().getBlock().defaultBlockState());
        var pipe = GTMaterialBlocks.FLUID_PIPE_BLOCKS.get(TagPrefix.pipeNormalFluid.value(), GTMaterials.Titanium.get());
        level.setBlockAndUpdate(link, pipe.getDefaultState());
        h.runAfterDelay(5, () -> {
            try {
                transport(h, link);
                drill(h, rig);
            } catch (RuntimeException failure) {
                GtoceumCore.LOGGER.error("gto_fluid_transport failed", failure);
                if (failure.getMessage() != null) throw failure;
                throw new IllegalStateException("gto_fluid_transport failed with " + failure, failure);
            } finally {
                level.removeBlock(link, false);
                level.removeBlock(link.west(), false);
                level.removeBlock(link.east(), false);
            }
            h.succeed();
        });
    }

    private static void bucket(GameTestHelper h, ItemStack container, Fluid fluid) {
        empty(h, container, new FluidStack(fluid, 1000), Items.BUCKET);
    }

    private static FluidStack empty(GameTestHelper h, ItemStack container, FluidStack expected, Item remainder) {
        var slot = new ItemStacksResourceHandler(1);
        slot.set(0, ItemResource.of(container), 1);
        var handler = ItemAccess.forHandlerIndexStrict(slot, 0).getCapability(Capabilities.Fluid.ITEM);
        if (handler == null || handler.size() != 1) throw new IllegalStateException("Missing fluid slot on " + container);
        var liquid = handler.getResource(0);
        var contents = liquid.toStack(Math.toIntExact(handler.getAmountAsLong(0)));
        exact(h, expected, contents, "container " + container);
        try (var transaction = Transaction.openRoot()) {
            h.assertTrue(handler.extract(liquid, contents.getAmount(), transaction) == contents.getAmount(),
                    "Could not drain " + container);
            transaction.commit();
        }
        h.assertTrue(slot.getAmountAsLong(0) == 1 && slot.getResource(0).is(remainder),
                "Expected " + remainder + " after draining " + container);
        return contents;
    }

    private static void transport(GameTestHelper h, BlockPos link) {
        var level = h.getLevel();
        var source = (FluidHatchPartMachine) MetaMachine.getMachine(level, link.west());
        var sink = (FluidHatchPartMachine) MetaMachine.getMachine(level, link.east());
        var pipe = (FluidPipeBlockEntity) level.getBlockEntity(link);
        source.setFrontFacing(Direction.EAST);
        sink.setFrontFacing(Direction.WEST);
        pipe.setConnection(Direction.WEST, true, false);
        pipe.setConnection(Direction.EAST, true, false);
        h.assertTrue(pipe.getTankList().getTanks() == 1 && pipe.getNodeData().isGasProof(), "Expected one gastight channel");

        var samples = new ArrayList<FluidStack>();
        for (var brew : List.of(Potions.SWIFTNESS, Potions.LONG_SWIFTNESS)) {
            var potion = PotionContents.createItemStack(Items.POTION, brew);
            var expected = PotionFluidHelper.getFluidFromPotion(brew, PotionFluidHelper.BOTTLE_AMOUNT);
            samples.add(empty(h, potion, expected, Items.GLASS_BOTTLE));
        }
        var gas = GTMaterials.Nitrogen.getFluid(FluidStorageKeys.GAS, 500);
        var compressed = GTMaterials.Nitrogen.getFluid(ChemicalPhases.HIGH_PRESSURE_GAS, 1000);
        h.assertTrue(compressed.is(IndustrialGases.HighPressureNitrogen.getFluid()) &&
                !compressed.is(gas.getFluid()), "High-pressure nitrogen needs its own fluid");
        samples.add(gas);
        samples.add(compressed);

        var received = new ArrayList<FluidStack>();
        for (int i = 0; i < samples.size(); i++) {
            var sample = samples.get(i);
            h.assertTrue(source.tank.fillInternal(sample.copy(), EXECUTE) == sample.getAmount(), "Load " + sample);
            source.tank.exportToNearby(Direction.EAST);
            h.assertTrue(source.tank.isEmpty(), "Export hatch did not empty for " + sample);
            exact(h, sample, pipe.getTankList().getFluidInTank(0), "pipe inlet");
            if (i > 0) {
                // Leave the previous lot in the receiving hatch. Even two potions with the same fluid must wait.
                pump(pipe);
                exact(h, sample, pipe.getTankList().getFluidInTank(0), "blocked pipe");
                var previous = sink.tank.drainInternal(Integer.MAX_VALUE, EXECUTE);
                exact(h, samples.get(i - 1), previous, "occupied hatch");
                received.add(previous);
            }
            pump(pipe);
            h.assertTrue(pipe.getTankList().getFluidInTank(0).isEmpty(), "Pipe held " + sample + " after release");
            exact(h, sample, sink.tank.getFluidInTank(0), "import hatch");
        }
        received.add(sink.tank.drainInternal(Integer.MAX_VALUE, EXECUTE));
        h.assertTrue(sink.tank.isEmpty(), "Import hatch did not empty");
        if (ModList.get().isLoaded("ae2")) Cell.roundTrip(h, received);
        for (int i = 0; i < received.size(); i++) {
            exact(h, samples.get(i), received.get(i), "returned lot");
            if (i >= 2) continue;
            var bottle = PotionFluidHelper.fillBottle(Items.GLASS_BOTTLE.getDefaultInstance(), received.get(i));
            h.assertTrue(bottle.is(Items.POTION) && bottle.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY)
                    .is(i == 0 ? Potions.SWIFTNESS : Potions.LONG_SWIFTNESS), "Wrong potion in bottle " + i);
        }
    }

    private static void pump(FluidPipeBlockEntity pipe) {
        // The pipe checks its inlet mask on one update and distributes on the next, at a random tick offset.
        for (int i = 0; i < 2 * FluidPipeBlockEntity.FREQUENCY; i++) pipe.update();
    }

    private static void exact(GameTestHelper h, FluidStack expected, FluidStack actual, String stage) {
        h.assertTrue(FluidStack.isSameFluidSameComponents(expected, actual) && expected.getAmount() == actual.getAmount(),
                stage + " expected " + expected + ", found " + actual);
    }

    private static final class Cell {
        static void roundTrip(GameTestHelper h, List<FluidStack> samples) {
            var source = IActionSource.empty();
            var stack = AEItems.FLUID_CELL_1K.stack();
            var cell = StorageCells.getCellInventory(stack, null);
            for (var fluid : samples) {
                h.assertTrue(cell.insert(AEFluidKey.of(fluid), fluid.getAmount(), Actionable.MODULATE, source) ==
                        fluid.getAmount(), "Cell rejected " + fluid);
            }
            var ops = h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
            var saved = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
            var restored = StorageCells.getCellInventory(ItemStack.CODEC.parse(ops, saved).getOrThrow(), null);
            var contents = restored.getAvailableStacks();
            h.assertTrue(contents.size() == samples.size(), "Cell merged potion contents or nitrogen grades");
            for (int i = 0; i < samples.size(); i++) {
                var sample = samples.get(i);
                var key = (AEFluidKey) contents.keySet().stream().filter(k -> AEFluidKey.matches(k, sample))
                        .findFirst().orElseThrow(() -> new IllegalStateException("Missing " + sample + " after cell reload"));
                long amount = restored.extract(key, Long.MAX_VALUE, Actionable.MODULATE, source);
                samples.set(i, key.toStack(Math.toIntExact(amount)));
            }
            h.assertTrue(restored.getAvailableStacks().isEmpty(), "The reloaded cell still contains fluid");
        }
    }

    private static void drill(GameTestHelper h, BlockPos rig) {
        var level = h.getLevel();
        // The controller is on the edge of the 3 × 3 base. Reserve room for either horizontal axis.
        var footprint = BlockPos.betweenClosed(rig.offset(-2, 0, -2), rig.offset(2, 6, 2));
        for (var pos : footprint) h.assertTrue(level.isEmptyBlock(pos), "Drill site occupied at " + pos);
        var data = BedrockFluidVeinSavedData.getOrCreate(level);
        var chunk = new ChunkPos(rig.getX() >> 4, rig.getZ() >> 4);
        var original = data.veinFluids.remove(chunk);
        try {
            h.assertTrue(SpaceWorldVerification.fluid(level, rig) != null, "No usable Overworld reservoir at " + rig);
        } finally {
            // No server tick can run between replacing the local field and restoring the original entry.
            if (original == null) data.veinFluids.remove(chunk);
            else data.veinFluids.put(chunk, original);
            level.removeBlock(rig, false);
            for (var pos : footprint) if (!level.isEmptyBlock(pos)) level.removeBlock(pos.immutable(), false);
        }
    }
}
