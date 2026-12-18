// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/machine/mana/multiblock/LargeAlchemicalDeviceMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core and adapted to GregTech Modern 8's recipe modifiers.
// - The core's cauldron recipes have no tuning parameters and give their full yield, so the extension only speeds
//   the device up.
// - A faster recipe spends its whole mana cost in the shorter time, rather than less mana.
package dev.gtoceum.core.common.machine.mana;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.ManaRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;
import dev.gtoceum.core.api.machine.multiblock.NoEnergyMultiblockMachine;
import dev.gtoceum.core.api.pattern.ParamKey;
import dev.gtoceum.core.api.pattern.StructureModules;

/** Runs Alchemy Cauldron recipes faster, without outside heat and with a Parallel Hatch. */
public final class LargeAlchemicalDeviceMachine extends NoEnergyMultiblockMachine implements IParallelMachine {
    public static final ParamKey EXTENSION = ParamKey.of("gtoceum_core.multiblock.large_alchemical_device.extension",
            "gtoceum_core.multiblock.large_alchemical_device.extension.desc");

    public static final RecipeModifier SPEED = (machine, recipe) -> {
        if (!(machine instanceof LargeAlchemicalDeviceMachine device)) return ModifierFunction.NULL;
        double factor = device.durationFactor();
        var faster = ModifierFunction.builder().durationMultiplier(factor).build();
        return original -> {
            var result = faster.apply(original);
            if (result != null) keepManaCost(result, original.duration);
            return result;
        };
    };

    public LargeAlchemicalDeviceMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    public double durationFactor() {
        return StructureModules.has(this, EXTENSION.nameKey()) ? 0.01 : 0.4;
    }

    @Override
    public long getParallelLimit() {
        return 1; // The Parallel Hatch sets it.
    }

    /** Spreads the mana of the original duration over the recipe's, rounded up to whole mana each tick. */
    private static void keepManaCost(GTRecipe recipe, int duration) {
        recipe.tickInputs.computeIfPresent(ManaRecipeCapability.CAP, (capability, contents) -> contents.stream()
                .map(content -> new Content(Math.ceilDiv(Math.multiplyExact((long) content.content(), duration),
                        (long) recipe.duration), content.chance(), content.maxChance())).toList());
    }
}
