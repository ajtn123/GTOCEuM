// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/ElectrochemicalMachine.java
// src/main/java/com/gtocore/api/electrochemistry/{IonCombinations,MolarUnits}.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Combine scaled Modern recipe outputs in the upstream product priority order.
package dev.gtoceum.core.api.electrochemistry;

import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTORecipeTypes;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;

import static dev.gtoceum.core.api.electrochemistry.Ions.*;

public final class PairedReaction {
    private PairedReaction() {}

    /** Both runtime halves already include their charge-balancing coefficients. */
    public static GTRecipe combine(GTRecipe first, GTRecipe second, HalfReaction a, HalfReaction b,
                                   ReactionBalance balance, IonMembrane membrane) {
        long left = first.getInputEUt().getTotalEU();
        long right = second.getInputEUt().getTotalEU();
        long energy = Math.addExact(Math.multiplyExact(left, first.duration), Math.multiplyExact(right, second.duration));
        boolean charging = a.fuel() || b.fuel();
        long ticks = charging ? 20 : energy / Math.max(1, Math.addExact(left, right) / 2);
        long base = charging ? 2 : left / balance.firstMultiplier() + right / balance.secondMultiplier();
        var typeEntry = charging ? GTORecipeTypes.FUEL_CELL_ENERGY_ABSORPTION_RECIPES : GTORecipeTypes.ELECTROPLATING_RECIPES;
        var builder = typeEntry.recipeBuilder(GtoceumCore.id("paired/" +
                first.id.getPath() + "/" + second.id.getPath()))
                .EUt(Math.max(1L, (long) (base / 2 * membrane.euMultiplier())))
                .duration(Math.max(1, (int) (ticks * membrane.durationMultiplier())));
        var net = new EnumMap<Ions, Long>(Ions.class);
        a.contribute(net, balance.firstMultiplier());
        b.contribute(net, balance.secondMultiplier());
        var type = membrane.type();
        int water = take(net, type, PROTON, HYDROXIDE);
        int acid = take(net, type, PROTON, CHLORIDE);
        int salt = take(net, type, SODIUM, CHLORIDE);
        int caustic = take(net, type, SODIUM, HYDROXIDE);
        if (water > 0) builder.outputFluids(GTMaterials.Water.getFluid(Math.multiplyExact(1000, water)));
        if (acid > 0) builder.outputFluids(GTMaterials.HydrochloricAcid.getFluid(Math.multiplyExact(1000, acid)));
        if (salt > 0) builder.outputItems(TagPrefix.dust, GTMaterials.Salt, salt);
        if (caustic > 0) builder.outputItems(TagPrefix.dust, GTMaterials.SodiumHydroxide, caustic);
        var batch = builder.build().copy();
        for (var half : new GTRecipe[] { first, second }) {
            half.outputs.forEach((cap, contents) -> batch.outputs.computeIfAbsent(cap, key -> new ArrayList<>()).addAll(contents));
            batch.conditions.addAll(half.conditions);
        }
        return batch;
    }

    private static int take(Map<Ions, Long> net, MembraneType type, Ions positive, Ions negative) {
        if (!type.permits(positive) && !type.permits(negative)) return 0;
        long amount = Math.min(net.getOrDefault(positive, 0L), net.getOrDefault(negative, 0L));
        if (amount <= 0) return 0;
        net.merge(positive, -amount, Long::sum);
        net.merge(negative, -amount, Long::sum);
        return Math.toIntExact(amount);
    }
}
