// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.multiblock.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.multiblock.util.AbstractStructureHelper;
import com.gregtechceu.gtceu.api.multiblock.util.BlockInfo;
import com.gregtechceu.gtceu.api.mui.MultiblockSchemaInfo;
import com.gregtechceu.gtceu.api.registry.GTRegistries;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;
import dev.gtoceum.core.common.data.machines.MultiBlockA;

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

    private MachinePortTest() {}

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests -> {
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_machines"),
                    MachinePortTest::checkMachines);
            tests.register(Identifier.fromNamespaceAndPath(GtoceumCore.ID, "gto_multiblock_forms"),
                    MachinePortTest::checkMultiblockForms);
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
        var definition = MultiBlockA.EVAPORATION_PLANT.get();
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
        helper.assertTrue(controller.isFormed(), "The Evaporation Plant must form from its previewed blocks");
        helper.assertFalse(controller.getParts().isEmpty(), "The formed Evaporation Plant must have parts");
        helper.assertTrue(controller instanceof IParallelMachine parallel && parallel.getParallelLimit() == 1,
                "Without a Parallel Hatch the Evaporation Plant runs one recipe at a time");
        helper.succeed();
    }
}
