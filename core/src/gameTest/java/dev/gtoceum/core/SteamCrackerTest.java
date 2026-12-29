// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import brachy.modularui.value.sync.GenericSyncValue;
import brachy.modularui.value.sync.ModularSyncManager;
import brachy.modularui.value.sync.PanelSyncManager;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.SteamHatchPartMachine;
import com.gregtechceu.gtceu.common.mui.GTMultiblockTextUtil;
import dev.gtoceum.core.common.machine.multiblock.part.HeatHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.SteamFluidHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.steam.LargeSteamCracker;
import net.minecraft.gametest.framework.GameTestHelper;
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
        var bath = cracker.getParts().stream().filter(HeatHatchPartMachine.class::isInstance)
                .map(HeatHatchPartMachine.class::cast).findFirst().orElseThrow();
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
        helper.assertTrue(logic.isIdle() && feed.getFluidInTank(0).getAmount() == 1000,
                "A partial thermal bath cannot charge the cracker");
        bath.tank.setFluidInTank(0, GTMaterials.Glowstone.getFluid(1000));
        helper.assertTrue(bath.temperature() == 500 && cracker.getMaxParallels() == 1, "500 K runs one charge");
        logic.findAndHandleRecipe();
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
        outlets.getFirst().setFluidInTank(0, FluidStack.EMPTY);
        logic.serverTick();
        checkSplit(helper, outlets, 26, 374);

        bath.tank.setFluidInTank(0, GTMaterials.Zinc.getFluid(1000));
        steam.setFluidInTank(0, GTMaterials.Steam.getFluid(24000));
        feed.setFluidInTank(0, GTMaterials.Naphtha.getFluid(3000));
        logic.findAndHandleRecipe();
        helper.assertTrue(bath.temperature() == 693 && cracker.getMaxParallels() == 2 && logic.isWorking() &&
                logic.getLastRecipe().parallels == 2 && feed.getFluidInTank(0).getAmount() == 1000,
                "The hotter contact must admit exactly two of the three charges");
        for (int tick = 0; tick < 200; tick++) logic.serverTick();
        helper.assertTrue(steam.getFluidInTank(0).isEmpty(), "Two charges require 24,000 mB of steam");
        checkSplit(helper, outlets, 258, 542);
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
