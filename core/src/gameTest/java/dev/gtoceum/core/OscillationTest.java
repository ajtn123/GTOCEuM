// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import com.mojang.authlib.GameProfile;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.machines.GeneratorMultiblock;
import dev.gtoceum.core.common.machine.multiblock.generator.BioOscillationElectricStimulator;
import dev.gtoceum.core.common.machine.multiblock.generator.BioOscillationGenerator;
import dev.gtoceum.core.common.machine.multiblock.part.ConnectingRodHatch;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;

final class OscillationTest {
    static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var inventory = level.getServer().getRecipeManager();
        var cap = com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability.CAP;
        for (String id : new String[] {"biochemical_extraction/tier_0_heart", "biochemical_extraction/tier_0_heart1",
                "incubator/bio_cardiomyocyte_cluster", "compressor/magmatter_block", "assembly_line/bio_oscillation_generator"}) {
            var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, GtoceumCore.id(id));
            var recipe = (com.gregtechceu.gtceu.api.recipe.GTRecipe) inventory.byKey(key).orElseThrow(() -> new AssertionError(id)).value();
            if (id.startsWith("biochemical_extraction")) {
                helper.assertTrue(RecipeHelper.getOutputItems(recipe).getFirst().is(GTOItems.TIER_0_HEART.asItem())
                        && recipe.getInputContents(cap).getFirst().chance() == 0, "Reusable spawn egg for " + id);
            } else if (id.startsWith("incubator")) {
                helper.assertTrue(RecipeHelper.getInputItems(recipe).stream().anyMatch(stack ->
                                stack.is(GTOItems.TIER_0_HEART.asItem()) && stack.getCount() == 1024)
                        && recipe.getOutputContents(cap).getFirst().chance() == 300, "Original first cluster cost and chance");
            } else if (id.startsWith("compressor")) {
                helper.assertTrue(RecipeHelper.getInputItems(recipe).getFirst().getCount() == 9, "Nine ingots per block");
            }
        }
        var machine = (BioOscillationGenerator) MachinePortTest.form(helper,
                GeneratorMultiblock.BIO_OSCILLATION_GENERATOR.get(), new BlockPos(30, 6, 27));
        helper.assertTrue(machine.isFormed(), "Generator structure " + machine.getDefaultPatternState().getErrors());
        var right = RelativeDirection.RIGHT.getRelativeFacing(machine.getFrontFacing(), machine.getUpwardsFacing());
        var port = machine.getBlockPos().relative(machine.getFrontFacing(), -5).relative(right, -8).above(11);
        var definition = GeneratorMultiblock.BIO_OSCILLATION_ELECTRIC_STIMULATOR.get();
        machine.invalidateStructure();
        level.setBlockAndUpdate(port, definition.getBlock().defaultBlockState());
        var module = (BioOscillationElectricStimulator) com.gregtechceu.gtceu.api.machine.MetaMachine.getMachine(level, port);
        module.setFrontFacing(right);
        MachinePortTest.formPlaced(level, definition, port, false);
        machine.checkAndFormStructure();
        helper.assertTrue(module.isFormed() && machine.isFormed(), "Mounted boost structure " +
                module.getDefaultPatternState().getErrors() + " / " + machine.getDefaultPatternState().getErrors());
        helper.runAfterDelay(10, () -> run(helper, machine, module));
    }

    private static void run(GameTestHelper h, BioOscillationGenerator machine, BioOscillationElectricStimulator module) {
        var parts = machine.getParts();
        var hatch = parts.stream().filter(ConnectingRodHatch.class::isInstance).map(ConnectingRodHatch.class::cast)
                .findFirst().orElseThrow();
        var bus = parts.stream().filter(ItemBusPartMachine.class::isInstance).map(ItemBusPartMachine.class::cast)
                .filter(b -> b.getInventory().getHandlerIO() == IO.IN).findFirst().orElseThrow().getInventory().storage;
        var tanks = parts.stream().filter(FluidHatchPartMachine.class::isInstance).map(FluidHatchPartMachine.class::cast).toList();
        var feed = tanks.stream().filter(p -> p.tank.getHandlerIO() == IO.IN).findFirst().orElseThrow().tank;
        var waste = tanks.stream().filter(p -> p.tank.getHandlerIO() == IO.OUT).findFirst().orElseThrow().tank;
        var rod = ChemicalHelper.get(GTOTagPrefix.CONNECTING_ROD, GTMaterials.SamariumMagnetic);
        var top = ChemicalHelper.get(GTOTagPrefix.CONNECTING_ROD, GTOMaterials.Magmatter);
        h.assertTrue(rod.getMaxDamage() == 1350 && top.getMaxDamage() == 86400 &&
                BioOscillationGenerator.power(5, 4, 64, 1000, 3, 1) == 480000000, "Rod grades, wear and control multiplier");
        feed.setFluidInTank(0, GTOMaterials.BiomediumRaw.getFluid(1000));
        bus.setStackInSlot(0, GTOItems.BIO_CARDIOMYOCYTE_CLUSTER.asStack(2));
        h.assertTrue(machine.createCustomRecipe() == null && bus.getStackInSlot(0).getCount() == 2, "No intake without rod");
        hatch.getInventory().setStackInSlot(0, rod);
        var quote = machine.createCustomRecipe();
        h.assertTrue(quote != null && quote.getOutputEUt().getTotalEU() == 16000 && machine.fuelTier() == 0 &&
                feed.getFluidInTank(0).getAmount() == 1000, "Quote without consuming a fuel or fluid input");
        var logic = machine.getRecipeLogic();
        var power = machine.getEnergyContainer();
        long before = power.getEnergyStored();
        logic.findAndHandleRecipe();
        h.assertTrue(logic.isWorking() && bus.getStackInSlot(0).isEmpty() && feed.getFluidInTank(0).isEmpty()
                && hatch.getInventory().getStackInSlot(0).getDamageValue() == 1, "One paid batch " + logic.getBestFailureReason());
        for (int i = 0; i < 20; i++) logic.serverTick();
        h.assertTrue(power.getEnergyStored() == before + 320000 && machine.remaining() == 999 && machine.points() > 0,
                "Real dynamo output and stored fuel " + (power.getEnergyStored() - before) + " / " + machine.remaining());
        for (int cycle = 1; cycle < 28; cycle++) {
            if (!logic.isWorking()) logic.findAndHandleRecipe();
            for (int tick = 0; tick < 20; tick++) logic.serverTick();
        }
        module.setIntensity(100);
        var boost = module.createCustomRecipe();
        h.assertTrue(boost != null && boost.duration == 240 && boost.getInputEUt().getTotalEU() == 4194,
                "Paid module plan at 10 percent, points " + machine.points());
        var work = module.getRecipeLogic();
        module.getEnergyContainer().changeEnergy(2000000);
        work.findAndHandleRecipe();
        h.assertTrue(work.isWorking(), "Module starts with its own energy " + work.getBestFailureReason());
        for (int i = 0; i < 240; i++) work.serverTick();
        h.assertTrue(machine.boostTicks() == 120 && machine.createCustomRecipe().getOutputEUt().getTotalEU() == 24000,
                "Boost " + machine.boostTicks() + " ticks, points " + machine.points() + " rate " +
                        machine.createCustomRecipe().getOutputEUt().getTotalEU() + " work " + work.getProgress() + "/" +
                        work.getMaxProgress() + " state " + work.getStatus() + " " + work.getBestFailureReason());
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "Meter"));
        player.setShiftKeyDown(true);
        var pos = machine.getBlockPos();
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
        for (int i = 0; i < 10; i++) machine.onUse(new ExtendedUseOnContext(player, InteractionHand.MAIN_HAND, hit));
        waste.setFluidInTank(0, GTMaterials.Water.getFluid(1000));
        var drain = machine.createCustomRecipe();
        h.assertTrue(drain != null && !RecipeHelper.matchContents(machine, drain).isSuccess() && machine.remaining() > 0,
                "Blocked waste stays in the generator");
        waste.setFluidInTank(0, FluidStack.EMPTY);
        logic.findAndHandleRecipe();
        logic.serverTick();
        h.assertTrue(waste.getFluidInTank(0).is(GTMaterials.Biomass.getFluid()) && waste.getFluidInTank(0).getAmount() == 1000
                && machine.remaining() == 0, "Spent fluid leaves only once");
        h.succeed();
    }
}
