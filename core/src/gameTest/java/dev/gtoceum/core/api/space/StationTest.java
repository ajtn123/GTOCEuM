// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.common.item.behavior.IntCircuitBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.MachinePortTest;
import dev.gtoceum.core.common.data.GTOItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.UUID;

/** Disposable dedicated worlds exercise the real orbit, cross-level travel and ownership checks. */
final class StationTest {
    private static StationNode place(ServerLevel level, BlockPos pos, MachineDefinition machine, UUID owner) {
        level.setBlockAndUpdate(pos, machine.getBlock().defaultBlockState());
        var node = (StationNode) MetaMachine.getMachine(level, pos);
        node.setOwnerUUID(owner);
        return node;
    }

    private static MetaMachine form(ServerLevel level, BlockPos pos, MultiblockMachineDefinition machine, UUID owner) {
        level.setBlockAndUpdate(pos, machine.getBlock().defaultBlockState());
        var controller = MachinePortTest.formPlaced(level, machine, pos, false);
        controller.setOwnerUUID(owner);
        if (!controller.isFormed()) throw new IllegalStateException("Unformed " + machine.getBlock());
        return controller;
    }

    static void verify(ServerLevel earth, ServerLevel orbit) {
        var owner = UUID.randomUUID();
        verifyCollector(orbit, owner);
        var player = FakePlayerFactory.get(earth, new GameProfile(owner, "Lift-Test"));
        var pos = new BlockPos(8, 160, 8);
        var core = place(orbit, pos.east(), SpaceInfrastructure.CORE.get(), owner);
        var dock = place(orbit, pos.east(2), SpaceInfrastructure.DOCK.get(), owner);
        var life = place(orbit, pos.east().north(), SpaceInfrastructure.ENVIRONMENT.get(), owner);
        var connector = place(orbit, pos, SpaceInfrastructure.CONNECTOR.get(), owner);
        core.supply();
        if (connector.network().ready()) throw new IllegalStateException("Unpowered station");
        core.energyContainer.changeEnergy(30000);
        core.supply();
        if (!connector.network().ready()) throw new IllegalStateException("Powered workspace " + connector.network());
        life.setOwnerUUID(UUID.randomUUID());
        if (dock.network().ready()) throw new IllegalStateException("Foreign environment module");
        life.setOwnerUUID(owner);
        place(orbit, pos.east().south(), SpaceInfrastructure.DOCK.get(), owner);
        if (dock.network().ready()) throw new IllegalStateException("Workspace exceeded capacity");
        place(orbit, pos.east().south(2), SpaceInfrastructure.EXTENSION.get(), owner);
        core.supply();
        if (!dock.network().ready() || dock.network().capacity() != 8) throw new IllegalStateException("Extension failed");

        var foot = new BlockPos(pos.getX(), 240, pos.getZ());
        var lift = (SpaceElevatorMachine) form(earth, foot, ElevatorMachines.ELEVATOR.get(), owner);
        var landing = foot.relative(lift.getFrontFacing());
        earth.setBlockAndUpdate(landing.below(), Blocks.STONE.defaultBlockState());
        var inventory = SatelliteCenterTest.bus(lift, IO.IN).getInventory().storage;
        for (int i = 0; i < 4; i++) inventory.insertItem(i, GTOItems.NANOTUBE_SPOOL.asStack(64), false);
        var energy = lift.getEnergyContainer();
        energy.changeEnergy(energy.getEnergyCapacity());
        lift.getRecipeLogic().findAndHandleRecipe();
        if (!lift.running()) throw new IllegalStateException("Lift could not start " + lift.getRecipeLogic().getBestFailureReason());
        orbit.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
        if (SpaceElevatorMachine.transfer(player, lift)) throw new IllegalStateException("Blocked arrival allowed");
        orbit.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
        if (!SpaceElevatorMachine.transfer(player, lift) || player.level() != orbit)
            throw new IllegalStateException("Ascent failed");
        if (!SpaceElevatorMachine.transfer(player, connector) || player.level() != earth)
            throw new IllegalStateException("Descent failed");
        orbit.setBlockAndUpdate(life.getBlockPos(), Blocks.AIR.defaultBlockState());
        if (connector.network().ready()) throw new IllegalStateException("Removed module remained linked");
        GtoceumCore.LOGGER.info("Space station and elevator passed");
    }

    private static void verifyCollector(ServerLevel orbit, UUID owner) {
        var pos = new BlockPos(8, 176, 8);
        var collector = (OrbitalCollector) form(orbit, pos, SpaceInfrastructure.COLLECTOR.get(), owner);
        var front = collector.getFrontFacing();
        var inventory = SatelliteCenterTest.bus(collector, IO.IN).getInventory().storage;
        inventory.insertItem(0, IntCircuitBehaviour.stack(1), false);
        var energy = collector.getEnergyContainer();
        energy.changeEnergy(energy.getEnergyCapacity());
        var logic = collector.getRecipeLogic();
        logic.findAndHandleRecipe();
        if (logic.isWorking()) throw new IllegalStateException("Undocked collector started");
        place(orbit, pos.relative(front), SpaceInfrastructure.DOCK.get(), owner);
        var core = place(orbit, pos.relative(front, 2), SpaceInfrastructure.CORE.get(), owner);
        var life = place(orbit, pos.relative(front, 3), SpaceInfrastructure.ENVIRONMENT.get(), owner);
        core.energyContainer.changeEnergy(30000);
        core.supply();
        logic.findAndHandleRecipe();
        if (!logic.isWorking()) throw new IllegalStateException("Docked collector failed " + logic.getBestFailureReason());
        life.setOwnerUUID(UUID.randomUUID());
        logic.handleRecipeWorking();
        if (!logic.isWaiting()) throw new IllegalStateException("Workspace loss ignored");
        life.setOwnerUUID(owner);
        logic.handleRecipeWorking();
        logic.onRecipeFinish();
        var output = collector.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).findFirst().orElseThrow();
        if (output.tank.getFluidInTank(0).getAmount() < 256000)
            throw new IllegalStateException("Orbital gas missing");
    }
}
