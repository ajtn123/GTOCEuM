// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry;

import dev.gtoceum.core.api.tooltip.MachineTips;
import dev.gtoceum.core.api.tooltip.TipRole;
import dev.gtoceum.core.api.tooltip.TipSource;
import dev.gtoceum.core.GtoceumCore;

import com.gregtechceu.gtceu.client.renderer.machine.DynamicRender;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.mui.factory.PanelFactory;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import com.gregtechceu.gtceu.api.registry.registrate.builder.MachineBuilder;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredHolder;

import dev.gtoceum.core.api.registry.model.MachineModel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * GTOLib's single-block machine builder, which GTOCore's machine definitions use, over GregTech Modern 8's. GTOLib is not
 * available, so the methods are written from their names and GTOCore's usage:
 * <ul>
 * <li>the renderer methods set GregTech Modern 8's models; a machine without one looks like GregTech's machine
 * hull;</li>
 * <li>{@code overclock} and {@code perfectOverclock} set GregTech's overclocks;</li>
 * <li>GTOLib's tooltip helpers do nothing. Tooltips given as components are kept.</li>
 * </ul>
 * Calls GTOCore makes that have no counterpart here are left out by the machine converter and listed in
 * docs/generated/left-out-machines.md.
 */
public final class GTOMachineBuilder {

    private final MachineBuilder<MachineDefinition, ?, ?> builder;
    private final List<Component> tooltips = new ArrayList<>();
    private final MachineTips tips = new MachineTips();
    private boolean hasModel;
    private Supplier<? extends DynamicRender<?, ?>> dynamicRender;

    public GTOMachineBuilder(MachineBuilder<MachineDefinition, ?, ?> builder) {
        this.builder = builder;
    }

    /** GregTech Modern 8's builder, for what this one does not cover. */
    public MachineBuilder<MachineDefinition, ?, ?> builder() {
        return builder;
    }

    // Names and tooltips

    public GTOMachineBuilder langValue(String name) {
        builder.langValue(name);
        return this;
    }

    /** GTOLib's datagen language helper. The core's language generator works from GTOCore's language files. */
    public GTOMachineBuilder genLang(String name) {
        return this;
    }

    public GTOMachineBuilder tooltips(Component... components) {
        tooltips.addAll(List.of(components));
        return this;
    }

    public GTOMachineBuilder tooltips(Supplier<List<Component>> components) {
        tooltips.addAll(components.get());
        return this;
    }

    /** Tooltips made when shown, as GregTech's tooltip helpers give them. */
    public GTOMachineBuilder lazyTooltips(Supplier<? extends Component>[] components) {
        builder.tooltips(components);
        return this;
    }

    public GTOMachineBuilder tips(Component... components) {
        return tooltips(components);
    }

    /** Tooltip lines and whole tooltips, laid out in sections. */
    public GTOMachineBuilder tips(TipSource... sources) {
        tips.add(sources);
        return this;
    }

    /** Lines made when shown, as GregTech's tooltip helpers give them. */
    public GTOMachineBuilder tips(Supplier<? extends Component>[] components) {
        builder.tooltips(components);
        return this;
    }

    /** A line of the tooltip language files. */
    public GTOMachineBuilder tip(TipRole role, String key) {
        return tips(layout -> layout.line(role, Component.translatable(key)));
    }

    public GTOMachineBuilder tooltipsKey(String key, Object... args) {
        tooltips.add(Component.translatable(key, args));
        return this;
    }

    public GTOMachineBuilder tooltipBuilder(BiConsumer<ItemStack, List<Component>> tooltipBuilder) {
        tips.add(tooltipBuilder);
        return this;
    }

    public GTOMachineBuilder notAllowSharedTooltips() {
        return this;
    }

    // Behaviour

    public GTOMachineBuilder tier(int tier) {
        builder.tier(tier);
        return this;
    }

    public GTOMachineBuilder workableInSpace() {
        return this;
    }

    public GTOMachineBuilder abilities(PartAbility... abilities) {
        builder.abilities(abilities);
        return this;
    }

    public GTOMachineBuilder allowCoverOnFront(boolean allow) {
        builder.allowCoverOnFront(allow);
        return this;
    }

    public GTOMachineBuilder shape(VoxelShape shape) {
        builder.shape(shape);
        return this;
    }

    public GTOMachineBuilder rotationState(RotationState state) {
        builder.rotationState(state);
        return this;
    }

    public GTOMachineBuilder nonYAxisRotation() {
        return rotationState(RotationState.NON_Y_AXIS);
    }

    public GTOMachineBuilder allRotation() {
        return rotationState(RotationState.ALL);
    }

    public GTOMachineBuilder noneRotation() {
        return rotationState(RotationState.NONE);
    }

    public GTOMachineBuilder ui(PanelFactory ui) {
        builder.ui(ui);
        return this;
    }

    // Recipes

    public GTOMachineBuilder recipeType(GTRecipeType type) {
        builder.recipeType(DeferredHolder.create(Registries.RECIPE_TYPE, type.id));
        return this;
    }

    public GTOMachineBuilder recipeType(DeferredHolder<RecipeType<?>, GTRecipeType> type) {
        builder.recipeType(type);
        return this;
    }

    @SafeVarargs
    public final GTOMachineBuilder recipeTypes(DeferredHolder<RecipeType<?>, GTRecipeType>... types) {
        builder.recipeTypes(types);
        return this;
    }

    public GTOMachineBuilder recipeTypes(GTRecipeType... types) {
        for (GTRecipeType type : types) recipeType(type);
        return this;
    }

    public GTOMachineBuilder recipeModifier(RecipeModifier modifier) {
        builder.recipeModifier(modifier);
        return this;
    }

    public GTOMachineBuilder recipeModifier(RecipeModifier modifier, boolean alwaysTryModifyRecipe) {
        builder.recipeModifier(modifier, alwaysTryModifyRecipe);
        return this;
    }

    public GTOMachineBuilder recipeModifiers(RecipeModifier... modifiers) {
        builder.recipeModifiers(modifiers);
        return this;
    }

    public GTOMachineBuilder noRecipeModifier() {
        builder.noRecipeModifier();
        return this;
    }

    public GTOMachineBuilder overclock() {
        return recipeModifier(GTRecipeModifiers.OC_NON_PERFECT);
    }

    public GTOMachineBuilder perfectOverclock() {
        return recipeModifier(GTRecipeModifiers.OC_PERFECT);
    }

    public GTOMachineBuilder addOutputLimit(RecipeCapability<?> capability, int limit) {
        builder.addOutputLimit(capability, limit);
        return this;
    }

    // Looks

    /** GTOCore's GregTech fork took a renderer; the stand-ins in {@code api.registry.model} give models. */
    public GTOMachineBuilder renderer(Supplier<? extends MachineModel> renderer) {
        hasModel = true;
        renderer.get().apply(builder);
        return this;
    }

    public GTOMachineBuilder overlayTieredHullRenderer(String name) {
        hasModel = true;
        // GregTech's own overlayTieredHullModel(name) needs the overlay model; GTOCore's are not shipped
        builder.model(MachineModel.overlayTieredHull(GtoceumCore.id("block/machine/part/" + name)));
        return this;
    }

    public GTOMachineBuilder tieredHullRenderer(Identifier model) {
        hasModel = true;
        builder.tieredHullModel(model);
        return this;
    }

    public GTOMachineBuilder workableTieredHullRenderer(Identifier overlays) {
        hasModel = true;
        builder.workableTieredHullModel(overlays);
        return this;
    }

    public GTOMachineBuilder blockProp(java.util.function.UnaryOperator<net.minecraft.world.level.block.state.BlockBehaviour.Properties> change) {
        builder.block().properties(change::apply).register();
        return this;
    }

    public GTOMachineBuilder workableCasingRenderer(Identifier casing, Identifier overlays) {
        hasModel = true;
        builder.workableCasingModel(casing, overlays);
        return this;
    }

    public GTOMachineBuilder workableCasingRenderer(Identifier casing, Identifier overlays, boolean tint) {
        return workableCasingRenderer(casing, overlays);
    }

    /** GTOCore's renderers are dynamic renders here, which {@link #dynamicRender} adds. */
    public GTOMachineBuilder hasTESR(boolean hasTESR) {
        return this;
    }

    /** Draws one of the effects of {@code client.effect.MachineEffect} around the machine. */
    public GTOMachineBuilder effect(String kind) {
        return dynamicRender(() -> dev.gtoceum.core.client.effect.MachineEffect.of(kind));
    }

    /** Adds a dynamic render to the machine's model. The supplier only runs when models are generated. */
    public GTOMachineBuilder dynamicRender(Supplier<? extends DynamicRender<?, ?>> render) {
        dynamicRender = render;
        return this;
    }

    public MachineEntry<MachineDefinition> register() {
        if (!hasModel) builder.model(MachineModel.overlayTieredHull(MachineModel.HULL));
        if (dynamicRender != null) {
            var render = dynamicRender;
            builder.hasBER(true);
            builder.model(builder.properties().model().andThen(model -> model.addDynamicRenderer(render::get)));
        }
        if (!tooltips.isEmpty()) builder.tooltips(tooltips);
        if (!tips.isEmpty()) builder.tooltipBuilder(tips);
        return builder.register();
    }
}
