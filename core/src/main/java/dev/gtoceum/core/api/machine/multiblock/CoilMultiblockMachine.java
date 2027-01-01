// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;

import java.util.function.ToLongFunction;

/**
 * GTOLib's multiblock with heating coils. GTOLib is not available, so this stand-in is GregTech Modern 8's coil
 * multiblock with a parallel limit, written from GTOCore's usage.
 */
public class CoilMultiblockMachine extends CoilWorkableElectricMultiblockMachine implements IParallelMachine {

    /** Require the recipe's declared furnace temperature from the coils alone. */
    public static final String REQUIRE_COIL_HEAT = "require_coil_heat";

    public static final RecipeModifier CRACKER_OVERCLOCK = (machine, recipe) -> {
        if (!(machine instanceof CoilMultiblockMachine coil)) return ModifierFunction.NULL;
        var oc = GTRecipeModifiers.OC_NON_PERFECT_SUBTICK.getModifier(machine, recipe);
        return oc.andThen(GTRecipeModifiers.crackerCoilDiscount(coil.getCoilTier()));
    };

    private final ToLongFunction<? super CoilMultiblockMachine> parallelLimit;
    private boolean checkTemperature;
    private boolean voltageBonus;

    public CoilMultiblockMachine(BlockEntityCreationInfo info) {
        this(info, machine -> 1);
    }

    public CoilMultiblockMachine(BlockEntityCreationInfo info,
                                 ToLongFunction<? super CoilMultiblockMachine> parallelLimit) {
        super(info, new RecoverableRecipeLogic());
        this.parallelLimit = parallelLimit;
    }

    public CoilMultiblockMachine(BlockEntityCreationInfo info, RecipeLogic recipeLogic,
                                 ToLongFunction<? super CoilMultiblockMachine> parallelLimit) {
        super(info, recipeLogic);
        this.parallelLimit = parallelLimit;
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        if (getRecipeLogic() instanceof RecoverableRecipeLogic jobs) jobs.afterFormation(this);
    }

    @Override
    public void invalidateStructure(String name) {
        if (getRecipeLogic() instanceof RecoverableRecipeLogic jobs) jobs.beforeInvalidation();
        super.invalidateStructure(name);
    }

    @Override
    public long getParallelLimit() {
        return isFormed() ? Math.max(1, parallelLimit.applyAsLong(this)) : 1;
    }

    /** The current parallel of the machine's Parallel Hatch, or 1 without one. */
    public long getHatchParallel() {
        return getParallelHatch().map(hatch -> (long) hatch.getCurrentParallel()).orElse(1L);
    }

    /**
     * Sets GTOLib's two heat switches, whose meaning follows from the machines that GTOCore sets them on. The voltage
     * bonus adds GregTech's 100 K for each voltage tier above MV to the machine's temperature. The check refuses
     * recipes hotter than that temperature.
     */
    public CoilMultiblockMachine heat(boolean voltageBonus, boolean checkTemperature) {
        this.voltageBonus = voltageBonus;
        this.checkTemperature = checkTemperature;
        return this;
    }

    /** Refuses recipes hotter than the machine, with or without the voltage bonus. */
    public CoilMultiblockMachine checkTemperature(boolean voltageBonus) {
        return heat(voltageBonus, true);
    }

    /** The machine's temperature: its coils', plus 100 K per voltage tier above MV with the voltage bonus. */
    public int getTemperature() {
        int temperature = getCoilType().getCoilTemperature();
        return voltageBonus ? temperature + 100 * Math.max(0, getTier() - GTValues.MV) : temperature;
    }

    @Override
    public @Nullable Component rejectRecipe(GTRecipe recipe) {
        int required = recipe.data.getIntOr("ebf_temp", 0);
        boolean coilOnly = recipe.data.getBooleanOr(REQUIRE_COIL_HEAT, false);
        if ((coilOnly || checkTemperature) && required > (coilOnly ? getCoilType().getCoilTemperature() : getTemperature())) {
            return Component.translatable("gtceu.recipe_modifier.coil_temperature_too_low");
        }
        return null;
    }

    /** GTOCore's coil parallel: it doubles for every 900 K of the machine's temperature. */
    public long getCoilParallel() {
        return coilParallel(getTemperature());
    }

    protected static long coilParallel(int temperature) {
        return 1L << Math.clamp(temperature / 900, 0, 62);
    }

    /** A coil machine running one recipe at a time. */
    public static MachineInstanceFactory<CoilMultiblockMachine> createCoilMachine(boolean voltageBonus,
                                                                                  boolean checkTemperature) {
        return info -> new CoilMultiblockMachine(info).heat(voltageBonus, checkTemperature);
    }
}
