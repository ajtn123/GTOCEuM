// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.multiblock.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.multiblock.util.AbstractStructureHelper;
import com.gregtechceu.gtceu.api.multiblock.util.BlockInfo;
import com.gregtechceu.gtceu.api.mui.MultiblockSchemaInfo;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.LaserHatchPartMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.registries.RegisterEvent;

import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.machines.MultiBlockA;
import dev.gtoceum.core.common.machine.multiblock.part.LargeSteamHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.SteamVentHatchMachine;

import it.unimi.dsi.fastutil.ints.Int2IntArrayMap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine.DEFAULT_STRUCTURE;

/** GameTests for the machines ported from GTOCore. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class MachinePortTest {

    /** The multiblocks the converter keeps at GTOCore a5edd56b; docs/core-port-machines.md lists the rest. */
    private static final int MIN_PORTED_MULTIBLOCKS = 90;
    /** The single-block machines the converter keeps at GTOCore a5edd56b, one per tier. */
    private static final int MIN_PORTED_SINGLE_BLOCKS = 270;

    private MachinePortTest() {}

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests -> {
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_machines"),
                    MachinePortTest::checkMachines);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_multiblock_forms"),
                    MachinePortTest::checkMultiblockForms);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_single_block_machines"),
                    MachinePortTest::checkSingleBlockMachines);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_steam_multiblock_forms"),
                    MachinePortTest::checkSteamMultiblockForms);
        });
    }

    /** Every ported multiblock registers, and its structure builds from GTOCore's pattern. */
    private static void checkMachines(GameTestHelper helper) {
        List<MultiblockMachineDefinition> multiblocks = GTRegistries.MACHINES.stream()
                .filter(definition -> definition.getId().getNamespace().equals(GtoceumCore.ID))
                .filter(MultiblockMachineDefinition.class::isInstance)
                .map(MultiblockMachineDefinition.class::cast)
                .toList();
        helper.assertTrue(multiblocks.size() >= MIN_PORTED_MULTIBLOCKS,
                "Expected at least " + MIN_PORTED_MULTIBLOCKS + " ported multiblocks, found " + multiblocks.size());
        List<String> broken = new ArrayList<>();
        for (var definition : multiblocks) {
            try {
                var pattern = definition.getStructurePatterns().get(DEFAULT_STRUCTURE);
                if (pattern == null || pattern.get() == null) broken.add(definition.getId() + ": no pattern");
            } catch (RuntimeException e) {
                broken.add(definition.getId() + ": " + e);
            }
        }
        helper.assertTrue(broken.isEmpty(), "Patterns that do not build: " + broken);
        helper.succeed();
    }

    /**
     * The Evaporation Plant, a plain GTOCore multiblock, forms from the blocks its own pattern previews, and takes its
     * parallel from the stand-in for GTOLib's electric multiblock.
     */
    private static void checkMultiblockForms(GameTestHelper helper) {
        var controller = form(helper, MultiBlockA.EVAPORATION_PLANT.get());
        helper.assertTrue(controller.isFormed(), "The Evaporation Plant must form from its previewed blocks");
        helper.assertFalse(controller.getParts().isEmpty(), "The formed Evaporation Plant must have parts");
        helper.assertTrue(controller instanceof IParallelMachine parallel && parallel.getParallelLimit() == 1,
                "Without a Parallel Hatch the Evaporation Plant runs one recipe at a time");
        helper.succeed();
    }

    /** A steam multiblock forms with the Steam Vent Hatch its structure requires. */
    private static void checkSteamMultiblockForms(GameTestHelper helper) {
        var controller = form(helper, MultiBlockA.STEAM_PRESSOR.get());
        helper.assertTrue(controller.isFormed(), "The Steam Compressor must form from its previewed blocks");
        helper.assertTrue(controller.getParts().stream().anyMatch(SteamVentHatchMachine.class::isInstance),
                "The formed Steam Compressor must have its Steam Vent Hatch");
        helper.succeed();
    }

    /**
     * The single-block machines register: simple machines with their recipe types, GTOCore's higher-amperage laser
     * hatches, and the large steam hatch that takes only steam.
     */
    private static void checkSingleBlockMachines(GameTestHelper helper) {
        long singleBlocks = GTRegistries.MACHINES.stream()
                .filter(definition -> definition.getId().getNamespace().equals(GtoceumCore.ID))
                .filter(definition -> !(definition instanceof MultiblockMachineDefinition))
                .count();
        helper.assertTrue(singleBlocks >= MIN_PORTED_SINGLE_BLOCKS,
                "Expected at least " + MIN_PORTED_SINGLE_BLOCKS + " ported single-block machines, found " + singleBlocks);
        helper.assertTrue(GTOMachines.ARC_GENERATOR[GTValues.LV].get().getRecipeTypes()[0] ==
                GTORecipeTypes.ARC_GENERATOR_RECIPES.get(), "The LV Arc Generator must run arc generator recipes");

        BlockPos laserPos = new BlockPos(1, 2, 1);
        helper.setBlock(laserPos, GTOMachines.LASER_INPUT_HATCH_16384[GTValues.IV].get().getBlock());
        helper.assertTrue(MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(laserPos))
                instanceof LaserHatchPartMachine, "The IV 16384A laser target hatch must place");

        BlockPos steamPos = new BlockPos(2, 2, 1);
        helper.setBlock(steamPos, GTOMachines.LARGE_STEAM_HATCH.get().getBlock());
        var hatch = (LargeSteamHatchPartMachine) MetaMachine.getMachine(helper.getLevel(),
                helper.absolutePos(steamPos));
        helper.assertTrue(hatch != null, "The Large Steam Input Hatch must place");
        helper.assertTrue(hatch.tank.fill(GTMaterials.Steam.getFluid(1000), IFluidHandler.FluidAction.SIMULATE) == 1000,
                "The Large Steam Input Hatch must take steam");
        helper.assertTrue(hatch.tank.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.SIMULATE) == 0,
                "The Large Steam Input Hatch must not take water");
        helper.succeed();
    }

    /** Places {@code definition}'s controller and the blocks its pattern previews, and checks the structure. */
    private static MultiblockControllerMachine form(GameTestHelper helper, MultiblockMachineDefinition definition) {
        BlockPos controllerPos = new BlockPos(3, 2, 1);
        helper.setBlock(controllerPos, definition.getBlock());
        var controller = (MultiblockControllerMachine) MetaMachine.getMachine(helper.getLevel(),
                helper.absolutePos(controllerPos));
        helper.assertTrue(controller != null, "The controller must place");

        var pattern = (BlockPattern) definition.getStructurePatterns().get(DEFAULT_STRUCTURE).get();
        var slices = new Int2IntArrayMap();
        for (int i = 0; i < pattern.getSlices().length; i++) slices.put(i, pattern.getSlices()[i].getMinRepeats());
        Map<BlockPos, BlockInfo> blocks = new HashMap<>();
        AbstractStructureHelper.blockPattern(slices).populate(new MultiblockSchemaInfo(definition), blocks, pattern,
                null, controller.getFrontFacing(), controller.getUpwardsFacing(), controller.isFlipped());
        BlockPos schemaController = blocks.entrySet().stream()
                .filter(entry -> entry.getValue().getBlockState().is(definition.getBlock()))
                .map(Map.Entry::getKey)
                .findFirst().orElseThrow();
        BlockPos offset = controller.getBlockPos().subtract(schemaController);
        blocks.forEach((pos, info) -> {
            if (!info.getBlockState().is(definition.getBlock())) {
                helper.getLevel().setBlockAndUpdate(pos.offset(offset), info.getBlockState());
            }
        });
        controller.checkAndFormStructure();
        return controller;
    }
}
