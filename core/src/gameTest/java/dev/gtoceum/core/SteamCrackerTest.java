// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import brachy.modularui.value.sync.GenericSyncValue;
import brachy.modularui.value.sync.ModularSyncManager;
import brachy.modularui.value.sync.PanelSyncManager;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.SteamHatchPartMachine;
import com.gregtechceu.gtceu.common.mui.GTMultiblockTextUtil;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.common.data.GTOMachines;
import dev.gtoceum.core.common.machine.multiblock.part.HeatHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.LargeSteamHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.SteamFluidHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.steam.LargeSteamCracker;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/** Exercise GT8's actual next-recipe and cached-recipe paths with a continuous supply of naphtha. */
final class SteamCrackerTest {
    static void check(GameTestHelper helper, LargeSteamCracker cracker) {
        var power = cracker.getParts().stream().filter(part ->
                PartAbility.STEAM.isApplicable(part.getDefinition().getBlock())).findFirst().orElseThrow();
        if (!(power instanceof SteamHatchPartMachine)) {
            helper.getLevel().setBlockAndUpdate(power.getBlockPos(), GTMachines.STEAM_HATCH.get().getBlock().defaultBlockState());
            cracker.checkAndFormStructure();
        }
        helper.assertTrue(cracker.isFormed(), "Steam cracker must accept a standard steam hatch");
        var steam = cracker.getParts().stream().filter(SteamHatchPartMachine.class::isInstance)
                .map(SteamHatchPartMachine.class::cast).findFirst().orElseThrow().tank;
        var bath = bath(cracker);
        var ports = cracker.getParts().stream().filter(SteamFluidHatchPartMachine.class::isInstance)
                .map(SteamFluidHatchPartMachine.class::cast).map(hatch -> hatch.tank).toList();
        var feed = ports.stream().filter(tank -> tank.getHandlerIO() == IO.IN).findFirst().orElseThrow();
        var outlets = ports.stream().filter(tank -> tank.getHandlerIO() == IO.OUT).toList();
        helper.assertTrue(outlets.size() == 2, "The preview needs separate light and severe steam cracker outlets");

        var logic = cracker.getRecipeLogic();
        steam.setFluidInTank(0, GTMaterials.Steam.getFluid(24000));
        feed.setFluidInTank(0, GTMaterials.Naphtha.getFluid(1000));
        bath.tank.setFluidInTank(0, GTMaterials.Glowstone.getFluid(999));
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isIdle() && feed.getFluidInTank(0).getAmount() == 1000 &&
                        Component.translatable("gtoceum_core.heat.cracker", "450").equals(logic.getBestFailureReason()),
                "A partial bath must report its volume and temperature limits, got " + logic.getBestFailureReason());
        bath.tank.setFluidInTank(0, GTMaterials.Glowstone.getFluid(1000));
        helper.assertTrue(bath.temperature() == 500 && cracker.getMaxParallels() == 1, "500 K runs one charge");
        logic.findAndHandleRecipe();
        var naphtha = logic.getLastOriginRecipe();
        helper.assertTrue(naphtha != null, "The first naphtha charge needs a registered source");
        var panel = new PanelSyncManager(new ModularSyncManager(false), true);
        GTMultiblockTextUtil.addOutputLines(cracker, panel);
        var display = panel.findSyncHandler("GTRecipe", GenericSyncValue.class);
        for (int completed = 0; completed <= 41; completed++) {
            helper.assertTrue(logic.isWorking() && logic.getMaxProgress() == 200 && logic.getProgress() == 0 &&
                    feed.getFluidInTank(0).isEmpty(), "Expected uninterrupted 200 tick batch " + (completed + 1) +
                    " after " + completed + " completions, got " + logic.getStatus() + " " + logic.getBestFailureReason());
            helper.assertTrue(display.updateCacheFromSource(completed == 0) == (completed <= 40) &&
                    !display.updateCacheFromSource(false),
                    "The open panel must refresh once per changed yield and stay quiet at 950 mB, batch " + (completed + 1));
            // Stage the next charge before the current one finishes. Only GT8 may start it.
            if (completed < 41) feed.setFluidInTank(0, GTMaterials.Naphtha.getFluid(1000));
            steam.setFluidInTank(0, GTMaterials.Steam.getFluid(24000));
            for (int tick = 0; tick < 200; tick++) logic.serverTick();
            helper.assertTrue(steam.getFluidInTank(0).getAmount() == 12000, "A 30 EU/t batch costs 12,000 mB steam");
            int total = Math.min(950, 400 + 10 * (55 * completed / 40));
            checkSplit(helper, outlets, total / 15, total - total / 15);
        }
        helper.assertTrue(logic.isIdle(), "Running out of naphtha must stop warmup");

        // A hot cached recipe must not bypass the cold quote, even if the input and bath are unchanged.
        feed.setFluidInTank(0, GTMaterials.Naphtha.getFluid(1000));
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isWorking() && feed.getFluidInTank(0).isEmpty() && display.updateCacheFromSource(false),
                "Admit and display one cold restart charge");
        outlets.getFirst().setFluidInTank(0, GTMaterials.Water.getFluid(1));
        for (int tick = 0; tick < 201; tick++) logic.serverTick();
        helper.assertTrue(logic.isWaiting() && logic.getProgress() == 200 && steam.getFluidInTank(0).isEmpty() &&
                outlets.getLast().getFluidInTank(0).isEmpty(),
                "One blocked grade must hold both products without another steam charge");
        restore(helper, logic);
        bath.tank.setFluidInTank(0, FluidStack.EMPTY);
        logic.serverTick();
        helper.assertTrue(logic.isWaiting() && logic.getProgress() == 200 && outlets.getLast().getFluidInTank(0).isEmpty(),
                "An outlet blocked across a save must still hold both grades");
        outlets.getFirst().setFluidInTank(0, FluidStack.EMPTY);
        logic.serverTick();
        // A fully paid batch only needs outlet space, even if the bath has since been drained.
        checkSplit(helper, outlets, 26, 374);

        bath.tank.setFluidInTank(0, GTMaterials.Zinc.getFluid(1000));
        steam.setFluidInTank(0, GTMaterials.Steam.getFluid(24000));
        feed.setFluidInTank(0, GTMaterials.Naphtha.getFluid(3000));
        // Even a single charge needs two outlets at this temperature. Reject it before paying.
        outlets.getFirst().setFluidInTank(0, GTMaterials.Water.getFluid(1));
        var full = FormattingUtil.labeled("gtceu.recipe_logic.insufficient_out", FluidRecipeCapability.CAP.getName());
        var blocked = cracker.getDefinition().getRecipeModifier().getModifier(cracker, naphtha);
        helper.assertTrue(blocked.apply(naphtha) == null && full.equals(blocked.getFailReason()),
                "The modifier must explain the blocked grade to its caller, got " + blocked.getFailReason());
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isIdle() && feed.getFluidInTank(0).getAmount() == 3000 &&
                        steam.getFluidInTank(0).getAmount() == 24000 && full.equals(logic.getBestFailureReason()),
                "A blocked outlet must identify the missing fluid capacity before payment, got " + logic.getBestFailureReason());
        outlets.getFirst().setFluidInTank(0, FluidStack.EMPTY);
        logic.findAndHandleRecipe();
        helper.assertTrue(bath.temperature() == 693 && cracker.getMaxParallels() == 2 && logic.isWorking() &&
                logic.getLastRecipe().parallels == 2 && feed.getFluidInTank(0).getAmount() == 1000,
                "The hotter contact must admit exactly two of the three charges");
        for (int tick = 0; tick < 20; tick++) logic.serverTick();
        bath.tank.setFluidInTank(0, GTMaterials.Zinc.getFluid(999));
        for (int tick = 0; tick < 3; tick++) logic.serverTick();
        helper.assertTrue(logic.isWaiting() && logic.getProgress() == 20 && steam.getFluidInTank(0).getAmount() == 21600,
                "A partial bath must pause both charges without spending steam or losing progress");
        var position = bath.getBlockPos();
        var original = helper.getLevel().getBlockState(position);
        cracker.invalidateStructure();
        helper.getLevel().setBlockAndUpdate(position, Blocks.AIR.defaultBlockState());
        helper.assertTrue(!cracker.isFormed() && logic.isWaiting() && logic.getProgress() == 20,
                "Removing the thermal contact must retain both paid charges");
        restore(helper, logic);
        helper.getLevel().setBlockAndUpdate(position, original);
        cracker.checkAndFormStructure();
        helper.assertTrue(cracker.isFormed(), "Restore the contact after loading with an open shell");
        bath = bath(cracker);
        bath.tank.setFluidInTank(0, GTMaterials.Glowstone.getFluid(1000));
        logic.serverTick();
        helper.assertTrue(logic.isWaiting() && logic.getProgress() == 20 && logic.getMaxProgress() == 200 &&
                steam.getFluidInTank(0).getAmount() == 21600 && feed.getFluidInTank(0).getAmount() == 1000 &&
                outlets.stream().allMatch(tank -> tank.getFluidInTank(0).isEmpty()),
                "500 K could start a new charge but cannot sustain the saved 693 K split");
        bath.tank.setFluidInTank(0, GTMaterials.Aluminium.getFluid(1000));
        for (int tick = 20; tick < 200; tick++) logic.serverTick();
        helper.assertTrue(logic.isIdle() && steam.getFluidInTank(0).isEmpty() && feed.getFluidInTank(0).getAmount() == 1000,
                "A hotter refill must finish the original two charges for exactly 24,000 mB of steam");
        checkSplit(helper, outlets, 258, 542);

        // Above 1,200 K both parallel capacity and the severe fraction are saturated.
        if (bath.maxTemperature() < 1200) {
            cracker.invalidateStructure();
            helper.getLevel().setBlockAndUpdate(bath.getBlockPos(), GTOMachines.ADVANCED_HEAT_HATCH.getBlock().defaultBlockState());
            cracker.checkAndFormStructure();
            helper.assertTrue(cracker.isFormed(), "Steam cracker must accept an advanced heat hatch");
            bath = bath(cracker);
        }
        steam.setFluidInTank(0, GTMaterials.Steam.getFluid(12000));
        bath.tank.setFluidInTank(0, GTMaterials.Iron.getFluid(1000));
        logic.findAndHandleRecipe();
        helper.assertTrue(logic.isWorking() && feed.getFluidInTank(0).isEmpty() && bath.temperature() == 1811,
                "Use the last charge with a bath hotter than the curve maximum");
        bath.tank.setFluidInTank(0, GTMaterials.Gold.getFluid(1000));
        for (int tick = 0; tick < 200; tick++) logic.serverTick();
        var products = outlets.stream().map(tank -> tank.getFluidInTank(0)).filter(fluid -> !fluid.isEmpty()).toList();
        helper.assertTrue(logic.isIdle() && steam.getFluidInTank(0).isEmpty() && bath.temperature() == 1337 &&
                products.size() == 1 && products.getFirst().is(GTMaterials.SeverelySteamCrackedNaphtha.getFluid()) &&
                products.getFirst().getAmount() == 400,
                "Cooling to another saturated bath must still deliver exactly one all-severe batch");
        for (var tank : outlets) tank.setFluidInTank(0, FluidStack.EMPTY);
        bath.tank.setFluidInTank(0, GTMaterials.Glowstone.getFluid(1000));
        repairSteam(helper, cracker, power.getBlockPos(), feed, outlets);
    }

    private static void repairSteam(GameTestHelper helper, LargeSteamCracker cracker, BlockPos at,
                                    NotifiableFluidTank feed, List<NotifiableFluidTank> outlets) {
        var logic = cracker.getRecipeLogic();
        var large = GTOMachines.LARGE_STEAM_HATCH.getBlock().defaultBlockState();
        cracker.invalidateStructure();
        helper.getLevel().setBlockAndUpdate(at, large);
        cracker.checkAndFormStructure();
        cracker.setOverclocks(1);
        var steam = largeSteam(cracker);
        steam.setFluidInTank(0, GTMaterials.Steam.getFluid(2400));
        feed.setFluidInTank(0, GTMaterials.Naphtha.getFluid(1000));
        logic.findAndHandleRecipe();
        for (int tick = 0; tick < 10; tick++) logic.serverTick();
        helper.assertTrue(logic.isWorking() && logic.getProgress() == 10 && logic.getMaxProgress() == 100 &&
                        feed.getFluidInTank(0).isEmpty() && steam.getFluidInTank(0).isEmpty(),
                "Start a 120 EU/t overclock on the large hatch");
        cracker.invalidateStructure();
        helper.getLevel().setBlockAndUpdate(at, GTMachines.STEAM_HATCH.get().getBlock().defaultBlockState());
        cracker.checkAndFormStructure();
        var weak = cracker.getParts().stream().filter(SteamHatchPartMachine.class::isInstance)
                .map(SteamHatchPartMachine.class::cast).findFirst().orElseThrow().tank;
        weak.setFluidInTank(0, GTMaterials.Steam.getFluid(24000));
        logic.serverTick();
        restore(helper, logic);
        logic.serverTick();
        helper.assertTrue(logic.isWaiting() && logic.getProgress() == 10 && weak.getFluidInTank(0).getAmount() == 24000,
                "A standard hatch cannot finish a saved overclock even with enough steam");
        cracker.invalidateStructure();
        helper.getLevel().setBlockAndUpdate(at, large);
        cracker.checkAndFormStructure();
        cracker.setOverclocks(0);
        steam = largeSteam(cracker);
        steam.setFluidInTank(0, GTMaterials.Steam.getFluid(21600));
        for (int tick = 10; tick < 100; tick++) logic.serverTick();
        helper.assertTrue(logic.isIdle() && steam.getFluidInTank(0).isEmpty(),
                "Restoring capacity finishes the paid overclock even with zero overclocks requested next");
        checkSplit(helper, outlets, 26, 374);
    }

    private static NotifiableFluidTank largeSteam(LargeSteamCracker cracker) {
        return cracker.getParts().stream().filter(LargeSteamHatchPartMachine.class::isInstance)
                .map(LargeSteamHatchPartMachine.class::cast).findFirst().orElseThrow().tank;
    }

    private static HeatHatchPartMachine bath(LargeSteamCracker cracker) {
        return cracker.getParts().stream().filter(HeatHatchPartMachine.class::isInstance)
                .map(HeatHatchPartMachine.class::cast).findFirst().orElseThrow();
    }

    private static void restore(GameTestHelper helper, RecipeLogic logic) {
        var paid = logic.getLastRecipe();
        var registry = helper.getLevel().registryAccess();
        var saved = logic.getSyncDataHolder().serializeNBT(registry);
        logic.resetRecipeLogic();
        logic.getSyncDataHolder().deserializeNBT(registry, saved);
        helper.assertTrue(logic.isWaiting() && logic.getLastRecipe() != null && logic.getLastRecipe() != paid,
                "Restore the paid batch from its stored recipe");
    }

    private static void checkSplit(GameTestHelper helper, List<NotifiableFluidTank> outlets, int severe, int light) {
        var products = outlets.stream().map(tank -> tank.getFluidInTank(0)).toList();
        helper.assertTrue(products.stream().anyMatch(fluid -> fluid.is(GTMaterials.SeverelySteamCrackedNaphtha.getFluid()) &&
                        fluid.getAmount() == severe) &&
                products.stream().anyMatch(fluid -> fluid.is(GTMaterials.LightlySteamCrackedNaphtha.getFluid()) &&
                        fluid.getAmount() == light),
                "Expected " + severe + " severe and " + light + " light mB, got " + products);
        for (var tank : outlets) tank.setFluidInTank(0, FluidStack.EMPTY);
    }
}
