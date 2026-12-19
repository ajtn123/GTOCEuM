// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef:
// src/main/java/com/gtocore/common/item/{AffixCanvas,ApothItem}.java and
// src/main/java/com/gtocore/data/record/{ApotheosisAffixRecord,EnchantmentRecord}.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - One affix essence and one enchantment essence item, which keep their affix or enchantment as a data component, in
//   place of an item for each one GTOCore lists. Every affix and enchantment in the game has an essence. An essence
//   without the component is GTOCore's "original" one.
// - The Affix Canvas keeps its affixes as a data component.
package dev.gtoceum.core.common.item;

import com.mojang.serialization.Codec;
import com.tterrag.registrate.util.entry.ItemEntry;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTOCreativeModeTabs;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

/** The power of one affix or enchantment, which the Primordial Reconstructor takes out of equipment and puts back. */
public final class EssenceItem extends Item {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GtoceumCore.ID);
    private static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> ESSENCE =
            COMPONENTS.registerComponentType("essence",
                    builder -> builder.persistent(Identifier.CODEC).networkSynchronized(Identifier.STREAM_CODEC));
    private static final DeferredHolder<DataComponentType<?>, DataComponentType<List<Identifier>>> AFFIXES =
            COMPONENTS.registerComponentType("affixes",
                    builder -> builder.persistent(Codec.list(Identifier.CODEC))
                            .networkSynchronized(Identifier.STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list())));

    static { REGISTRATE.creativeModeTab(GTOCreativeModeTabs.ITEM); }

    public static final ItemEntry<EssenceItem> AFFIX = essence("affix_essence", "affix.");
    public static final ItemEntry<EssenceItem> ENCHANTMENT = essence("enchantment_essence", "enchantment.");
    public static final ItemEntry<Canvas> CANVAS = REGISTRATE.item("affix_canvas", Canvas::new).register();

    private final boolean affix;

    private EssenceItem(Properties properties, boolean affix) {
        super(properties);
        this.affix = affix;
    }

    private static ItemEntry<EssenceItem> essence(String name, String kind) {
        return REGISTRATE.item(name, properties -> new EssenceItem(properties, kind.equals("affix.")))
                .properties(properties -> properties.stacksTo(16).rarity(Rarity.UNCOMMON)
                        .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true))
                .register();
    }

    public static void init(IEventBus bus) {
        COMPONENTS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() != GTOCreativeModeTabs.ITEM.getKey()) return;
            event.getParameters().holders().lookupOrThrow(Registries.ENCHANTMENT).listElementIds()
                    .forEach(key -> event.accept(of(ENCHANTMENT, key.identifier(), 1)));
            if (net.neoforged.fml.ModList.get().isLoaded("apotheosis"))
                dev.gtoceum.core.integration.apotheosis.Reconstruction.affixes()
                        .forEach(affix -> event.accept(of(AFFIX, affix, 1)));
        });
    }

    private static ItemStack of(ItemEntry<EssenceItem> essence, Identifier power, int count) {
        var stack = essence.asStack(count);
        stack.set(ESSENCE.get(), power);
        return stack;
    }

    public static ItemStack affix(Identifier affix, int count) { return of(AFFIX, affix, count); }

    public static ItemStack enchantment(Identifier enchantment, int count) { return of(ENCHANTMENT, enchantment, count); }

    /** For recipes. */
    public static ItemStack affix(String affix, int count) { return affix(Identifier.parse(affix), count); }

    public static ItemStack enchantment(String enchantment, int count) {
        return enchantment(Identifier.parse(enchantment), count);
    }

    /** The affix or enchantment an essence holds, or null for a blank one. */
    public static @Nullable Identifier power(ItemStack stack) { return stack.get(ESSENCE.get()); }

    public static ItemStack canvas(List<Identifier> affixes) {
        var stack = CANVAS.asStack();
        if (affixes.isEmpty()) return stack;
        stack.set(AFFIXES.get(), List.copyOf(affixes));
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        return stack;
    }

    /** The affixes on an Affix Canvas. */
    public static List<Identifier> affixes(ItemStack canvas) { return canvas.getOrDefault(AFFIXES.get(), List.of()); }

    /** A colour made from the ID, as GTOCore's is: bright enough to tell the layers apart. */
    public static int color(ItemStack stack) {
        var power = power(stack);
        if (power == null) return 0xFFFFFFFF;
        int hash = power.toString().hashCode();
        return 0xFF000000 | Math.max(hash >> 16 & 0xFF, 0x30) << 16 | Math.max(hash >> 8 & 0xFF, 0x30) << 8 |
                Math.max(hash & 0xFF, 0x30);
    }

    @Override
    public Component getName(ItemStack stack) {
        var power = power(stack);
        if (power == null) return super.getName(stack);
        // Apotheosis names an affix by its whole ID, and the game names an enchantment by its language key.
        var name = Component.translatable(affix ? "affix." + power : power.toLanguageKey("enchantment"));
        return Component.translatable("gtoceum_core.essence", super.getName(stack), name);
    }

    /** Holds up to three affixes to put on equipment. */
    public static final class Canvas extends Item {
        private Canvas(Properties properties) { super(properties); }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                    Consumer<Component> tooltip, TooltipFlag flag) {
            for (var affix : affixes(stack)) tooltip.accept(Component.translatable("affix." + affix).append(" · ")
                    .append(Component.translatable("affix." + affix + ".suffix"))
                    .withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
        }
    }
}
