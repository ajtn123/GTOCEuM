// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.common.cover.HeatDetectorCover;
import dev.gtoceum.core.common.cover.HeatInterfaceCover;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.item.CoverInspectorBehavior;
import dev.gtoceum.core.common.machine.ThermalMachine;
import dev.gtoceum.core.common.machine.multiblock.generator.AirIntake;
import dev.gtoceum.core.common.recipe.condition.HeatCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

import java.util.UUID;
import java.util.function.Consumer;

final class UtilityCoverTest {
    private UtilityCoverTest() {}

    private static MetaMachine place(GameTestHelper h, BlockPos at, Block block) {
        h.setBlock(at, block);
        var host = MetaMachine.getMachine(h.getLevel(), h.absolutePos(at));
        host.setFrontFacing(Direction.NORTH);
        return host;
    }

    private static void attach(GameTestHelper h, MetaMachine host, Direction face, ItemStack stack) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        var definition = GTRegistries.COVERS.getValue(id);
        h.assertTrue(host.getCoverContainer().placeCoverOnSide(face, stack, definition, null), "Attach " + id);
    }

    static void check(GameTestHelper h) {
        var p = new BlockPos(3, 3, 4);
        var heater = (ThermalMachine) place(h, p, GTOMachines.ELECTRIC_HEATER.get().getBlock());
        h.setBlock(p.east(), GTOBlocks.NORMAL_HEAT_PIPE.get());
        var host = (SimpleTieredMachine) place(h, p.east(2), GTMachines.ASSEMBLER[GTValues.LV].get().getBlock());
        var covers = host.getCoverContainer();
        attach(h, host, Direction.WEST, GTOItems.HEAT_INTERFACE.asStack());
        attach(h, host, Direction.UP, GTOItems.HEAT_DETECTOR_COVER.asStack());
        var port = HeatInterfaceCover.find(host);
        var detector = (HeatDetectorCover) covers.getCoverAtSide(Direction.UP);
        var job = GTRecipeBuilder.ofRaw().duration(10).EUt(8).build();
        var hot = new HeatCondition(false, 296);
        h.assertTrue(port != null && !hot.check(job, host.getRecipeLogic()), "Cold contact supplied recipe heat");
        h.assertTrue(!covers.placeCoverOnSide(Direction.SOUTH, GTOItems.HEAT_INTERFACE.asStack(),
                port.coverDefinition, null), "Only one thermal interface");
        var from = (FluidHatchPartMachine) place(h, p.south(3), GTMachines.FLUID_EXPORT_HATCH[GTValues.LV].get().getBlock());
        var to = (FluidHatchPartMachine) place(h, p.south(3).east(), GTMachines.FLUID_IMPORT_HATCH[GTValues.LV].get().getBlock());
        from.tank.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
        attach(h, from, Direction.EAST, GTOItems.STEAM_PUMP.asStack());
        var ventPos = p.south(3).east(4);
        var vent = (FluidHatchPartMachine) place(h, ventPos, GTMachines.FLUID_IMPORT_HATCH[GTValues.LV].get().getBlock());
        h.setBlock(ventPos.above(), Blocks.STONE);
        attach(h, vent, Direction.UP, GTOItems.AIR_VENT.asStack());
        h.onEachTick(() -> heater.energyContainer.changeEnergy(128));
        h.runAfterDelay(25, () -> {
            h.assertTrue(vent.tank.getFluidInTank(0).isEmpty(), "Blocked air vent collected gas");
            h.setBlock(ventPos.above(), Blocks.AIR);
            h.assertTrue(to.tank.getFluidInTank(0).isEmpty() && from.tank.getFluidInTank(0).getAmount() == 1000,
                    "Steam pump moved water");
            from.tank.setFluidInTank(0, GTMaterials.Steam.getFluid(1000));
            harvest(h, p.east(6));
        });
        h.runAfterDelay(65, () -> {
            var gas = vent.tank.getFluidInTank(0);
            h.assertTrue(gas.is(AirIntake.air(h.getLevel())) && gas.getAmount() == 400, "Two vent cycles, got " + gas);
            h.assertTrue(vent.getCoverContainer().removeCover(false, Direction.UP, null), "Remove the vent");
            var result = to.tank.getFluidInTank(0);
            h.assertTrue(from.tank.getFluidInTank(0).isEmpty() && result.is(GTMaterials.Steam.getFluid())
                    && result.getAmount() == 1000, "Pump must deliver exactly one steam bucket, got " + result);
            h.assertTrue(hot.check(job, host.getRecipeLogic()) && port.temperature() > 293 &&
                    detector.getRedstoneSignalOutput() > 0, "Heat contact and signal at " + port.temperature() + " K");
            var lines = CoverInspectorBehavior.inspect(covers);
            h.assertTrue(lines.size() == 2 && lines.stream().anyMatch(s -> s.getString().contains(" K)")),
                    "Show both covers and the contact temperature");
            detector.setInverted(true);
        });
        h.runAfterDelay(69, () -> {
            h.assertTrue(detector.getRedstoneSignalOutput() == 15 - port.signal(), "Inverted heat signal");
            detector.setWorkingEnabled(false);
        });
        h.runAfterDelay(73, () -> {
            h.assertTrue(detector.getRedstoneSignalOutput() == 0, "Disabled detector must not emit");
        });
        h.runAfterDelay(90, () -> {
            h.assertTrue(vent.tank.getFluidInTank(0).getAmount() == 400, "Removed vent still collects gas");
            h.succeed();
        });
    }

    private static void harvest(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos.below(), Blocks.DIRT);
        h.setBlock(pos, Blocks.SHORT_GRASS);
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "FieldTester"));
        var tool = GTOItems.GRASS_HARVESTER.asStack();
        var hand = InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, tool);
        var abs = h.absolutePos(pos);
        var use = new UseOnContext(player, hand, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
        Consumer<BreakBlockEvent> veto = event -> {
            if (event.getPos().equals(abs)) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(veto);
        try {
            h.assertTrue(tool.getItem().useOn(use) == InteractionResult.FAIL && tool.getDamageValue() == 0 &&
                    h.getBlockState(pos).is(Blocks.SHORT_GRASS), "Cancelled harvest touched the plant or tool");
        } finally {
            NeoForge.EVENT_BUS.unregister(veto);
        }
        h.assertTrue(tool.getItem().useOn(use) == InteractionResult.SUCCESS && tool.getDamageValue() == 1 &&
                tool.getMaxDamage() == 128 && h.getBlockState(pos).isAir(), "Harvest should spend one durability");
    }
}
