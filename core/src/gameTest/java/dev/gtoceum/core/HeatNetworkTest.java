// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import dev.gtoceum.core.common.data.GTOMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
import dev.gtoceum.core.common.machine.ThermalMachine;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.ModularHatchPartMachine;
import com.gregtechceu.gtceu.common.data.GTMaterials;

@EventBusSubscriber(modid = GtoceumCore.ID)
public final class HeatNetworkTest {
    @SubscribeEvent public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests ->
                tests.register(GtoceumCore.id("gto_heat_network"), HeatNetworkTest::check));
    }

    private static ThermalMachine place(GameTestHelper helper, BlockPos pos, net.minecraft.world.level.block.Block block) {
        helper.setBlock(pos, block);
        var machine = (ThermalMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        machine.setFrontFacing(Direction.NORTH);
        return machine;
    }

    private static ModularHatchPartMachine hatch(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, GTOMachines.MODULAR_CONFIGURATION_MAINTENANCE_HATCH.get().getBlock());
        var hatch = (ModularHatchPartMachine) MetaMachine.getMachine(helper.getLevel(), helper.absolutePos(pos));
        hatch.setFrontFacing(Direction.WEST);
        return hatch;
    }

    private static void check(GameTestHelper helper) {
        var p = new BlockPos(5, 4, 5);
        var heater = place(helper, p, GTOMachines.ELECTRIC_HEATER.get().getBlock());
        var valve = place(helper, p.above(), GTOMachines.HEAT_VALVE.get().getBlock());
        helper.setBlock(p.above(2), dev.gtoceum.core.common.data.GTOBlocks.NORMAL_HEAT_PIPE.get());
        var boiler = place(helper, p.above(3), GTOMachines.BOILER.get().getBlock());
        helper.setBlock(p.above().east(), Blocks.REDSTONE_BLOCK);
        boiler.importFluids.setFluidInTank(0, GTMaterials.Water.getFluid(60));
        boiler.exportFluids.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
        var solid = place(helper, p.east(5), GTOMachines.HEATER.get().getBlock());
        var cooler = place(helper, p.east(6), GTOMachines.COOLER.get().getBlock());
        solid.importItems.setStackInSlot(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COAL));
        cooler.importFluids.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
        var source = place(helper, p.south(6), GTOMachines.ELECTRIC_HEATER.get().getBlock());
        var facing = hatch(helper, p.south(6).east());
        var turned = hatch(helper, p.south(6).west());
        var creative = place(helper, p.south(3), GTOMachines.CREATIVE_HEAT_SOURCE.get().getBlock());
        helper.setBlock(p.south(3).above(), dev.gtoceum.core.common.data.GTOBlocks.NORMAL_HEAT_PIPE.get());
        var warmed = place(helper, p.south(3).above(2), GTOMachines.BOILER.get().getBlock());
        creative.setTemperature(450);
        helper.onEachTick(() -> {
            heater.energyContainer.changeEnergy(640);
            source.energyContainer.changeEnergy(640);
        });
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(heater.temperature() > 293 && boiler.temperature() == 293 && !valve.contact(Direction.UP),
                    "Powered valve isolates the boiler " + heater.temperature() + "/" + boiler.temperature());
            var readings = dev.gtoceum.core.integration.jade.MachineReadings.read(heater,
                    net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel()));
            helper.assertTrue(readings.getIntOr("temperature", 0) == heater.temperature() &&
                    readings.getIntOr("limit", 0) == 1200, "Show the live heater temperature and its ceiling");
            helper.setBlock(p.above().east(), Blocks.AIR);
        });
        helper.runAfterDelay(480, () -> {
            helper.assertTrue(boiler.temperature() >= 360 && boiler.importFluids.getFluidInTank(0).getAmount() == 60,
                    "Blocked steam preserves water at " + boiler.temperature());
            helper.assertTrue(cooler.exportFluids.getFluidInTank(0).getAmount() == 990,
                    "Solid fuel and water cooler " + solid.temperature() + "/" + cooler.temperature());
            boiler.exportFluids.setFluidInTank(0, net.neoforged.neoforge.fluids.FluidStack.EMPTY);
        });
        helper.runAfterDelay(530, () -> {
            helper.assertTrue(facing.temperature() > 320 && turned.temperature() == -1,
                    "The modular hatch takes heat in through its front only " + facing.temperature() + "/" +
                            turned.temperature());
            helper.assertTrue(creative.temperature() == 450 && warmed.temperature() >= 449,
                    "The creative source heats to its set temperature and keeps it " + creative.temperature() + "/" +
                            warmed.temperature());
            MachinePortTest.openWindow(helper, facing);
            helper.assertTrue(facing.install(new net.minecraft.world.item.ItemStack(GTOMachines.ELECTRIC_HEATER.asItem())) &&
                    facing.temperature() == 293 && facing.receive(1200, 2, 4) == 0, "A heater holds its own temperature");
            helper.assertTrue(boiler.exportFluids.getFluidInTank(0).is(GTMaterials.Steam.getFluid()) &&
                    boiler.importFluids.getFluidInTank(0).getAmount() < 60, "Unblocked boiler produces steam");
            helper.succeed();
        });
    }
}
