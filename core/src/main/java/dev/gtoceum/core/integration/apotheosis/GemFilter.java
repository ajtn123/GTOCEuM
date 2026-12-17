// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/integration/apotheosis/ApotheosisGemFilter.java and data/recipe/classified/Vanilla.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the installed gem purity component, a GT filter component, and one non-consuming sample slot.

package dev.gtoceum.core.integration.apotheosis;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.GuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.value.sync.BooleanSyncValue;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.value.sync.PhantomItemSlotSyncHandler;
import brachy.modularui.widgets.ButtonWidget;
import brachy.modularui.widgets.ToggleButton;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.slot.ModularSlot;
import brachy.modularui.widgets.slot.PhantomItemSlot;
import com.gregtechceu.gtceu.api.cover.filter.Filter;
import com.gregtechceu.gtceu.api.data.chemical.material.stack.MaterialEntry;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.item.ComponentItem;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.common.data.GTCovers;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.item.behavior.CoverPlaceBehavior;
import com.gregtechceu.gtceu.common.item.behavior.FilterBehaviour;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tterrag.registrate.util.entry.ItemEntry;
import dev.gtoceum.core.CoreRegistration;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.recipe.CoreRecipes;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.shadowsoffire.apotheosis.socket.gem.GemItem;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Objects;
import java.util.Optional;

public final class GemFilter extends Filter<ItemStack> {
    public static final Codec<GemFilter> CODEC = RecordCodecBuilder.create(i -> i.group(
            Identifier.CODEC.optionalFieldOf("gem").forGetter(f -> Optional.ofNullable(f.gem)),
            Purity.CODEC.optionalFieldOf("purity").forGetter(f -> Optional.ofNullable(f.purity)),
            Codec.BOOL.optionalFieldOf("exclude", false).forGetter(f -> f.exclude)
    ).apply(i, (gem, purity, exclude) -> new GemFilter(gem.orElse(null), purity.orElse(null), exclude)));

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GtoceumCore.ID);
    private static final String ID = "gem_item_filter";
    private static final DeferredHolder<DataComponentType<?>, DataComponentType<GemFilter>> FILTER = COMPONENTS.registerComponentType(ID,
                    builder -> builder.persistent(CODEC));
    public static final ItemEntry<ComponentItem> ITEM = CoreRegistration.REGISTRATE.item(ID, ComponentItem::new)
            .onRegister(item -> item.attachComponents(new FilterBehaviour<>(ItemStack.class,
                    () -> new GemFilter(null, null, false), FILTER), new CoverPlaceBehavior(GTCovers.ITEM_FILTER)))
            .register();

    public static void register(IEventBus bus) { COMPONENTS.register(bus); }

    public static void recipes() {
        VanillaRecipeHelper.addShapedRecipe(CoreRecipes.output(), CoreRecipes.id(ID), ITEM.asStack(),
                "AAA", "ABA", "AAA", 'A', new MaterialEntry(TagPrefix.foil, GTOMaterials.Livingsteel),
                'B', new MaterialEntry(TagPrefix.plate, GTMaterials.Steel));
        VanillaRecipeHelper.addShapelessRecipe(CoreRecipes.output(), CoreRecipes.id("reset_" + ID), ITEM.asStack(),
                ITEM.asItem());
    }

    private Identifier gem;
    private Purity purity;
    private boolean exclude;

    public GemFilter(Identifier gem, Purity purity, boolean exclude) {
        this.gem = gem;
        this.purity = purity;
        this.exclude = exclude;
    }

    @Override public boolean test(ItemStack stack) {
        var holder = GemItem.getGem(stack);
        boolean matches = stack.getItem() instanceof GemItem && holder.isBound()
                && (gem == null || gem.equals(holder.getId())) && (purity == null || GemItem.getPurity(stack) == purity);
        return exclude != matches;
    }

    @Override public GemFilter createCopy() { return new GemFilter(gem, purity, exclude); }

    @Override public boolean equals(Object o) {
        return o instanceof GemFilter filter && Objects.equals(filter.gem, gem) &&
                filter.purity == purity && filter.exclude == exclude;
    }

    @Override public int hashCode() { return Objects.hash(gem, purity, exclude); }

    private void grade(int value) {
        if (value < 0 || value > Purity.values().length) return;
        purity = value == 0 ? null : Purity.values()[value - 1];
        updateAndSaveFilter();
    }

    @Override public Flow getFilterUI(GuiData data, PanelSyncManager sync, UISettings settings) {
        var slot = new CustomItemStackHandler(1) {
            @Override public boolean isItemValid(int index, ItemStack stack) {
                return stack.getItem() instanceof GemItem && GemItem.getGem(stack).isBound();
            }

            @Override public void setStackInSlot(int index, ItemStack stack) {
                if (!stack.isEmpty() && !isItemValid(index, stack)) return;
                super.setStackInSlot(index, stack.copyWithCount(1));
            }

            @Override public void onContentsChanged(int index) {
                var stack = getStackInSlot(index);
                gem = stack.isEmpty() ? null : GemItem.getGem(stack).getId();
                updateAndSaveFilter();
            }
        };
        if (gem != null) {
            var type = GemRegistry.INSTANCE.holder(gem);
            if (type.isBound()) slot.setStackInSlotNoCallback(0, type.get().toStack(type.get().getMinPurity()));
        }
        var grade = new IntSyncValue(() -> purity == null ? 0 : purity.ordinal() + 1, this::grade).allowC2S();
        sync.syncValue("purity", grade);
        var reverse = new BooleanSyncValue(() -> exclude, value -> {
            exclude = value;
            updateAndSaveFilter();
        }).allowC2S();
        return Flow.col().width(162).coverChildrenHeight().childPadding(4)
                .child(Flow.row().coverChildren()
                        .child(new PhantomItemSlot().size(18).syncHandler(new PhantomItemSlotSyncHandler(
                                new ModularSlot(slot, 0).accessibility(true, false))))
                        .child(Text.lang("gtoceum_core.gems.sample").asWidget().marginLeft(4).verticalCenter()))
                .child(new ButtonWidget<>().size(162, 18)
                        .overlay(Text.dynamic(() -> purity == null ? Component.translatable("gtoceum_core.gems.any")
                                : purity.toComponent()))
                        .onMousePressed((context, button) -> {
                            grade.setIntValue(Math.floorMod(grade.getIntValue() + (button == 1 ? -1 : 1),
                                    Purity.values().length + 1));
                            return true;
                        }))
                .child(Flow.row().coverChildren().child(new ToggleButton().size(16).value(reverse))
                        .child(Text.lang("gtoceum_core.gems.exclude").asWidget().marginLeft(4).verticalCenter()));
    }
}
