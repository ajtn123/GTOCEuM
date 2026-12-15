// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/electric/ScannerMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: GregTech scanner fallback, strict crystal matching and server-side settlement on actual output.
package dev.gtoceum.core.api.research.scanning;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeCapabilityHolder;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.research.DataCrystal;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.ResearchPoints;
import dev.gtoceum.core.api.research.TeamResearch;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.fluids.FluidStack;

public final class CrystalScanner implements GTRecipeType.ICustomRecipeLogic {
    public static final String SCAN = "gtoceum_core:scan";

    @Override
    public GTRecipe createCustomRecipe(IRecipeCapabilityHolder holder) {
        if (!(holder instanceof MetaMachine machine) || !(machine.getLevel() instanceof ServerLevel level)) return null;
        ItemStack crystal = ItemStack.EMPTY;
        ItemStack item = ItemStack.EMPTY;
        for (var handler : holder.getCapabilitiesFlat(IO.IN, ItemRecipeCapability.CAP)) {
            for (Object value : handler.getContents()) {
                if (!(value instanceof ItemStack stack) || stack.isEmpty()) continue;
                if (DataCrystal.capacity(stack) > 0) {
                    if (DataCrystal.capacity(stack) > DataCrystal.capacity(crystal)) crystal = stack;
                } else if (item.isEmpty() && (!(machine instanceof
                        dev.gtoceum.core.common.machine.multiblock.electric.research.IntelligentScanningManagementPlatformMachine array)
                        || array.wants(stack))) item = stack;
            }
        }
        if (crystal.isEmpty()) return null;
        var team = TeamResearch.team(machine.getOwnerUUID());
        if (team == null) return null;
        DataCrystal previous = DataCrystal.read(crystal);
        if (previous != null && (!team.equals(previous.team()) || !previous.fits(crystal))) return null;
        var builder = GTRecipeTypes.SCANNER_RECIPES.recipeBuilder(GtoceumCore.id("scan_crystal"))
                .inputItems(DataComponentIngredient.of(true, crystal));
        DataScanningManager.Sample sample = null;
        if (!item.isEmpty()) {
            sample = DataScanningManager.sample(item.getItem());
            builder.inputItems(item.copyWithCount(1));
        } else {
            for (var handler : holder.getCapabilitiesFlat(IO.IN, FluidRecipeCapability.CAP)) {
                for (Object value : handler.getContents()) {
                    if (value instanceof FluidStack fluid && fluid.getAmount() >= 1000) {
                        sample = DataScanningManager.sample(fluid.getFluid());
                        builder.inputFluids(fluid.copyWithAmount(1000));
                        break;
                    }
                }
                if (sample != null) break;
            }
        }
        if (sample == null) return null;
        var history = TeamResearch.get(level);
        var reward = history.scanned(team, sample.group()) ? sample.reward().repeated() : sample.reward();
        if (reward.values().isEmpty() && (history.scanned(team, sample.key()) ||
                !ResearchNode.isDiscovery(sample.key(), sample.group()))) return null;
        var base = new DataCrystal(team, previous == null ? ResearchPoints.EMPTY : previous.points());
        var result = new DataCrystal(team, base.points().plus(reward));
        if (!result.fits(crystal)) return null;

        // Persist the quote with the running recipe. Two scanners may finish the same new discovery in one tick.
        var scan = new CompoundTag();
        scan.putString("key", sample.key());
        scan.putString("group", sample.group());
        scan.store("base", DataCrystal.CODEC, base);
        scan.store("reward", ResearchPoints.CODEC, sample.reward());
        return builder.duration(400).EUt(8 * reward.bytes() + 8).addData(SCAN, scan)
                .outputItems(result.write(crystal)).build();
    }

    /** Resolve the final reward against the team's current history, without changing the cached recipe. */
    public static GTRecipe output(GTRecipe recipe, CompoundTag scan, TeamResearch history) {
        var base = scan.read("base", DataCrystal.CODEC).orElseThrow();
        if (!history.scanned(base.team(), scan.getStringOr("group", ""))) return recipe;
        var reward = scan.read("reward", ResearchPoints.CODEC).orElseThrow().repeated();
        var content = recipe.getOutputContents(ItemRecipeCapability.CAP).getFirst();
        var stack = SizedIngredientExtensions.getItems(ItemRecipeCapability.CAP.of(content.content()))[0];
        var result = new DataCrystal(base.team(), base.points().plus(reward));
        return GTRecipeTypes.SCANNER_RECIPES.recipeBuilder(recipe.id).outputItems(result.write(stack)).build();
    }
}
