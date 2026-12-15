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
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.api.research.DataCrystal;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.common.machine.multiblock.part.research.SimpleResearchTagPartMachine;
import com.gregtechceu.gtceu.common.data.GTMaterials;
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
        verifyIndustry(orbit, owner);
        verifySolar(earth, orbit, owner);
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
        verifyData(earth, lift, owner);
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

    private static void verifyData(ServerLevel earth, SpaceElevatorMachine lift, UUID owner) {
        var side = lift.getFrontFacing().getClockWise();
        var data = (EngineeringModule) form(earth, lift.getBlockPos().relative(side, 3), ElevatorMachines.DATA.get(), owner);
        var sampler = data.getParts().stream().filter(SimpleResearchTagPartMachine.class::isInstance)
                .map(SimpleResearchTagPartMachine.class::cast).findFirst().orElseThrow();
        sampler.setOwnerUUID(owner);
        sampler.getInventory().setStackInSlot(0, GTOItems.DATA_CRYSTAL_MK1.asStack());
        var resources = (ElevatorModuleMachine) form(earth, lift.getBlockPos().relative(side, -3),
                ElevatorMachines.RESOURCES.get(), owner);
        var input = SatelliteCenterTest.bus(resources, IO.IN).getInventory().storage;
        input.insertItem(0, GTOItems.SPACE_DRONE_MK1.asStack(16), false);
        input.insertItem(1, IntCircuitBehaviour.stack(1), false);
        SatelliteCenterTest.fill(resources, GTMaterials.RocketFuel.getFluid(10000));
        data.setOwnerUUID(UUID.randomUUID());
        EngineeringModule.record(lift, 200);
        data.setOwnerUUID(owner);
        EngineeringModule.record(lift, 200 / (3 + lift.getTier()) - 1);
        if (DataCrystal.read(sampler.getInventory().getStackInSlot(0)) != null)
            throw new IllegalStateException("Early or foreign engineering data");
        var logic = resources.getRecipeLogic();
        logic.findAndHandleRecipe();
        if (!logic.isWorking()) throw new IllegalStateException("Engineering run " + logic.getBestFailureReason());
        logic.onRecipeFinish();
        var crystal = DataCrystal.read(sampler.getInventory().getStackInSlot(0));
        if (crystal == null || crystal.points().get(ResearchTag.INTERSTELLAR_ENGINEERING) != 2)
            throw new IllegalStateException("Missing linked engineering data " + crystal);
    }

    private static void verifySolar(ServerLevel earth, ServerLevel orbit, UUID owner) {
        var pos = new BlockPos(8, 250, 8);
        var sail = (Photovoltaics.Station) form(orbit, pos, Photovoltaics.Array.ENERGETIC.sail.get(), owner);
        var logic = sail.getRecipeLogic();
        logic.findAndHandleRecipe();
        if (logic.isWorking()) throw new IllegalStateException("Dry sail");
        SatelliteCenterTest.fill(sail, GTMaterials.DistilledWater.getFluid(8));
        var power = sail.getEnergyContainer();
        power.changeEnergy(-power.getEnergyStored());
        var roof = pos.above(2);
        orbit.setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
        if (sail.createCustomRecipe() != null) throw new IllegalStateException("Covered sail");
        orbit.removeBlock(roof, false);
        logic.findAndHandleRecipe();
        if (!logic.isWorking()) throw new IllegalStateException("Sail failed " + logic.getBestFailureReason());
        logic.handleRecipeWorking();
        if (power.getEnergyStored() != 512) throw new IllegalStateException("Sail energy " + power.getEnergyStored());
        var station = (Photovoltaics.Station) form(earth, pos.above(10), Photovoltaics.Array.VIBRANT.station.get(), owner);
        if (earth.getSkyDarken() < 11 && station.createCustomRecipe() == null)
            throw new IllegalStateException("No surface generation in daylight");
        earth.setBlockAndUpdate(pos.above(12), Blocks.STONE.defaultBlockState());
        if (station.createCustomRecipe() != null) throw new IllegalStateException("Covered station");
        var wrong = (Photovoltaics.Station) form(earth, pos.above(20), Photovoltaics.Array.PULSATING.sail.get(), owner);
        if (wrong.createCustomRecipe() != null) throw new IllegalStateException("Surface sail");
    }

    private static void verifyCollector(ServerLevel orbit, UUID owner) {
        var pos = new BlockPos(8, 176, 8);
        var collector = (OrbitalMachine) form(orbit, pos, SpaceInfrastructure.COLLECTOR.get(), owner);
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

    private static void verifyIndustry(ServerLevel orbit, UUID owner) {
        var pos = new BlockPos(8, 192, 8);
        var receiver = (ProbeReceiver) form(orbit, pos, SpaceInfrastructure.RECEIVER.get(), owner);
        var input = SatelliteCenterTest.bus(receiver, IO.IN).getInventory().storage;
        input.insertItem(0, GTOItems.SPACE_PROBE_MK1.asStack(), false);
        input.insertItem(1, IntCircuitBehaviour.stack(1), false);
        var energy = receiver.getEnergyContainer();
        energy.changeEnergy(energy.getEnergyCapacity());
        var logic = receiver.getRecipeLogic();
        var roof = pos.relative(receiver.getFrontFacing().getOpposite()).offset(4, 4, 4);
        orbit.setBlockAndUpdate(roof, Blocks.GLASS.defaultBlockState());
        logic.findAndHandleRecipe();
        if (logic.isWorking()) throw new IllegalStateException("Probe ignored roof");
        orbit.removeBlock(roof, false);
        logic.findAndHandleRecipe();
        if (!logic.isWorking()) throw new IllegalStateException("Probe failed " + logic.getBestFailureReason());
        logic.onRecipeFinish();
        var hatch = receiver.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).findFirst().orElseThrow();
        if (hatch.tank.getFluidInTank(0).getAmount() != 100 || input.getStackInSlot(0).isEmpty())
            throw new IllegalStateException("Probe yield or catalyst");
        verifyDyson(orbit, owner, receiver, hatch);
        var miner = (StarcoreMiner) form(orbit, pos.above(8), SpaceInfrastructure.STARCORE.get(), owner);
        if (miner.createCustomRecipe() != null) throw new IllegalStateException("Orbital ore exploit");
        var ores = StarcoreMiner.outputs(orbit.getServer().getLevel(SpaceBody.MOON.surface()));
        if (ores.isEmpty() || ores.stream().anyMatch(stack -> stack.getCount() != 65536) ||
                ores.stream().map(stack -> stack.getItem()).distinct().count() != ores.size())
            throw new IllegalStateException("Incorrect lunar ore set " + ores);
        pos = pos.above(8);
        for (var machine : java.util.List.of(SpaceInfrastructure.SMELTER, SpaceInfrastructure.FORGE,
                SpaceInfrastructure.NANO, SpaceInfrastructure.DRONES, SpaceInfrastructure.BIO, SpaceInfrastructure.PRINTER)) {
            pos = pos.above(7);
            form(orbit, pos, machine.get(), owner);
        }
    }

    private static void verifyDyson(ServerLevel orbit, UUID owner, ProbeReceiver probe, FluidHatchPartMachine hatch) {
        var earth = orbit.getServer().overworld();
        var data = DysonSphere.get(earth);
        var silo = (DysonSilo) form(earth, new BlockPos(8, 180, 8), DysonMachines.SILO.get(), owner);
        var receiver = (DysonReceiver) form(earth, new BlockPos(8, 190, 8), DysonMachines.RECEIVER.get(), owner);
        if (receiver.createCustomRecipe() != null) throw new IllegalStateException("Empty sphere produced power");
        var launch = earth.recipeAccess().recipeMap().byType(GTORecipeTypes.DYSON_SPHERE_RECIPES.get())
                .iterator().next().value();
        var bus = SatelliteCenterTest.bus(silo, IO.IN).getInventory().storage;
        if (silo.fullModifyRecipe(launch).duration != 200) throw new IllegalStateException("Earth launch duration");
        var pluto = earth.getServer().getLevel(SpaceBody.PLUTO.surface());
        var distant = (DysonSilo) form(pluto, new BlockPos(8, 190, 8), DysonMachines.SILO.get(), owner);
        if (distant.fullModifyRecipe(launch).duration != 7900 || launch.duration != 200)
            throw new IllegalStateException("Pluto launch duration or shared recipe mutation");
        if (SpaceBody.PLUTO.receiverCWU(100000) != 1580000 || SpaceBody.SOLAR_SURFACE.launchTicks(200) != 50)
            throw new IllegalStateException("Dyson distance extremes");
        bus.insertItem(0, GTOItems.DYSON_SWARM_MODULE.asStack(64), false);
        var logic = silo.getRecipeLogic();
        logic.setupRecipe(launch);
        if (!logic.isWorking() || !bus.getStackInSlot(0).isEmpty()) throw new IllegalStateException("Silo inputs");
        logic.interruptRecipe();
        if (data.state(earth).launches() != 0) throw new IllegalStateException("Interrupted launch");
        bus.insertItem(0, GTOItems.DYSON_SWARM_MODULE.asStack(64), false);
        logic.setupRecipe(launch);
        logic.onRecipeFinish();
        if (data.state(orbit).launches() != 1 || receiver.createCustomRecipe() == null)
            throw new IllegalStateException("Launch did not reach Earth orbit");
        var damaged = new DysonSphere.State(201, 100);
        if (damaged.wear(0).launches() != 200 || damaged.launch(1).damage() != 0 ||
                damaged.launch(1).launches() != 201 || damaged.power() >= damaged.launch(1).power())
            throw new IllegalStateException("Sphere wear and repair");
        data.update(earth, damaged);
        var ops = com.mojang.serialization.JsonOps.INSTANCE;
        var saved = DysonSphere.CODEC.encodeStart(ops, data).getOrThrow();
        if (!DysonSphere.CODEC.parse(ops, saved).getOrThrow().state(orbit).equals(damaged))
            throw new IllegalStateException("Sphere persistence");
        var work = probe.getRecipeLogic();
        work.findAndHandleRecipe();
        if (!work.isWorking() || receiver.createCustomRecipe() != null) throw new IllegalStateException("Probe lease");
        work.onRecipeFinish();
        if (hatch.tank.getFluidInTank(0).getAmount() != 300 || receiver.createCustomRecipe() == null)
            throw new IllegalStateException("Probe boost or release " + hatch.tank.getFluidInTank(0));
        data.update(earth, new DysonSphere.State(DysonSphere.LIMIT, 0));
        if (silo.beforeWorking(launch)) throw new IllegalStateException("Sphere capacity");
    }
}
