// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.multiblock.error.PatternStringError;
import com.gregtechceu.gtceu.common.data.machines.GCYMMachines;
import com.gregtechceu.gtceu.common.machine.trait.CleanroomProviderTrait;
import com.gregtechceu.gtceu.common.machine.trait.CleanroomReceiverTrait;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.data.machines.MultiBlockD;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.ModularHatchPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/** No maintenance hatch gives the Processing Plant a clean environment. Only a cleanroom around it does. */
@EventBusSubscriber(modid = GtoceumCore.ID)
public final class PlantCleanroomTest {
    @SubscribeEvent public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests ->
                tests.register(GtoceumCore.id("gto_plant_cleanroom"), PlantCleanroomTest::check));
    }

    private static BlockPos socket(MultiblockControllerMachine machine) {
        return machine.getParts().stream().filter(part -> PartAbility.MAINTENANCE.isApplicable(part.getBlockState().getBlock()))
                .findFirst().orElseThrow().getBlockPos();
    }

    private static MetaMachine fit(MultiblockControllerMachine machine, BlockPos socket, Block hatch) {
        machine.getLevel().setBlockAndUpdate(socket, hatch.defaultBlockState());
        machine.checkAndFormStructure();
        return MetaMachine.getMachine(machine.getLevel(), socket);
    }

    /** An environment control hatch with a cleaning module. */
    private static ModularHatchPartMachine control(GameTestHelper helper, MultiblockControllerMachine machine, BlockPos socket) {
        var hatch = (ModularHatchPartMachine) fit(machine, socket, GTOMachines.MODULAR_CONFIGURATION_MAINTENANCE_HATCH.getBlock());
        helper.assertTrue(machine.isFormed() && hatch.install(module()), "The hatch and its cleaning module must fit");
        return hatch;
    }

    private static ItemStack module() {
        return new ItemStack(GTOMachines.CLEANING_CONFIGURATION_MAINTENANCE_HATCH.asItem());
    }

    private static boolean clean(MultiblockControllerMachine machine) {
        return machine.getTrait(CleanroomReceiverTrait.class).hasActiveCleanroom(CleanroomType.CLEANROOM);
    }

    private static void check(GameTestHelper helper) {
        var plant = MachinePortTest.form(helper, MultiBlockD.PROCESSING_PLANT.get(), new BlockPos(30, 8, 16));
        helper.assertTrue(plant.isFormed(), "Processing Plant " + plant.getDefaultPatternState().getErrors());
        var socket = socket(plant);
        int refused = 0;
        for (var block : PartAbility.MAINTENANCE.getAllBlocks()) {
            boolean cleans = fit(plant, socket, block).getTrait(CleanroomProviderTrait.class) != null;
            helper.assertTrue(plant.isFormed() != cleans, block + " formed " + plant.isFormed());
            if (!cleans) continue;
            refused++;
            var errors = plant.getDefaultPatternState().getErrors();
            helper.assertTrue(errors.size() == 1 && errors.getFirst() instanceof PatternStringError &&
                    errors.getFirst().pos().equals(socket), "One message must name the hatch, not " + errors);
        }
        helper.assertTrue(refused > 0, "Cleaning hatches must exist");

        // A machine that gets its cleanroom from a hatch or from a room around it. The trait stands in for the room.
        var bath = MachinePortTest.form(helper, GCYMMachines.LARGE_CHEMICAL_BATH.get(), new BlockPos(8, 4, 8));
        helper.assertTrue(bath.isFormed(), "Large Chemical Bath " + bath.getDefaultPatternState().getErrors());
        var room = new CleanroomProviderTrait();
        room.setActive(true);
        var hatch = control(helper, bath, socket(bath));
        helper.assertTrue(clean(bath), "The cleaning module serves other machines");
        hatch.removeModule();
        helper.assertTrue(!clean(bath), "Without the module there is no cleanroom");
        hatch.install(module());
        bath.getTrait(CleanroomReceiverTrait.class).setCleanroomProvider(room);
        hatch.removeModule();
        helper.assertTrue(clean(bath), "The room serves the machine without the module");
        hatch.install(module());
        bath.getTrait(CleanroomReceiverTrait.class).removeCleanroom();
        helper.assertTrue(clean(bath), "The module serves the machine when the room breaks");

        hatch = control(helper, plant, socket);
        helper.assertTrue(!clean(plant), "The cleaning module does not serve the plant");
        plant.getTrait(CleanroomReceiverTrait.class).setCleanroomProvider(room);
        helper.assertTrue(clean(plant), "A room serves the plant");
        hatch.removeModule();
        helper.assertTrue(clean(plant), "The room serves the plant without the module too");
        helper.succeed();
    }
}
