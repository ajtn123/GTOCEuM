// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/LargeAlgaeFarm.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use normal input and output buses for lamps, seed stock and harvest. Reserve biomass and output space per cycle.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.data.Algae;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.multiblock.ITierCasingMachine;
import dev.gtoceum.core.api.machine.multiblock.TierCasings;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.machine.multiblock.noenergy.AlgaeFarmMachine;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;

public final class LargeAlgaeFarm extends ElectricMultiblockMachine implements ITierCasingMachine, CustomRecipeLogic.Holder {
    private static final int[][] COLORS = Arrays.stream(Algae.values()).map(Algae::absorption).toArray(int[][]::new);
    private final TierCasings casings = new TierCasings(GTORecipeDataKeys.GLASS_TIER);

    public LargeAlgaeFarm(BlockEntityCreationInfo info) { super(info, new CustomRecipeLogic(), m -> 1); }
    @Override public TierCasings getTierCasings() { return casings; }
    @Override public void formStructure(String name) {
        super.formStructure(name);
        casings.read(getPatternState(name));
    }

    public static int growth(int species, int count, int[] lamps, int voltage, int glass) {
        if (count <= 0) return 0;
        double absorption = 0, weight = 0;
        int total = lamps[0] + lamps[1] + lamps[2];
        for (int i = 0; i < 3; i++) {
            if (lamps[i] == 0) continue;
            int sum = 0;
            for (var color : COLORS) sum += color[i];
            weight = Math.max(weight, (double) COLORS[species][i] / sum);
            absorption += COLORS[species][i] * lamps[i] / (255.0 * Math.max(16, total));
        }
        double capacity = Math.pow(4, glass) * weight;
        if (capacity <= count) return 0;
        double factor = 0.1 + 0.9 * Math.exp(-(voltage + 1) * absorption / 2);
        return (int) (count * (capacity - count) * (1 - factor) / (count + (capacity - count) * factor));
    }

    @Override public GTRecipe createCustomRecipe() {
        var kinds = AlgaeFarmMachine.algae();
        int[] seeds = new int[kinds.size()];
        int[] lamps = new int[3];
        var colors = java.util.List.of(GTOItems.RED_HALIDE_LAMP.get(), GTOItems.GREEN_HALIDE_LAMP.get(),
                GTOItems.BLUE_HALIDE_LAMP.get());
        forEachInputItem(stack -> {
            int i = kinds.indexOf(stack.getItem());
            if (i >= 0) seeds[i] += stack.getCount();
            int color = colors.indexOf(stack.getItem());
            if (color >= 0) lamps[color] = Math.min(16, lamps[color] + stack.getCount());
        });
        long available = inputFluidAmount(GTMaterials.Biomass.getFluid());
        var recipe = GTRecipeBuilder.ofRaw().duration(200).EUt(GTValues.V[getTier()] / 2);
        int cost = 0;
        for (int i = 0; i < seeds.length; i++) {
            int produced = (int) Math.min(available - cost - seeds[i],
                    growth(i, seeds[i], lamps, getTier(), getCasingTier(GTORecipeDataKeys.GLASS_TIER)));
            if (produced <= 0) continue;
            recipe.outputItems(new ItemStack(kinds.get(i), produced));
            cost += seeds[i] + produced;
        }
        return cost == 0 ? null : recipe.inputFluids(GTMaterials.Biomass.getFluid(cost)).build();
    }
}
