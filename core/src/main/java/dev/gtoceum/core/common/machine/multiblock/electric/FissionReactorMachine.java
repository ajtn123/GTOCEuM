// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/FissionReactorMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the formed component positions and GregTech's simulated recipe I/O for heat exchange.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.machine.multiblock.part.SensorPartMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

public final class FissionReactorMachine extends ElectricMultiblockMachine {
    private int fuel, adjacent, cooling;
    @SaveField private int temperature = 298;
    @SaveField private int damage;

    public FissionReactorMachine(BlockEntityCreationInfo info) { super(info); }

    @Override public void formStructure(String name) {
        super.formStructure(name);
        if (!isFormed() || isRemote()) return;
        var cells = getPatternState(name).getCache();
        int pairs = 0, cooled = 0, neighbors = 0;
        fuel = 0;
        for (var entry : cells.long2ObjectEntrySet()) {
            var state = entry.getValue().getBlockState();
            boolean rod = state.is(GTOBlocks.FISSION_FUEL_COMPONENT.get());
            if (!rod && !state.is(GTOBlocks.FISSION_COOLER_COMPONENT.get())) continue;
            var pos = BlockPos.of(entry.getLongKey());
            int rods = 0, coolers = 0;
            for (var side : Direction.values()) {
                var cell = cells.get(pos.relative(side).asLong());
                if (cell == null) continue;
                if (cell.getBlockState().is(GTOBlocks.FISSION_FUEL_COMPONENT.get())) rods++;
                if (cell.getBlockState().is(GTOBlocks.FISSION_COOLER_COMPONENT.get())) coolers++;
            }
            if (rod) {
                fuel++;
                pairs += rods;
            } else if (rods > 0) {
                cooled++;
                neighbors += coolers;
            }
        }
        adjacent = 1 + pairs / 2;
        cooling = Math.max(0, cooled - neighbors / 6) * 8;
    }

    @Override public long getParallelLimit() { return isFormed() ? fuel : 0; }
    public int temperature() { return temperature; }
    public int cooling() { return cooling; }

    @Override public GTRecipe doModifyRecipe(GTRecipe recipe) {
        return fuel == 0 || damage >= 100 ? null : super.doModifyRecipe(recipe);
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!isRemote()) subscribeServerTick(() -> {
            if (getOffsetTimer() % 20 == 0 && (isFormed() || temperature > 298 || damage > 0)) updateHeat();
        });
    }

    static long stored(ElectricMultiblockMachine machine, Fluid fluid) {
        long amount = 0;
        for (var handler : machine.getCapabilitiesFlat(IO.IN, FluidRecipeCapability.CAP))
            for (var content : handler.getContents())
                if (content instanceof FluidStack stack && stack.getFluid() == fluid) amount += stack.getAmount();
        return amount;
    }

    static boolean exchange(ElectricMultiblockMachine machine, Fluid in, int amount, Fluid out, int produced) {
        if (amount <= 0) return false;
        var builder = GTRecipeBuilder.ofRaw().inputFluids(new FluidStack(in, amount));
        if (produced > 0) builder.outputFluids(new FluidStack(out, produced));
        var cycle = builder.build();
        var caches = machine.getRecipeLogic().getChanceCaches();
        return RecipeHelper.matchContents(machine, cycle).isSuccess()
                && RecipeHelper.handleRecipeIO(machine, cycle, IO.IN, caches).isSuccess()
                && (produced == 0 || RecipeHelper.handleRecipeIO(machine, cycle, IO.OUT, caches).isSuccess());
    }

    public void updateHeat() {
        var logic = getRecipeLogic();
        var job = logic.getLastRecipe();
        if (isFormed() && logic.isWorking() && job != null) {
            int heat = job.data.getIntOr(GTORecipeDataKeys.FR_HEAT, 0);
            double demand = (double) heat * Math.max(1, job.parallels) * temperature / 1500;
            var water = GTMaterials.DistilledWater.getFluid();
            var alloy = GTMaterials.SodiumPotassium.getFluid();
            int units = (int) Math.min(cooling, Math.max(stored(this, water) / 800, stored(this, alloy) / 20));
            int steam = (int) (units * 128000.0 / Math.pow(1.4, Math.max(0, 373 - temperature)));
            if (demand > 0 && units >= demand &&
                    (exchange(this, water, units * 800, GTMaterials.Steam.getFluid(), steam)
                    || exchange(this, alloy, units * 20, (temperature > 825 ?
                    GTOMaterials.SupercriticalSodiumPotassium : GTOMaterials.HotSodiumPotassium).getFluid(), units * 20))) {
                double progress = logic.getProgress() + 20.0 * units / demand;
                temperature -= (int) Math.clamp((progress - logic.getMaxProgress()) / 20, 0, temperature - 298);
                logic.setProgress((int) Math.min(logic.getMaxProgress(), progress));
            } else temperature += heat * adjacent;
        } else if (temperature > 298) temperature--;
        else if (damage > 0) damage--;
        if (temperature > 1500) damage = Math.min(100, damage + Math.max(1, adjacent / 6));
        if (damage >= 100 && logic.isActive()) logic.interruptRecipe();
        for (var part : getParts()) if (part instanceof SensorPartMachine sensor) sensor.update(temperature);
        setChanged();
    }
}
