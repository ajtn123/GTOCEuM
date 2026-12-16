// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import appeng.api.ids.AEComponents;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridService;
import appeng.api.networking.IGridServiceProvider;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.crafting.RecipeAccess;
import appeng.crafting.pattern.EncodedCraftingPattern;
import appeng.crafting.pattern.EncodedProcessingPattern;
import appeng.helpers.patternprovider.PatternProviderLogic;
import com.gregtechceu.gtceu.integration.ae2.machine.MEPatternBufferPartMachine;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

/** Rebuild provider views once per edit batch, including network splits and merges. */
public final class PatternPreferences implements IGridService, IGridServiceProvider {
    private final Set<PatternContentTerminal> terminals = new HashSet<>();
    private final Map<IGridNode, ICraftingProvider> providers = new HashMap<>();
    private final Set<IGridNode> joined = new HashSet<>();
    private Map<AEKey, AEKey> choices = Map.of();
    private Object recipes;
    boolean dirty;

    static void install() {
        PatternProviderLogic.patternResolver = PatternPreferences::resolve;
        MEPatternBufferPartMachine.patternResolver = PatternPreferences::resolve;
    }

    @Override public void addNode(IGridNode node, CompoundTag data) {
        if (node.getOwner() instanceof PatternContentTerminal terminal) {
            terminals.add(terminal);
            dirty = true;
        }
        var provider = node.getService(ICraftingProvider.class);
        if (provider instanceof PatternProviderLogic || provider instanceof MEPatternBufferPartMachine) {
            providers.put(node, provider);
            joined.add(node);
        }
    }

    @Override public void removeNode(IGridNode node) {
        if (terminals.remove(node.getOwner())) dirty = true;
        providers.remove(node);
        joined.remove(node);
    }

    @Override public void onServerEndTick() {
        if (dirty) {
            dirty = false;
            Map<AEKey, AEKey> next = new HashMap<>();
            Set<AEKey> preferred = new HashSet<>();
            terminals.stream().filter(t -> t.getMainNode().isActive())
                    .sorted(java.util.Comparator.comparing((PatternContentTerminal t) -> t.getLevel().dimension().identifier())
                            .thenComparing(t -> t.getBlockEntity().getBlockPos()).thenComparing(t -> t.getSide()))
                    .forEach(t -> t.collect(next, preferred));
            if (!next.equals(choices)) {
                choices = next;
                joined.addAll(providers.keySet());
            }
        }
        // Crafting substitutions are only valid against the current recipe and its exact output.
        if (!choices.isEmpty() && !providers.isEmpty()) {
            var current = providers.keySet().iterator().next().getLevel().getServer().getRecipeManager().recipeMap();
            if (current != recipes) {
                recipes = current;
                joined.addAll(providers.keySet());
            }
        } else recipes = null;
        if (joined.isEmpty()) return;
        var batch = Set.copyOf(joined);
        joined.clear();
        for (var node : batch) {
            var provider = providers.get(node);
            if (provider instanceof PatternProviderLogic logic) logic.updatePatterns();
            if (provider instanceof MEPatternBufferPartMachine hatch) {
                for (int i = 0; i < hatch.getPatternInventory().getSlots(); i++)
                    if (!hatch.getPatternInventory().getStackInSlot(i).isEmpty()) hatch.onPatternChange(i);
            }
        }
    }

    static ItemStack resolve(IGrid grid, ItemStack pattern) {
        if (grid == null || pattern.isEmpty()) return pattern;
        var choices = grid.getService(PatternPreferences.class).choices;
        if (choices.isEmpty()) return pattern;
        var processing = pattern.get(AEComponents.ENCODED_PROCESSING_PATTERN);
        if (processing != null) {
            var inputs = new java.util.ArrayList<>(processing.sparseInputs());
            boolean changed = false;
            for (int i = 0; i < inputs.size(); i++) {
                var input = inputs.get(i);
                if (input == null) continue;
                var preferred = choices.get(input.what());
                if (preferred == null) continue;
                for (var output : processing.sparseOutputs())
                    if (output != null && preferred.equals(output.what())) return pattern;
                inputs.set(i, new GenericStack(preferred, input.amount()));
                changed = true;
            }
            if (!changed) return pattern;
            var copy = pattern.copy();
            copy.set(AEComponents.ENCODED_PROCESSING_PATTERN, new EncodedProcessingPattern(inputs, processing.sparseOutputs()));
            return copy;
        }

        var crafting = pattern.get(AEComponents.ENCODED_CRAFTING_PATTERN);
        if (crafting == null) return pattern;
        var inputs = new java.util.ArrayList<>(crafting.inputs());
        boolean changed = false;
        for (int i = 0; i < inputs.size(); i++) {
            var stack = inputs.get(i);
            if (!stack.isEmpty() && choices.get(AEItemKey.of(stack)) instanceof AEItemKey item) {
                inputs.set(i, item.toStack(stack.getCount()));
                changed = true;
            }
        }
        if (!changed) return pattern;
        var level = grid.getPivot().getLevel();
        var recipe = RecipeAccess.byKey(level, RecipeType.CRAFTING, crafting.recipeId());
        var input = CraftingInput.of(3, 3, inputs);
        if (recipe == null || !recipe.value().matches(input, level)
                || !ItemStack.matches(recipe.value().assemble(input), crafting.result())) return pattern;
        var copy = pattern.copy();
        copy.set(AEComponents.ENCODED_CRAFTING_PATTERN, new EncodedCraftingPattern(inputs, crafting.result(),
                crafting.recipeId(), crafting.canSubstitute(), crafting.canSubstituteFluids()));
        return copy;
    }
}
