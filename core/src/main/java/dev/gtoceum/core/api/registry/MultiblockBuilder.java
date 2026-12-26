// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry;

import com.gregtechceu.gtceu.client.renderer.machine.DynamicRender;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.multiblock.pattern.IBlockPattern;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifierList;
import com.gregtechceu.gtceu.api.registry.registrate.builder.MultiblockMachineBuilder;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.client.renderer.machine.DynamicRenderHelper;
import com.gregtechceu.gtceu.common.data.models.GTMachineModels;
import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredHolder;

import dev.gtoceum.core.api.tooltip.MachineTips;
import dev.gtoceum.core.api.tooltip.StatKind;
import dev.gtoceum.core.api.tooltip.TipRole;
import dev.gtoceum.core.api.tooltip.TipSource;
import dev.gtoceum.core.api.tooltip.Tips;
import dev.gtoceum.core.config.GTORules;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import dev.gtoceum.core.api.machine.multiblock.IOwnRecipeModifier;
import dev.gtoceum.core.api.machine.multiblock.IParallelMachine;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * GTOLib's multiblock builder, which GTOCore's machine definitions use, over GregTech Modern 8's. GTOLib is not
 * available, so the methods are written from their names and GTOCore's usage:
 * <ul>
 * <li>{@code structure} and {@code pattern} set the pattern, {@code block} the appearance block, and the renderer
 * methods GregTech Modern 8's models;</li>
 * <li>{@code overclock}, {@code perfectOverclock} and the parallelizable variants choose the recipe modifiers. Every
 * machine applies its own parallel limit ({@link IParallelMachine}); the parallelizable variants also take a
 * Parallel Hatch's. {@code overclock(modifier)} replaces the overclock with a machine-specific one;</li>
 * <li>GTOLib's tooltip helpers are not available. The ones for laser hatches, parallels, steam and lossless overclocks
 * show the core's own short texts. The module, multiplier, lossy overclock and part sharing helpers do nothing.</li>
 * </ul>
 * Calls GTOCore makes that have no counterpart here are left out by the machine converter and listed in
 * docs/generated/left-out-machines.md.
 */
public final class MultiblockBuilder {

    private final MultiblockMachineBuilder<?> builder;
    private final List<Component> tooltips = new ArrayList<>();
    private final MachineTips tips = new MachineTips();
    private boolean perfectTip;
    private RecipeModifier overclock = GTRecipeModifiers.OC_NON_PERFECT_SUBTICK;
    private RecipeModifier parallel = IParallelMachine.PARALLEL;
    private final List<RecipeModifier> extraModifiers = new ArrayList<>();
    private boolean noRecipeModifier;
    private boolean hasModel;
    private Supplier<? extends DynamicRender<?, ?>> dynamicRender;
    private Supplier<? extends Block> appearance;

    public MultiblockBuilder(MultiblockMachineBuilder<?> builder) {
        this.builder = builder;
        builder.rotationState(RotationState.NON_Y_AXIS);
    }

    /** GregTech Modern 8's builder, for what this one does not cover. */
    public MultiblockMachineBuilder<?> builder() {
        return builder;
    }

    // Names and tooltips

    public MultiblockBuilder langValue(String name) {
        builder.langValue(name);
        return this;
    }

    /** GTOLib's datagen language helper. The core's language generator works from the English names. */
    public MultiblockBuilder genLang(String name) {
        return this;
    }

    public MultiblockBuilder tooltips(Component... components) {
        tooltips.addAll(List.of(components));
        return this;
    }

    public MultiblockBuilder tooltips(Supplier<List<Component>> components) {
        tooltips.addAll(components.get());
        return this;
    }

    public MultiblockBuilder tooltipsSupplier(Supplier<List<Component>> components) {
        return tooltips(components);
    }

    /** Adds lines that are only made when the tooltip shows. */
    public MultiblockBuilder tooltipBuilder(BiConsumer<ItemStack, List<Component>> lines) {
        tips.add(lines);
        return this;
    }

    public MultiblockBuilder tooltipsComponent(Component component) {
        tooltips.add(component);
        return this;
    }

    public MultiblockBuilder tooltipsKey(String key, Object... args) {
        tooltips.add(Component.translatable(key, args));
        return this;
    }

    public MultiblockBuilder tips(Component... components) {
        return tooltips(components);
    }

    /** Tooltip lines and whole tooltips, laid out in sections. */
    public MultiblockBuilder tips(TipSource... sources) {
        tips.add(sources);
        return this;
    }

    /** Lines made when shown, as GregTech's tooltip helpers give them. */
    public MultiblockBuilder tips(Supplier<? extends Component>[] components) {
        builder.tooltips(components);
        return this;
    }

    /** A line of the tooltip language files. */
    public MultiblockBuilder tip(TipRole role, String key) {
        return tips(layout -> layout.line(role, Component.translatable(key)));
    }

    public MultiblockBuilder addRecipeTypeTooltips() {
        return this;
    }

    public MultiblockBuilder fromSourceTooltips(String source) {
        return tips(Tips.lore(Component.translatable("gtoceum_core.tip.source", source)));
    }

    public MultiblockBuilder moduleTooltips(PartAbility... abilities) {
        return this;
    }

    /** Shown when the machine does overclock without loss; some of these run on Modern's normal overclock. */
    public MultiblockBuilder perfectOCTooltips() {
        perfectTip = true;
        return this;
    }

    public MultiblockBuilder laserTooltips() {
        return tips(Tips.supported(Component.translatable("gtoceum_core.tip.laser")));
    }

    public MultiblockBuilder onlyLaserTooltips() {
        return tips(Tips.requirement(Component.translatable("gtoceum_core.tip.only_laser")));
    }

    public MultiblockBuilder multipleRecipesTooltips() {
        return tips(Tips.supported(Component.translatable("gtoceum_core.tip.cross_recipe")));
    }

    public MultiblockBuilder eutMultiplierTooltips(double multiplier) {
        return this;
    }

    public MultiblockBuilder durationMultiplierTooltips(double multiplier) {
        return this;
    }

    public MultiblockBuilder coilParallelTooltips() {
        return tips(Tips.bonus(Component.translatable("gtoceum_core.tip.coil_parallel")));
    }

    public MultiblockBuilder parallelizableTooltips() {
        return tips(Tips.supported(Component.translatable("gtceu.multiblock.parallelizable.tooltip")));
    }

    public MultiblockBuilder specialParallelizableTooltips() {
        return this;
    }

    public MultiblockBuilder notAllowSharedTooltips() {
        return this;
    }

    public MultiblockBuilder steamRuleTooltips() {
        return steamTips(GTORules.STEAM_PARALLELS.get(), GTORules.STEAM_DURATION.get());
    }

    private MultiblockBuilder steamTips(int parallels, double duration) {
        return tips(Tips.stat(StatKind.PARALLEL, parallels),
                Tips.stat(StatKind.TIME_MULTIPLIER, FormattingUtil.formatNumber2Places(duration) + "x"));
    }

    public MultiblockBuilder largeSteamRuleTooltips() {
        return steamTips(GTORules.LARGE_STEAM_PARALLELS.get(), GTORules.LARGE_STEAM_DURATION.get());
    }

    public MultiblockBuilder glassParallelTooltips() {
        return tips(Tips.bonus(Component.translatable("gtoceum_core.tip.glass_parallel")));
    }

    /** GTOLib's lossy overclock tooltip. The rule is not shown, as for the other tooltip helpers. */
    public MultiblockBuilder lossyOCTooltips() {
        return this;
    }

    // Behaviour

    public MultiblockBuilder tier(int tier) {
        builder.tier(tier);
        return this;
    }

    public MultiblockBuilder maxTier(int tier) {
        return this;
    }

    public MultiblockBuilder upgradable() {
        return this;
    }

    public MultiblockBuilder workableInSpace() {
        return this;
    }

    public MultiblockBuilder generator() {
        builder.generator(true);
        return this;
    }

    public MultiblockBuilder generator(boolean generator) {
        builder.generator(generator);
        return this;
    }

    public MultiblockBuilder allowCoverOnFront(boolean allow) {
        builder.allowCoverOnFront(allow);
        return this;
    }

    public MultiblockBuilder allowFlip(boolean allow) {
        builder.allowFlip(allow);
        return this;
    }

    public MultiblockBuilder shape(VoxelShape shape) {
        builder.shape(shape);
        return this;
    }

    public MultiblockBuilder abilities(PartAbility... abilities) {
        builder.abilities(abilities);
        return this;
    }

    public MultiblockBuilder nonYAxisRotation() {
        builder.rotationState(RotationState.NON_Y_AXIS);
        return this;
    }

    public MultiblockBuilder allRotation() {
        builder.rotationState(RotationState.ALL);
        return this;
    }

    /**
     * A controller that does not turn. GregTech Modern 8's multiblocks allow extended facing, which reads a property
     * a block without rotation does not have, so this also turns extended facing off.
     */
    public MultiblockBuilder noneRotation() {
        builder.rotationState(RotationState.NONE);
        builder.allowExtendedFacing(false);
        return this;
    }

    // Recipes

    public MultiblockBuilder recipeType(GTRecipeType type) {
        builder.recipeType(holder(type));
        return this;
    }

    public MultiblockBuilder recipeType(DeferredHolder<RecipeType<?>, GTRecipeType> type) {
        builder.recipeType(type);
        return this;
    }

    @SafeVarargs
    public final MultiblockBuilder recipeTypes(DeferredHolder<RecipeType<?>, GTRecipeType>... types) {
        builder.recipeTypes(types);
        return this;
    }

    public MultiblockBuilder recipeTypes(GTRecipeType... types) {
        for (GTRecipeType type : types) recipeType(type);
        return this;
    }

    private static DeferredHolder<RecipeType<?>, GTRecipeType> holder(GTRecipeType type) {
        return DeferredHolder.create(Registries.RECIPE_TYPE, type.id);
    }

    public MultiblockBuilder recipeModifier(RecipeModifier modifier) {
        extraModifiers.add(modifier);
        return this;
    }

    public MultiblockBuilder recipeModifiers(RecipeModifier... modifiers) {
        extraModifiers.addAll(List.of(modifiers));
        return this;
    }

    public MultiblockBuilder recoveryStacks(BiFunction<WorkableMultiblockMachine, GTRecipe, ItemStack> recovery) {
        builder.recipeRecovery(recovery);
        return this;
    }

    public MultiblockBuilder recoveryStaticItems(Supplier<? extends ItemLike> item) {
        return recoveryStacks((controller, recipe) -> new ItemStack(item.get()));
    }

    /** Keep recipe progress when the machine is waiting for a condition or a tick input. */
    public MultiblockBuilder regressWhenWaiting(boolean regress) {
        builder.regressWhenWaiting(regress);
        return this;
    }

    public MultiblockBuilder noRecipeModifier() {
        noRecipeModifier = true;
        return this;
    }

    public MultiblockBuilder overclock() {
        overclock = GTRecipeModifiers.OC_NON_PERFECT_SUBTICK;
        return this;
    }

    public MultiblockBuilder perfectOverclock() {
        overclock = GTRecipeModifiers.OC_PERFECT_SUBTICK;
        return this;
    }

    /**
     * Overclocks with the given modifier in place of GregTech's non-perfect overclock, for a modifier that applies a
     * machine's own bonus together with the overclock, as GregTech's cracker and pyrolyse oven modifiers do.
     */
    public MultiblockBuilder overclock(RecipeModifier modifier) {
        overclock = modifier;
        return this;
    }

    public MultiblockBuilder distillationLayers() {
        builder.partSorter(java.util.Comparator.comparingInt(part -> part.getBlockPos().getY()));
        return this;
    }

    /** Keep ordered input consumption aligned with the line, including rotated and flipped structures. */
    public MultiblockBuilder assemblyLine() {
        builder.partSorter(com.gregtechceu.gtceu.common.machine.multiblock.electric.AssemblyLineMachine::partSorter);
        builder.alwaysTryModifyRecipe(true);
        return parallelizableOverclock();
    }

    public MultiblockBuilder parallelizableOverclock() {
        parallel = IParallelMachine.PARALLEL_OR_HATCH;
        return overclock();
    }

    public MultiblockBuilder parallelizablePerfectOverclock() {
        parallel = IParallelMachine.PARALLEL_OR_HATCH;
        return perfectOverclock();
    }

    /** Recipes that use mana run in parallel but do not overclock, which the fork's overclocking sees to. */
    public MultiblockBuilder parallelizableManaOverclock() {
        return parallelizableOverclock();
    }

    /** Steam multiblocks do not overclock by voltage. The large ones do by their steam hatch, in their own modifier. */
    public MultiblockBuilder steamOverclock() {
        overclock = null;
        return this;
    }

    public MultiblockBuilder steamOverclock(int tier) {
        return steamOverclock();
    }

    // Structure and looks

    public MultiblockBuilder structure(Function<MultiblockMachineDefinition, IBlockPattern> structure) {
        builder.pattern(structure);
        return this;
    }

    public MultiblockBuilder pattern(Function<MultiblockMachineDefinition, IBlockPattern> pattern) {
        builder.pattern(pattern);
        return this;
    }

    public MultiblockBuilder block(Supplier<? extends Block> block) {
        appearance = block;
        builder.appearanceBlock(block);
        return this;
    }

    public MultiblockBuilder appearanceBlock(Supplier<? extends Block> block) {
        return block(block);
    }

    public MultiblockBuilder blockProp(java.util.function.UnaryOperator<net.minecraft.world.level.block.state.BlockBehaviour.Properties> change) {
        builder.block().properties(change::apply).register();
        return this;
    }

    public MultiblockBuilder workableCasingRenderer(Identifier casing, Identifier overlay) {
        hasModel = true;
        builder.workableCasingModel(casing, overlay);
        return this;
    }

    /** For casings with a different texture on each side. */
    public MultiblockBuilder sidedWorkableCasingRenderer(Identifier casing, Identifier overlay) {
        hasModel = true;
        builder.sidedWorkableCasingModel(casing, overlay);
        return this;
    }

    public MultiblockBuilder workableCasingRenderer(Identifier casing, Identifier overlay, boolean tint) {
        return workableCasingRenderer(casing, overlay);
    }

    public MultiblockBuilder workableTieredHullRenderer(Identifier overlay) {
        hasModel = true;
        builder.workableTieredHullModel(overlay);
        return this;
    }

    public MultiblockBuilder overlayTieredHullRenderer(String name) {
        hasModel = true;
        builder.overlayTieredHullModel(name);
        return this;
    }

    /** GTOCore's renderers are dynamic renders here, which {@link #dynamicRender} adds. */
    public MultiblockBuilder hasTESR(boolean hasTESR) {
        return this;
    }

    /** Draws one of the effects of {@code client.effect.MachineEffect} around the machine. */
    public MultiblockBuilder effect(String kind) {
        return dynamicRender(() -> dev.gtoceum.core.client.effect.MachineEffect.of(kind));
    }

    /** Shows GregTech's fusion ring; for {@code FusionReactorMachine}. */
    public MultiblockBuilder fusionRing() {
        return dynamicRender(DynamicRenderHelper::createFusionRingRender);
    }

    /** Shows GregTech's beams above an assembly line; for {@code AssemblyLineMachine}. */
    public MultiblockBuilder assemblyLineBeams() {
        return dynamicRender(DynamicRenderHelper::createAssemblyLineRender);
    }

    /** Shows the recipe's fluid in the machine's {@code RecordedFluid} cells. */
    public MultiblockBuilder recipeFluid() {
        return dynamicRender(DynamicRenderHelper::makeRecipeFluidAreaRender);
    }

    /** Adds a dynamic render to the machine's model. The supplier only runs when models are generated. */
    public MultiblockBuilder dynamicRender(Supplier<? extends DynamicRender<?, ?>> render) {
        dynamicRender = render;
        return this;
    }

    public MachineEntry<MultiblockMachineDefinition> register() {
        if (!hasModel && appearance != null) {
            // RecipeLogic writes this property on every status change even for a static fallback model.
            builder.modelProperty(GTMachineModelProperties.RECIPE_LOGIC_STATUS, RecipeLogic.Status.IDLE);
            // Without a model of its own the controller looks like its casing
            var casing = appearance;
            builder.model((context, provider, model) -> GTMachineModels.createBasicMachineModel(
                    BuiltInRegistries.BLOCK.getKey(casing.get()).withPrefix("block/"))
                    .configureModel(context, provider, model));
        }
        if (dynamicRender != null) {
            var render = dynamicRender;
            builder.hasBER(true);
            builder.model(builder.properties().model().andThen(model -> model.addDynamicRenderer(render::get)));
        }
        if (!tooltips.isEmpty()) builder.tooltips(tooltips);
        if (perfectTip && overclock == GTRecipeModifiers.OC_PERFECT_SUBTICK) {
            tips(Tips.supported(Component.translatable("gtceu.machine.perfect_oc")));
        }
        if (!tips.isEmpty()) builder.tooltipBuilder(tips);
        if (noRecipeModifier) {
            builder.noRecipeModifier();
        } else {
            List<RecipeModifier> modifiers = new ArrayList<>();
            modifiers.add(parallel);
            modifiers.addAll(extraModifiers);
            if (overclock != null) modifiers.add(overclock);
            modifiers.add(GTRecipeModifiers.BATCH_MODE);
            var list = new RecipeModifierList(modifiers.toArray(RecipeModifier[]::new));
            builder.recipeModifier((machine, recipe) -> machine instanceof IOwnRecipeModifier own ?
                    own.getOwnModifier(recipe) : list.getModifier(machine, recipe));
        }
        return builder.register();
    }
}
