// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.jade;

import com.gregtechceu.gtceu.api.capability.recipe.ManaRecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.google.common.math.LongMath;
import dev.gtoceum.core.api.machine.feature.IVacuumMachine;
import dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.ThreadedRecipeLogic;
import dev.gtoceum.core.api.space.SpaceEnvironment;
import dev.gtoceum.core.common.cover.PowerAmplifierCover;
import dev.gtoceum.core.common.machine.ThermalMachine;
import dev.gtoceum.core.common.machine.multiblock.electric.FastNeutronBreederReactor;
import dev.gtoceum.core.common.machine.multiblock.electric.FissionReactorMachine;
import dev.gtoceum.core.common.machine.multiblock.part.AccelerateHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.HeatHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.maintenance.ModularHatchPartMachine;
import dev.gtoceum.core.common.recipe.condition.VacuumCondition;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Only send measurements that apply to this block. Never send a recipe, a grid ID or another machine's location. */
public final class MachineReadings {
    private MachineReadings() {}

    public static CompoundTag read(MetaMachine machine, ServerPlayer viewer) {
        var data = new CompoundTag();
        if (machine instanceof IVacuumMachine pump) data.putInt("vacuum", pump.getVacuumTier());
        if (machine instanceof IRecipeLogicMachine host) {
            var logic = host.getRecipeLogic();
            if (logic.getUpgradeDuration() != 1 || logic.getUpgradeEnergy() != 1) {
                data.putInt("duration", (int) Math.round(logic.getUpgradeDuration() * 100));
                data.putInt("energy", (int) Math.round(logic.getUpgradeEnergy() * 100));
            }
            var job = logic.getLastRecipe();
            if (job == null && logic.lastFailedMatches != null && logic.lastFailedMatches.size() == 1)
                job = logic.lastFailedMatches.getFirst();
            if (job != null) vacuum(data, machine, job);
            if (logic.isWorking()) {
                long mana = mana(logic instanceof ThreadedRecipeLogic threads ? threads.runningJobs() :
                        logic.getLastRecipe() == null ? List.of() : List.of(logic.getLastRecipe()));
                if (mana != 0) data.putLong("mana", mana);
            }
            for (var cover : machine.getCoverContainer().getCovers()) {
                if (cover instanceof PowerAmplifierCover amplifier) data.putDouble("amplifier", amplifier.speedFactor());
            }
        }
        if (machine instanceof AccelerateHatchPartMachine hatch)
            data.putInt("accelerator", hatch.adjustedPercent(hatch.getTier()));
        switch (machine) {
            case ThermalMachine thermal -> temperature(data, thermal.temperature(), thermal.maxTemperature());
            case HeatHatchPartMachine port -> temperature(data, port.temperature(), port.maxTemperature());
            case ModularHatchPartMachine port -> temperature(data, port.temperature(), 0);
            case FastNeutronBreederReactor reactor -> temperature(data, (int) Math.round(reactor.temperature()), 2098);
            case FissionReactorMachine reactor -> temperature(data, reactor.temperature(), 1500);
            case CoilMultiblockMachine coil when coil.isFormed() -> data.putInt("coil", coil.getTemperature());
            default -> {}
        }
        var node = WirelessGrid.inspect(machine, viewer);
        if (node != null) {
            var totals = WirelessGrid.totals(node);
            if (totals != null) {
                data.putInt("nodes", node.getGrid().size());
                data.putInt("arrays", totals.arrays());
                data.putString("stored", totals.stored().toString());
                data.putString("capacity", totals.capacity().toString());
                data.putString("input", totals.input());
                data.putString("output", totals.output());
                data.putString("requested", totals.requested());
            }
        }
        return data;
    }

    /** The mana the jobs take each tick, negative when they make it. */
    private static long mana(List<GTRecipe> jobs) {
        long used = 0;
        for (var job : jobs) {
            for (var content : job.getTickInputContents(ManaRecipeCapability.CAP))
                used = LongMath.saturatedAdd(used, ManaRecipeCapability.CAP.of(content.content()));
            for (var content : job.getTickOutputContents(ManaRecipeCapability.CAP))
                used = LongMath.saturatedAdd(used, -ManaRecipeCapability.CAP.of(content.content()));
        }
        return used;
    }

    private static void temperature(CompoundTag data, int kelvin, int limit) {
        if (kelvin < 0) return;
        data.putInt("temperature", kelvin);
        if (limit > 0) data.putInt("limit", limit);
    }

    private static void vacuum(CompoundTag data, MetaMachine machine, GTRecipe recipe) {
        for (var condition : recipe.conditions) {
            if (condition instanceof VacuumCondition vacuum && !vacuum.isReverse()) {
                data.putInt("required", vacuum.getTier());
                if (SpaceEnvironment.vacuum(machine.getLevel(), machine.getBlockPos())) data.putBoolean("ambient", true);
                else data.putInt("vacuum", VacuumCondition.suppliedTier(machine));
                return;
            }
        }
    }
}
