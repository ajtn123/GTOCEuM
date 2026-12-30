// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.common.machine.multiblock.part.DataAccessHatchMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import dev.gtoceum.core.api.research.scanning.DataScanningManager;
import dev.gtoceum.core.api.research.ResearchTemplate;
import dev.gtoceum.core.api.research.TeamResearch;
import com.gregtechceu.gtceu.integration.ae2.machine.MEOutputBusPartMachine;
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
import dev.gtoceum.core.api.mining.MineController;
import dev.gtoceum.core.api.mining.MiningFixtures;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.UUID;

/** Disposable dedicated worlds exercise the real orbit, cross-level travel and ownership checks. */
final class StationTest {
    static final BlockPos LIFT_TOP = new BlockPos(40, 160, 40);
    private static final BlockPos LUNAR_DRILL = new BlockPos(8, 192, 8);

    static void ride(net.minecraft.server.level.ServerPlayer pilot, boolean up) {
        var earth = pilot.level().getServer().overworld();
        var orbit = earth.getServer().getLevel(SpaceBody.EARTH.orbit());
        var owner = pilot.getUUID();
        var top = LIFT_TOP;
        var foot = top.atY(240);
        if (up) {
            earth.setChunkForced(2, 2, true);
            orbit.setChunkForced(2, 2, true);
        }
        var core = up ? place(orbit, top.east(), SpaceInfrastructure.CORE.get(), owner) :
                (StationNode) MetaMachine.getMachine(orbit, top.east());
        if (up) {
            place(orbit, top.east(2), SpaceInfrastructure.DOCK.get(), owner);
            place(orbit, top.east().north(), SpaceInfrastructure.ENVIRONMENT.get(), owner);
            place(orbit, top, SpaceInfrastructure.CONNECTOR.get(), owner);
        }
        core.energyContainer.changeEnergy(core.energyContainer.getEnergyCapacity());
        core.supply();
        var lift = up ? (SpaceElevatorMachine) form(earth, foot, ElevatorMachines.ELEVATOR.get(), owner) :
                (SpaceElevatorMachine) MetaMachine.getMachine(earth, foot);
        if (up) {
            var inventory = SatelliteCenterTest.bus(lift, IO.IN).getInventory().storage;
            for (int i = 0; i < 4; i++) inventory.insertItem(i, GTOItems.NANOTUBE_SPOOL.asStack(64), false);
            earth.setBlockAndUpdate(foot.relative(lift.getFrontFacing()).below(), Blocks.STONE.defaultBlockState());
        }
        lift.getEnergyContainer().changeEnergy(lift.getEnergyContainer().getEnergyCapacity());
        if (!lift.running()) lift.getRecipeLogic().findAndHandleRecipe();
        var source = up ? lift : MetaMachine.getMachine(orbit, top);
        var pos = source.getBlockPos();
        var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), net.minecraft.core.Direction.UP, pos, false);
        pilot.setShiftKeyDown(true);
        try {
            source.onUse(new com.gregtechceu.gtceu.utils.ExtendedUseOnContext(pilot,
                    net.minecraft.world.InteractionHand.MAIN_HAND, hit));
        } finally {
            pilot.setShiftKeyDown(false);
        }
        if (pilot.level() != (up ? orbit : earth)) throw new IllegalStateException("Elevator interaction " + up +
                " lift=" + lift.getRecipeLogic().getStatus() + " equipped=" + lift.equipped() + " net=" + core.network() +
                " floor=" + earth.getBlockState(foot.relative(lift.getFrontFacing()).below()));
        if (!up) {
            earth.setChunkForced(2, 2, false);
            orbit.setChunkForced(2, 2, false);
        }
    }

    static void maintainLift(ServerLevel earth) {
        if (MetaMachine.getMachine(earth, new BlockPos(40, 240, 40)) instanceof SpaceElevatorMachine lift &&
                lift.isFormed()) lift.getEnergyContainer().changeEnergy(lift.getEnergyContainer().getEnergyCapacity());
    }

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
        var server = earth.getServer();
        var ring = server.getLevel(SpaceBody.SATURN_RING.surface());
        checkSolarRate(ring, false, 14 * Math.max(0, 15 - ring.getSkyDarken() * 15 / 11), owner);
        checkSolarRate(server.getLevel(SpaceBody.SOLAR_SURFACE.surface()), false, 3840, owner);
        checkSolarRate(server.getLevel(SpaceBody.SOLAR_SURFACE.orbit()), true, 8192, owner);
        verifyUpgrades(earth, orbit, owner);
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
        long stored = core.energyContainer.getEnergyStored();
        core.poweredUntil = orbit.getGameTime();
        if (!dock.network().ready() || !connector.network().ready() ||
                core.energyContainer.getEnergyStored() != stored - dock.network().demand())
            throw new IllegalStateException("The first machine that needs the workspace must renew its payment once");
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

    private static void verifyUpgrades(ServerLevel earth, ServerLevel orbit, UUID owner) {
        // Elevator routing scans the entire vertical column, including other test structures.
        var base = new BlockPos(8, 206, 4);
        var core = place(orbit, base, SpaceInfrastructure.LARGE_CORE.get(), owner);
        place(orbit, base.east(), SpaceInfrastructure.ENVIRONMENT.get(), owner);
        var dock = place(orbit, base.west(), SpaceInfrastructure.GLASS_DOCK.get(), owner);
        var deck = place(orbit, base.north(), SpaceInfrastructure.OBSERVATORY.get(), owner);
        var converter = place(orbit, base.south(), SpaceInfrastructure.CONVERTER.get(), owner);
        core.energyContainer.changeEnergy(30000);
        core.supply();
        if (!dock.network().ready() || deck.network().capacity() != 16 || dock.network().conversion())
            throw new IllegalStateException("Large station readiness or unpowered converter");
        converter.energyContainer.changeEnergy(converter.energyContainer.getEnergyCapacity());
        converter.supply();
        if (!dock.network().conversion()) throw new IllegalStateException("Powered conversion module");
        converter.poweredUntil = orbit.getGameTime();
        if (!dock.network().conversion()) throw new IllegalStateException("Renewed conversion payment");
        var job = com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder.ofRaw().duration(101).build();
        if (SpaceWorkspaceCondition.orbital(core, job).duration != 51 || job.duration != 101)
            throw new IllegalStateException("Station conversion modified the source recipe or speed");
        converter.setOwnerUUID(UUID.randomUUID());
        if (SpaceWorkspaceCondition.orbital(core, job).duration != 101)
            throw new IllegalStateException("Foreign energy conversion");

        var lift = (SpaceElevatorMachine) form(earth, base, ElevatorMachines.SUPER.get(), owner);
        var inventory = SatelliteCenterTest.bus(lift, IO.IN).getInventory().storage;
        for (int i = 0; i < 16; i++) {
            if (i == 4 && lift.equipped()) throw new IllegalStateException("Super lift accepted a standard cable");
            inventory.insertItem(i, GTOItems.NANOTUBE_SPOOL.asStack(64), false);
        }
        lift.getEnergyContainer().changeEnergy(lift.getEnergyContainer().getEnergyCapacity());
        lift.getRecipeLogic().findAndHandleRecipe();
        if (!lift.running()) throw new IllegalStateException("Super lift startup");
        var side = lift.getFrontFacing().getClockWise();
        var assembler = (ElevatorModuleMachine) form(earth, base.relative(side, 3), ElevatorMachines.MEGA_ASSEMBLER.get(), owner);
        var miner = (ElevatorModuleMachine) form(earth, base.relative(side, -3), ElevatorMachines.MEGA_RESOURCES.get(), owner);
        if (assembler.parent() != lift || miner.parent() != lift)
            throw new IllegalStateException("Mega module attachment");
        miner.setBatchEnabled(true);
        if (miner.getParallelLimit() != 1 || miner.isBatchEnabled())
            throw new IllegalStateException("Mega module can multiply an ore shipment");
        miner.cycleActiveRecipeType();
        if (miner.getParallelLimit() != (1L << (3 * (lift.moduleTier() - 1))) || !miner.isBatchEnabled())
            throw new IllegalStateException("Mega drilling lost its parallel or batch mode");
        miner.setOwnerUUID(UUID.randomUUID());
        if (miner.parent() != null) throw new IllegalStateException("Foreign mega module attachment");
        miner.invalidateStructure();
        var line = (ElevatorModuleMachine) form(earth, base.relative(side, -3), ElevatorMachines.MEGA_LINE.get(), owner);
        if (line.parent() != lift || line.getParallelLimit() != 1L << (lift.moduleTier() - 1) ||
                line.getParts().stream().noneMatch(part -> com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.DATA_ACCESS
                        .isApplicable(part.getBlockState().getBlock())))
            throw new IllegalStateException("Mega assembly line attachment or data hatch");
        verifyMotor(earth, line, owner);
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
        input.insertItem(1, IntCircuitBehaviour.stack(14), false);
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

    private static void verifyMotor(ServerLevel level, ElevatorModuleMachine line, UUID owner) {
        var motor = ResearchTemplate.templates(level.recipeAccess().recipeMap())
                .filter(r -> ResearchTemplate.exportName(r).equals("electric_motor_luv")).findFirst().orElseThrow();
        var team = TeamResearch.team(owner);
        var field = DataScanningManager.sample(com.gregtechceu.gtceu.common.data.GTItems.FIELD_GENERATOR_IV.asItem());
        TeamResearch.get(level).recordScan(team, field.key(), field.group());
        var template = ResearchTemplate.write(level, team, motor, ResearchTemplate.carrier(ResearchTemplate.node(motor)));
        var data = line.getParts().stream().filter(DataAccessHatchMachine.class::isInstance)
                .map(DataAccessHatchMachine.class::cast).findFirst().orElseThrow();
        var input = SatelliteCenterTest.bus(line, IO.IN).getInventory().storage;
        var output = SatelliteCenterTest.bus(line, IO.OUT).getInventory().storage;
        int i = 0;
        for (var entry : motor.getInputContents(ItemRecipeCapability.CAP)) {
            var stack = SizedIngredientExtensions.getItems(ItemRecipeCapability.CAP.of(entry.content()))[0];
            if (!input.insertItem(i++, stack, false).isEmpty()) throw new IllegalStateException("Motor input " + stack);
        }
        var tanks = line.getParts().stream().filter(FluidHatchPartMachine.class::isInstance)
                .map(FluidHatchPartMachine.class::cast).toList();
        i = 0;
        for (var entry : motor.getInputContents(FluidRecipeCapability.CAP)) {
            var stack = SizedIngredientExtensions.getFluids(FluidRecipeCapability.CAP.of(entry.content()))[0];
            tanks.get(i++).tank.setFluidInTank(0, stack);
        }
        var energy = line.getEnergyContainer();
        energy.changeEnergy(energy.getEnergyCapacity());
        var logic = line.getRecipeLogic();
        logic.findAndHandleRecipe();
        if (logic.isWorking() || input.getStackInSlot(0).isEmpty()) throw new IllegalStateException("Missing template bypass");
        if (template.isEmpty() || !data.importItems.insertItem(0, template, false).isEmpty())
            throw new IllegalStateException("Install LuV motor template");
        logic.findAndHandleRecipe();
        if (!logic.isWorking()) throw new IllegalStateException("Motor start " + line.getMaxVoltage() +
                " data=" + data.isRecipeAvailable(motor) + " lift=" + line.parent().running());
        long spent = 0;
        for (int tick = 0; tick <= motor.duration + 2 && output.getStackInSlot(0).isEmpty(); tick++) {
            energy.changeEnergy(energy.getEnergyCapacity());
            long before = energy.getEnergyStored();
            logic.serverTick();
            spent += before - energy.getEnergyStored();
        }
        var result = output.getStackInSlot(0);
        if (spent <= 0 || !result.is(com.gregtechceu.gtceu.common.data.GTItems.ELECTRIC_MOTOR_LuV.asItem()) ||
                result.getCount() != 1) throw new IllegalStateException("Elevator motor " + result + " EU " + spent);
        GtoceumCore.LOGGER.info("Researched elevator motor passed at {} EU", spent);
    }

    private static void checkSolarRate(ServerLevel level, boolean orbital, int expected, UUID owner) {
        var pos = new BlockPos(8, level.getMaxY() - 7, 8);
        var array = Photovoltaics.Array.ENERGETIC;
        var station = (Photovoltaics.Station) form(level, pos, (orbital ? array.sail : array.station).get(), owner);
        var recipe = station.createCustomRecipe();
        long power = recipe == null ? 0 : recipe.getOutputEUt().getTotalEU();
        if (power != expected) throw new IllegalStateException(level.dimension() + " solar " + power + " expected " + expected);
        if (orbital) {
            var water = com.gregtechceu.gtceu.api.recipe.RecipeHelper.getInputFluids(recipe).getFirst();
            if (!water.is(GTMaterials.DistilledWater.getFluid()) || water.getAmount() != 128)
                throw new IllegalStateException("Solar orbit coolant " + water);
        }
        level.setBlockAndUpdate(pos.above(2), Blocks.STONE.defaultBlockState());
        if (station.createCustomRecipe() != null) throw new IllegalStateException("Covered panels on " + level.dimension());
        GtoceumCore.LOGGER.info("Photovoltaic check {} produced {} EU/t", level.dimension().identifier(), power);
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
        if (net.neoforged.fml.ModList.get().isLoaded("botania")) verifyMana(orbit, sail);
        var station = (Photovoltaics.Station) form(earth, pos.above(10), Photovoltaics.Array.VIBRANT.station.get(), owner);
        if (earth.getSkyDarken() < 11 && station.createCustomRecipe() == null)
            throw new IllegalStateException("No surface generation in daylight");
        earth.setBlockAndUpdate(pos.above(12), Blocks.STONE.defaultBlockState());
        if (station.createCustomRecipe() != null) throw new IllegalStateException("Covered station");
        var wrong = (Photovoltaics.Station) form(earth, pos.above(20), Photovoltaics.Array.PULSATING.sail.get(), owner);
        if (wrong.createCustomRecipe() != null) throw new IllegalStateException("Surface sail");
    }

    private static void verifyMana(ServerLevel orbit, Photovoltaics.Station sail) {
        var logic = sail.getRecipeLogic();
        logic.interruptRecipe();
        var bus = SatelliteCenterTest.bus(sail, IO.IN).getInventory().storage;
        var motif = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                net.minecraft.resources.Identifier.parse("botania:daybloom_motif"));
        bus.insertItem(0, new net.minecraft.world.item.ItemStack(motif, 64), false);
        if (sail.createCustomRecipe() != null) throw new IllegalStateException("Mana mode without pool");
        var pos = sail.getBlockPos().below(2);
        orbit.setBlockAndUpdate(pos, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                net.minecraft.resources.Identifier.parse("botania:mana_pool")).defaultBlockState());
        var pool = (velrondevs.botania.common.block.block_entity.mana.ManaPoolBlockEntity) orbit.getBlockEntity(pos);
        if (pool == null) throw new IllegalStateException("Missing mana pool");
        // Botania initializes capacity on the first server tick after placement.
        velrondevs.botania.common.block.block_entity.mana.ManaPoolBlockEntity.serverTick(
                orbit, pos, orbit.getBlockState(pos), pool);
        logic.findAndHandleRecipe();
        if (logic.isWorking()) throw new IllegalStateException("Dry mana sail");
        SatelliteCenterTest.fill(sail, GTMaterials.DistilledWater.getFluid(8));
        logic.findAndHandleRecipe();
        if (!logic.isWorking()) throw new IllegalStateException("Mana sail failed " + logic.getBestFailureReason());
        long before = sail.getEnergyContainer().getEnergyStored();
        for (int i = 0; i < 20; i++) logic.handleRecipeWorking();
        if (pool.getCurrentMana() != 10240 || sail.getEnergyContainer().getEnergyStored() != before ||
                bus.getStackInSlot(0).getCount() != 64) throw new IllegalStateException("Solar mana " +
                pool.getCurrentMana() + " EU " + before + " -> " + sail.getEnergyContainer().getEnergyStored() +
                " motifs " + bus.getStackInSlot(0));
        logic.onRecipeFinish();
        pool.receiveMana(pool.getMaxMana() - pool.getCurrentMana() - 511);
        if (sail.createCustomRecipe() != null) throw new IllegalStateException("Insufficient mana headroom");
        bus.extractItem(0, 1, false);
        if (sail.createCustomRecipe() == null) throw new IllegalStateException("Partial stack should select EU");
        GtoceumCore.LOGGER.info("Solar mana passed");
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
        var miner = (MineController) form(orbit, pos.above(8), SpaceInfrastructure.STARCORE.get(), owner);
        miner.getRecipeLogic().serverTick();
        if (miner.getRecipeLogic().isWorking()) throw new IllegalStateException("Unassigned network started");
        var moon = orbit.getServer().getLevel(SpaceBody.MOON.surface());
        var surface = (MineController) form(moon, LUNAR_DRILL, SpaceInfrastructure.STARCORE.get(), owner);
        var power = surface.getEnergyContainer();
        power.changeEnergy(power.getEnergyCapacity());
        var drilling = surface.getRecipeLogic();
        long before = power.getEnergyStored();
        var face = LUNAR_DRILL.offset(-4, -5, -4);
        moon.setBlockAndUpdate(face, Blocks.STONE.defaultBlockState());
        MiningFixtures.shaft(drilling, moon, face, 1);
        drilling.serverTick();
        if (!moon.isEmptyBlock(face) || before - power.getEnergyStored() != GTValues.VA[surface.getTier()])
            throw new IllegalStateException("Planetary controller did not cut one real block for one tick of power");
        var bus = surface.getParts().stream().filter(MEOutputBusPartMachine.class::isInstance)
                .map(MEOutputBusPartMachine.class::cast).filter(b -> b.storageIterator().hasNext())
                .findFirst().orElseThrow();
        var cut = bus.storageIterator().next();
        if (!cut.getKey().equals(AEItemKey.of(Items.COBBLESTONE)) || cut.getLongValue() != 1)
            throw new IllegalStateException("Expected the removed stone's actual drop");
        // A test load fills the small cell so a second cut must wait for additional storage.
        var load = new net.minecraft.world.item.ItemStack(Items.COBBLESTONE, 65535);
        if (!bus.getInventory().insertItemInternal(0, load, false).isEmpty())
            throw new IllegalStateException("ME test buffer rejected load");
        power.changeEnergy(-power.getEnergyStored());
        moon.setBlockAndUpdate(face.below(), Blocks.STONE.defaultBlockState());
        MiningFixtures.shaft(drilling, moon, face.below(), 1);
        drilling.serverTick();
        if (!moon.getBlockState(face.below()).is(Blocks.STONE) || !MiningFixtures.waiting(drilling, moon, "storage"))
            throw new IllegalStateException("Expected full storage to block the next cut before power draw");
        pos = pos.above(8);
        for (var machine : java.util.List.of(SpaceInfrastructure.SMELTER, SpaceInfrastructure.FORGE,
                SpaceInfrastructure.NANO, SpaceInfrastructure.DRONES, SpaceInfrastructure.BIO, SpaceInfrastructure.PRINTER)) {
            pos = pos.above(7);
            var host = form(orbit, pos, machine.get(), owner);
            if (machine == SpaceInfrastructure.NANO) verifyShield(orbit, (OrbitalMachine) host);
            if (machine == SpaceInfrastructure.BIO) {
                var front = host.getFrontFacing();
                place(orbit, pos.relative(front), SpaceInfrastructure.DOCK.get(), owner);
                var station = place(orbit, pos.relative(front, 2), SpaceInfrastructure.CORE.get(), owner);
                place(orbit, pos.relative(front, 3), SpaceInfrastructure.ENVIRONMENT.get(), owner);
                station.energyContainer.changeEnergy(30000);
                station.supply();
                OrbitalResearchTest.biology(orbit, (OrbitalMachine) host, owner);
            }
        }
    }

    private static void verifyShield(ServerLevel level, OrbitalMachine host) {
        var shell = host.getDefaultPatternState().getCache().long2ObjectEntrySet().stream()
                .filter(entry -> entry.getValue().getBlockState().is(
                        dev.gtoceum.core.common.data.GTOBlocks.SPACE_STATION_CONTROL_CASING.get()))
                .map(entry -> BlockPos.of(entry.getLongKey())).limit(3).toList();
        host.invalidateStructure();
        level.setBlockAndUpdate(shell.get(0), dev.gtoceum.core.common.data.GTOMachines.SPACE_SHIELD_HATCH
                .get().getBlock().defaultBlockState());
        level.setBlockAndUpdate(shell.get(1), dev.gtoceum.core.common.data.GTOMachines.VACUUM_INTERFACE
                .get().getBlock().defaultBlockState());
        host.checkAndFormStructure();
        if (!host.isFormed() || StationNode.workspace(host))
            throw new IllegalStateException("A shield alone cannot support an orbital workspace");
        host.invalidateStructure();
        level.setBlockAndUpdate(shell.get(2), dev.gtoceum.core.common.data.GTOMachines.LASER_INPUT_HATCH_16384[GTValues.IV]
                .get().getBlock().defaultBlockState());
        host.checkAndFormStructure();
        if (!host.isFormed() || !StationNode.workspace(host) || StationNode.workspace(host, true))
            throw new IllegalStateException("Laser shield should provide workspace without station conversion");
    }

    /** Connect the loaded output bus only after checking its offline buffer. */
    static Runnable connectDrive(ServerLevel moon) {
        moon.setChunkForced(0, 0, true);
        var surface = (MineController) MetaMachine.getMachine(moon, LUNAR_DRILL);
        var bus = surface.getParts().stream().filter(MEOutputBusPartMachine.class::isInstance)
                .map(MEOutputBusPartMachine.class::cast).filter(b -> b.storageIterator().hasNext()).findFirst().orElseThrow();
        var side = java.util.Arrays.stream(net.minecraft.core.Direction.values()).filter(dir ->
                moon.isEmptyBlock(bus.getBlockPos().relative(dir)) && moon.isEmptyBlock(bus.getBlockPos().relative(dir, 2)))
                .findFirst().orElseThrow();
        bus.setFrontFacing(side);
        var pos = bus.getBlockPos().relative(side);
        moon.setBlockAndUpdate(pos.relative(side), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        moon.setBlockAndUpdate(pos, AEBlocks.DRIVE.block().defaultBlockState());
        var drive = (DriveBlockEntity) moon.getBlockEntity(pos);
        drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        var power = surface.getEnergyContainer();
        long cost = GTValues.VA[surface.getTier()];
        power.changeEnergy(cost);
        return () -> {
            if (!bus.isOnline() || !bus.storageIterator().hasNext() || power.getEnergyStored() != cost ||
                    surface.getRecipeLogic().isWorking() || !moon.getBlockState(LUNAR_DRILL.offset(-4, -6, -4)).is(Blocks.STONE))
                throw new IllegalStateException("Planetary network ignored full storage or lost grid power");
            var storage = drive.getMainNode().getGrid().getStorageService().getInventory();
            var queued = new java.util.HashMap<AEItemKey, Long>();
            bus.storageIterator().forEachRemaining(e -> queued.put((AEItemKey) e.getKey(), e.getLongValue()));
            var key = AEItemKey.of(Items.COBBLESTONE);
            long stored = storage.extract(key, Long.MAX_VALUE, Actionable.SIMULATE, IActionSource.empty());
            if (stored <= 0 || stored + queued.getOrDefault(key, 0L) != 65536)
                throw new IllegalStateException("Partial transfer did not conserve the load");
            drive.getInternalInventory().setItemDirect(1, AEItems.ITEM_CELL_256K.stack());
            drive.getInternalInventory().setItemDirect(2, AEItems.ITEM_CELL_256K.stack());
        };
    }

    static void verifyRecovery(ServerLevel moon) {
        var surface = (MineController) MetaMachine.getMachine(moon, LUNAR_DRILL);
        var bus = surface.getParts().stream().filter(MEOutputBusPartMachine.class::isInstance)
                .map(MEOutputBusPartMachine.class::cast).findFirst().orElseThrow();
        var storage = bus.getMainNode().getGrid().getStorageService().getInventory();
        long stored = storage.extract(AEItemKey.of(Items.COBBLESTONE), Long.MAX_VALUE,
                Actionable.SIMULATE, IActionSource.empty());
        if (stored != 65537 || !moon.isEmptyBlock(LUNAR_DRILL.offset(-4, -6, -4)) ||
                bus.storageIterator().hasNext() || surface.getEnergyContainer().getEnergyStored() != 0)
            throw new IllegalStateException("Planetary network must finish its last real block exactly once, stored " + stored);
        GtoceumCore.LOGGER.info("Planetary mine resumed after ME backpressure and depleted the test face");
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
        var full = data.state(earth);
        for (int cycle = 0; cycle < 10; cycle++) {
            var worn = full;
            for (int tick = 0; tick < 61; tick++) worn = worn.wear(0);
            data.update(earth, worn);
            if (!silo.beforeWorking(launch) || !worn.launch(1).equals(full) || worn.power() >= full.power())
                throw new IllegalStateException("Cannot service a full sphere at cycle " + cycle);
            data.update(earth, worn.launch(1));
        }
    }
}
