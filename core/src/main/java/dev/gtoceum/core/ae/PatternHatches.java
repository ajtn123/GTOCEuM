// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.ArrayList;
import java.util.List;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.pattern.AEProcessingPattern;
import cc.aoii.chemistry.machine.ChamberRecipeLogic;
import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.ExtendedUseOnContext;
import dev.gtoceum.core.common.wireless.energy.WirelessGrid;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredientExtensions;
import com.gregtechceu.gtceu.integration.ae2.machine.MEPatternBufferPartMachine;
import com.google.common.collect.LinkedHashMultimap;
import dev.gtoceum.core.CoreRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

final class PatternHatches {
    static void register() {
        register("me_catalyst_pattern_buffer_v2", false, "ME Catalyst Pattern Buffer");
        register("me_wildcard_pattern_buffer_v2", true, "ME Wildcard Pattern Buffer");
    }

    private static void register(String id, boolean wildcard, String name) {
        CoreRegistration.REGISTRATE.machine(id, info -> new Buffer(info, wildcard))
                .tier(GTValues.IV).rotationState(RotationState.ALL)
                .abilities(PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS)
                .colorOverlayTieredHullModel(GTCEu.id("block/overlay/appeng/me_buffer_hatch"))
                .langValue(name)
                .tooltips(Component.translatable("gtoceum_core.ae." + (wildcard ? "wildcard" : "catalyst")))
                .register();
    }

    /** GT checks catalyst ingredients during simulation, then omits them from the consuming pass. */
    static final class Catalysts extends NotifiableItemStackHandler {
        Catalysts() {
            super(9, IO.IN, IO.NONE);
        }

        @Override
        public List<SizedIngredient> handleRecipeInner(IO io, GTRecipe recipe, List<SizedIngredient> left,
                boolean simulate) {
            if (!simulate || io != IO.IN || recipe == null) return left;
            var catalysts = new ArrayList<SizedIngredient>();
            var rest = new ArrayList<SizedIngredient>(left);
            for (var input : recipe.getInputContents(ItemRecipeCapability.CAP)) {
                if (input.chance() == 0 && input.content() instanceof SizedIngredient catalyst && rest.remove(catalyst)) {
                    catalysts.add(catalyst);
                }
            }
            if (catalysts.isEmpty()) return left;
            var missing = super.handleRecipeInner(io, recipe, catalysts, true);
            if (missing != null) rest.addAll(missing);
            return rest;
        }
    }

    public static final class Buffer extends MEPatternBufferPartMachine {
        private final boolean wildcard;
        // Advertise a concrete order once but retain every template that can legitimately own it.
        private final LinkedHashMultimap<IPatternDetails, IPatternDetails> sources = LinkedHashMultimap.create();
        private List<IPatternDetails> advertised = List.of();
        private List<GTRecipeType> lastTypes = List.of();
        private Object lastRecipes;
        private boolean modified = true;
        @SaveField private CompoundTag excluded = new CompoundTag();

        @Override
        public InteractionResult onUse(ExtendedUseOnContext context) {
            var player = context.getPlayer();
            if (!wildcard || player == null || !player.isShiftKeyDown()) return super.onUse(context);
            var stack = context.getItemInHand();
            var sample = FluidUtil.getFirstStackContained(stack);
            var entry = ChemicalHelper.getMaterialEntry(stack.getItem());
            Material material = !sample.isEmpty() ? ChemicalHelper.getMaterial(sample.getFluid()) :
                    entry == null ? null : entry.material();
            if (material == null && !stack.isEmpty()) return super.onUse(context);
            if (!isRemote() && WirelessGrid.belongsTo(getOwner(), player.getUUID())) {
                if (material == null) player.sendOverlayMessage(Component.translatable("gtoceum_core.ae.exclusions",
                        String.join(", ", excluded.keySet())));
                else {
                    String key = material.getResourceLocation().toString();
                    if (excluded.contains(key)) excluded.remove(key);
                    else excluded.putBoolean(key, true);
                    setChanged();
                    modified = true;
                    ICraftingProvider.requestUpdate(getMainNode());
                    player.sendOverlayMessage(Component.translatable(excluded.contains(key) ?
                            "gtoceum_core.ae.excluded" : "gtoceum_core.ae.included", key));
                }
            }
            return InteractionResult.SUCCESS;
        }

        public Buffer(BlockEntityCreationInfo info, boolean wildcard) {
            super(info, wildcard ? new NotifiableItemStackHandler(9, IO.IN, IO.NONE) : new Catalysts());
            this.wildcard = wildcard;
        }

        @Override
        public void onPatternChange(int index) {
            super.onPatternChange(index);
            modified = true;
        }

        private List<GTRecipeType> recipeTypes() {
            for (var controller : getControllers()) {
                if (!(controller instanceof IRecipeLogicMachine machine)) continue;
                if (wildcard && machine.getRecipeLogic() instanceof ChamberRecipeLogic chambers) {
                    var types = chambers.inputTypes(this);
                    for (var proxy : getProxies()) {
                        if (proxy.getBuffer() != this || !proxy.hasController(controller.getBlockPos())) continue;
                        for (var type : chambers.inputTypes(proxy)) if (!types.contains(type)) types.add(type);
                    }
                    return types;
                }
                var type = machine.getRecipeType();
                return type == null ? List.of() : List.of(type);
            }
            return List.of();
        }

        @Override
        protected void update() {
            super.update();
            if (getLevel() instanceof ServerLevel level && level.getGameTime() % 20 == 0
                    && (!lastTypes.equals(recipeTypes()) || lastRecipes != level.getServer().getRecipeManager().recipeMap())) {
                ICraftingProvider.requestUpdate(getMainNode());
            }
        }

        @Override
        public List<IPatternDetails> getAvailablePatterns() {
            if (!(getLevel() instanceof ServerLevel level)) return List.of();
            var types = recipeTypes();
            var recipes = level.getServer().getRecipeManager().recipeMap();
            if (modified || !types.equals(lastTypes) || lastRecipes != recipes) {
                modified = false;
                lastTypes = types;
                lastRecipes = recipes;
                sources.clear();
                // A full hatch can hold 27 copies of the same wildcard. Scan the recipe type once per template.
                var installed = new java.util.LinkedHashSet<>(super.getAvailablePatterns());
                for (var pattern : installed) {
                    if (!(pattern instanceof AEProcessingPattern processing)) continue;
                    var inputs = compact(processing.getSparseInputs());
                    var outputs = compact(processing.getSparseOutputs());
                    if (wildcard && (startsWildcard(inputs) || isWildcard(outputs))) {
                        for (var type : types) for (var holder : recipes.byType(type)) {
                            var expanded = expand(holder.value(), inputs, outputs, excluded);
                            if (expanded == null) continue;
                            var details = PatternDetailsHelper.decodePattern(expanded, level);
                            if (details != null) sources.put(details, pattern);
                        }
                    } else {
                        sources.put(pattern, pattern);
                    }
                }
                advertised = List.copyOf(sources.keySet());
            }
            return advertised;
        }

        @Override
        protected boolean matchesPattern(IPatternDetails installed, IPatternDetails requested) {
            if (modified) getAvailablePatterns();
            return sources.containsEntry(requested, installed);
        }

        @Override
        public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs) {
            getAvailablePatterns();
            return sources.containsKey(pattern) && super.pushPattern(pattern, inputs);
        }
    }

    private static List<GenericStack> compact(List<GenericStack> stacks) {
        return stacks.stream().filter(java.util.Objects::nonNull).toList();
    }

    private static boolean isWildcard(List<GenericStack> stacks) {
        return stacks.size() == 1 && startsWildcard(stacks);
    }

    private static boolean startsWildcard(List<GenericStack> stacks) {
        return !stacks.isEmpty() && stacks.getFirst().what().equals(AEItemKey.of(CoreAE.WILDCARD.get()));
    }

    static net.minecraft.world.item.ItemStack expand(GTRecipe recipe, List<GenericStack> input,
            List<GenericStack> output) {
        return expand(recipe, input, output, new CompoundTag());
    }

    static net.minecraft.world.item.ItemStack expand(GTRecipe recipe, List<GenericStack> input,
            List<GenericStack> output, CompoundTag excluded) {
        boolean family = input.size() > 1 && startsWildcard(input);
        var inputs = convert(recipe, true, family || isWildcard(input) ? List.of() : input);
        if (inputs.isEmpty() || inputs.size() > AEProcessingPattern.MAX_INPUT_SLOTS) return null;
        if (!family && !isWildcard(input) && !input.equals(inputs)) return null;
        var outputs = convert(recipe, false, List.of());
        if (outputs.isEmpty() || outputs.size() > AEProcessingPattern.MAX_OUTPUT_SLOTS) return null;
        if (family) {
            // The first stack after the wildcard selects the variable material. Every other
            // occurrence must make the same substitution, including liquid forms.
            var model = input.subList(1, input.size());
            var from = material(model.getFirst());
            var to = material(inputs.getFirst());
            if (from == null || to == null || excluded.contains(to.getResourceLocation().toString()) ||
                    !matches(model, inputs, from, to) || !matches(output, outputs, from, to)) return null;
            return PatternDetailsHelper.encodeProcessingPattern(inputs, outputs);
        }
        if (!excluded.isEmpty() && java.util.stream.Stream.concat(inputs.stream(), outputs.stream())
                .map(PatternHatches::material).anyMatch(m -> m != null && excluded.contains(m.getResourceLocation().toString())))
            return null;
        if (!isWildcard(output) && !output.equals(outputs)) return null;
        return PatternDetailsHelper.encodeProcessingPattern(inputs, outputs);
    }

    private static Material material(GenericStack stack) {
        if (stack.what() instanceof AEFluidKey key) return ChemicalHelper.getMaterial(key.getFluid());
        if (!(stack.what() instanceof AEItemKey key)) return null;
        var entry = ChemicalHelper.getMaterialEntry(key.getItem());
        return entry == null ? null : entry.material();
    }

    private static boolean matches(List<GenericStack> model, List<GenericStack> actual, Material from, Material to) {
        if (model.size() != actual.size()) return false;
        for (int i = 0; i < model.size(); i++) {
            var a = model.get(i);
            var b = actual.get(i);
            if (material(a) != from || from == to) {
                if (!a.equals(b)) return false;
            } else if (a.amount() != b.amount() || material(b) != to) return false;
            else if (a.what() instanceof AEItemKey item && b.what() instanceof AEItemKey replacement) {
                if (ChemicalHelper.getMaterialEntry(item.getItem()).tagPrefix() !=
                        ChemicalHelper.getMaterialEntry(replacement.getItem()).tagPrefix() ||
                        !item.toStack().getComponentsPatch().isEmpty() ||
                        !replacement.toStack().getComponentsPatch().isEmpty()) return false;
            } else if (!(a.what() instanceof AEFluidKey fluid && b.what() instanceof AEFluidKey replacement &&
                    from.hasProperty(PropertyKey.FLUID) && to.hasProperty(PropertyKey.FLUID) &&
                    fluid.getFluid() == from.getFluid() && replacement.getFluid() == to.getFluid())) return false;
        }
        return true;
    }

    private static List<GenericStack> convert(GTRecipe recipe, boolean input, List<GenericStack> requested) {
        var stacks = new ArrayList<GenericStack>();
        for (var cap : List.of(ItemRecipeCapability.CAP, FluidRecipeCapability.CAP)) {
            for (Content content : input ? recipe.getInputContents(cap) : recipe.getOutputContents(cap)) {
                // Non-consumable catalysts are supplied by the shared handler. Never promise random outputs to AE.
                if (content.chance() == 0 || !input && content.isChanced()) continue;
                if (input && content.isChanced()) return List.of();
                // A concrete input in an output-wildcard pattern can select any valid ingredient variant.
                if (!requested.isEmpty()) {
                    if (stacks.size() >= requested.size()) return List.of();
                    var choice = requested.get(stacks.size());
                    if (content.content() instanceof SizedIngredient item && choice.what() instanceof AEItemKey key &&
                            choice.amount() == item.count() && item.ingredient().test(key.toStack())) {
                        stacks.add(choice);
                    } else if (content.content() instanceof SizedFluidIngredient fluid &&
                            choice.what() instanceof AEFluidKey key && choice.amount() == fluid.amount() &&
                            fluid.ingredient().test(key.toStack(1))) {
                        stacks.add(choice);
                    } else return List.of();
                    continue;
                }
                if (content.content() instanceof SizedIngredient ingredient) {
                    var items = SizedIngredientExtensions.getItems(ingredient);
                    if (items.length == 0 || items[0].isEmpty()) return List.of();
                    stacks.add(new GenericStack(AEItemKey.of(items[0]), items[0].getCount()));
                } else if (content.content() instanceof SizedFluidIngredient ingredient) {
                    var fluids = SizedIngredientExtensions.getFluids(ingredient);
                    if (fluids.length == 0 || fluids[0].isEmpty()) return List.of();
                    stacks.add(new GenericStack(AEFluidKey.of(fluids[0]), fluids[0].getAmount()));
                } else return List.of();
            }
        }
        return stacks;
    }
}
