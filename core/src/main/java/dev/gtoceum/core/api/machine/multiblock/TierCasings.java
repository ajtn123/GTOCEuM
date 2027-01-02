// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.machine.multiblock;

import dev.gtoceum.core.common.block.BlockMap;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.multiblock.pattern.PatternState;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntMaps;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The tiers of a tier-casing multiblock's tiered blocks, such as its glass, and the check that its recipes' tiers are
 * met. GTOLib's tier-casing trait does this; GTOLib is not available, so this is written from GTOCore's usage: each
 * key names a tier in the recipe data and the tier map of the blocks that give it, as GTOCore's tierBlock predicates
 * pair them. A structure that mixes tiers of one map counts as its lowest tier.
 */
public final class TierCasings {

    private static final String NOT_SATISFIED = "gtoceum_core.issue.block_tier_not_satisfies.desc";

    private static final Map<String, Int2ObjectMap<Supplier<?>>> MAPS = Map.ofEntries(
            Map.entry(GTORecipeDataKeys.GLASS_TIER, BlockMap.GLASSMAP),
            Map.entry(GTORecipeDataKeys.MACHINE_CASING_TIER, BlockMap.MACHINECASINGMAP),
            Map.entry(GTORecipeDataKeys.INTEGRAL_FRAMEWORK_TIER, BlockMap.INTEGRALFRAMEWORKMAP),
            Map.entry(GTORecipeDataKeys.HERMETIC_CASING_TIER, BlockMap.HERMETIC_CASING),
            Map.entry(GTORecipeDataKeys.COMPONENT_ASSEMBLY_CASING_TIER, BlockMap.CALMAP),
            Map.entry(GTORecipeDataKeys.STELLAR_CONTAINMENT_TIER, BlockMap.SCMAP),
            Map.entry(GTORecipeDataKeys.POWER_MODULE_TIER, BlockMap.SEPMMAP),
            Map.entry(GTORecipeDataKeys.GRAVITON_FLOW_TIER, BlockMap.GRAVITONFLOWMAP),
            Map.entry(GTORecipeDataKeys.COMPUTER_CASING_TIER, BlockMap.COMPUTER_CASING_MAP),
            Map.entry(GTORecipeDataKeys.COMPUTER_HEAT_TIER, BlockMap.COMPUTER_HEAT_MAP),
            Map.entry(GTORecipeDataKeys.ENERGY_CONTROL_MODULE_TIER, BlockMap.ENERGY_CASING),
            Map.entry(GTORecipeDataKeys.MACHINING_CONTROL_MODULE_TIER, BlockMap.MACHINING_CASING));

    /** Each key's blocks and their tiers, made on first use because the maps fill as blocks register. */
    private static final Map<String, Reference2IntOpenHashMap<Block>> BLOCK_TIERS = new HashMap<>();

    private final String[] keys;
    private final Object2IntOpenHashMap<String> tiers = new Object2IntOpenHashMap<>();

    public TierCasings(String... keys) {
        for (String key : keys) {
            if (!MAPS.containsKey(key)) throw new IllegalArgumentException("No tier blocks for " + key);
        }
        this.keys = keys;
    }

    /** Writes a tier like the names of its blocks do: as a voltage tier, as a mark or, without either, as a number. */
    public static String tierName(String key, Number tier) {
        return switch (key) {
            case GTORecipeDataKeys.GLASS_TIER, GTORecipeDataKeys.MACHINE_CASING_TIER,
                 GTORecipeDataKeys.HERMETIC_CASING_TIER, GTORecipeDataKeys.INTEGRAL_FRAMEWORK_TIER,
                 GTORecipeDataKeys.COMPONENT_ASSEMBLY_CASING_TIER -> GTValues.VN[tier.intValue()];
            case GTORecipeDataKeys.POWER_MODULE_TIER -> mark(tier.intValue());
            default -> FormattingUtil.formatNumbers(tier);
        };
    }

    public static String mark(int tier) {
        return "MK " + FormattingUtil.toRomanNumeral(tier);
    }

    /** The reason for a recipe that asks for a higher tier than the structure has. */
    public static Component notSatisfied(String key, int required, int tier) {
        return Component.translatable(NOT_SATISFIED,
                Component.translatable("gtoceum_core.jei." + key, tierName(key, tier)), tierName(key, required));
    }

    private static synchronized Reference2IntOpenHashMap<Block> blockTiers(String key) {
        return BLOCK_TIERS.computeIfAbsent(key, (String k) -> {
            var result = new Reference2IntOpenHashMap<Block>();
            for (var entry : MAPS.get(k).int2ObjectEntrySet()) {
                result.put((Block) entry.getValue().get(), entry.getIntKey());
            }
            return result;
        });
    }

    /** Reads the tiers from a formed structure: for each key, its lowest tier block, or 0 without one. */
    public void read(PatternState state) {
        readAndCount(state, null);
    }

    /** Count the windows or casing blocks of one optional upgrade during the existing formation scan. */
    public int readAndCount(PatternState state, String countKey) {
        tiers.clear();
        int count = 0;
        for (String key : keys) {
            var blockTiers = blockTiers(key);
            int lowest = Integer.MAX_VALUE;
            boolean counting = key.equals(countKey);
            for (var info : state.getCache().values()) {
                int tier = blockTiers.getOrDefault(info.getBlockState().getBlock(), Integer.MAX_VALUE);
                if (counting && tier != Integer.MAX_VALUE) count++;
                if (tier < lowest) lowest = tier;
            }
            tiers.put(key, lowest == Integer.MAX_VALUE ? 0 : lowest);
        }
        return count;
    }

    public Object2IntMap<String> getTiers() {
        return Object2IntMaps.unmodifiable(tiers);
    }

    public int getTier(String key) {
        return tiers.getInt(key);
    }

    /**
     * Whether the structure's tiers meet the tiers the recipe's data asks for. When they do not, it records why as the
     * machine's recipe failure.
     */
    public boolean allows(MultiblockControllerMachine machine, GTRecipe recipe) {
        for (String key : keys) {
            int required = recipe.data.getIntOr(key, 0);
            int tier = tiers.getInt(key);
            if (required > tier) {
                RecipeLogic.putFailureReason(machine, recipe, notSatisfied(key, required, tier));
                return false;
            }
        }
        return true;
    }
}
