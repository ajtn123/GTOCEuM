// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/cover/PowerAmplifierCover.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Bind one cover to the live recipe host. Charge full EU for a shorter integer number of ticks.
package dev.gtoceum.core.common.cover;

import com.gregtechceu.gtceu.api.capability.ICoverable;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.cover.CoverBehavior;
import com.gregtechceu.gtceu.api.cover.CoverDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.WorkableTieredMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import net.minecraft.core.Direction;

public final class PowerAmplifierCover extends CoverBehavior implements RecipeModifier {
    private final int tier;

    public PowerAmplifierCover(CoverDefinition definition, ICoverable host, Direction side, int tier) {
        super(definition, host, side);
        this.tier = tier;
    }

    public static boolean supported(Object machine) {
        return machine instanceof WorkableTieredMachine single && single.energyContainer.getInputVoltage() > 0
                || machine instanceof WorkableElectricMultiblockMachine multi && !multi.isGenerator();
    }

    public double speedFactor() { return 1 + 0.5 * tier; }

    @Override public boolean canAttach() {
        return super.canAttach() && supported(coverHolder.getHolder())
                && coverHolder.getCovers().stream().noneMatch(PowerAmplifierCover.class::isInstance);
    }

    @Override public ModifierFunction getModifier(MetaMachine machine, GTRecipe recipe) {
        if (recipe.duration < 2 || recipe.getInputEUt().isEmpty()) return ModifierFunction.IDENTITY;
        return original -> {
            var demand = original.getInputEUt();
            int ticks = (int) Math.ceil(original.duration / speedFactor());
            if (ticks >= original.duration) return original;
            long voltage = demand.voltage();
            long whole = voltage / ticks;
            long remainder = Math.ceilDiv((voltage % ticks) * original.duration, ticks);
            long maximum = Long.MAX_VALUE / demand.amperage();
            if (remainder > maximum || whole > (maximum - remainder) / original.duration) return null;
            var result = original.copy();
            result.duration = ticks;
            EURecipeCapability.putEUContent(result.tickInputs, demand.withVoltage(whole * original.duration + remainder));
            return result;
        };
    }
}
