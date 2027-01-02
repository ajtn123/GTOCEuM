// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.item.TagPrefixItem;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.lang.ItemTooltips;
import dev.gtoceum.core.api.research.DataCrystal;
import dev.gtoceum.core.api.research.ResearchTag;
import dev.gtoceum.core.common.data.GTOMaterials;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class CoreClientEvents {
    private static final String ITEM_PREFIX = "item." + GtoceumCore.ID + ".";
    private static final String BLOCK_PREFIX = "block." + GtoceumCore.ID + ".";
    /** The items that the two catalogs of the quest book have a page for. */
    private static final TagKey<Item> MACHINES = TagKey.create(Registries.ITEM, GtoceumCore.id("catalog/machines"));
    private static final TagKey<Item> CIRCUITS = TagKey.create(Registries.ITEM, GtoceumCore.id("catalog/circuits"));

    private CoreClientEvents() {}

    @SubscribeEvent
    public static void transferCardTiers(net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent event) {
        if (!GtoceumCore.hasAE2Fork()) return;
        for (var card : dev.gtoceum.core.ae.CoreAE.SPEED_CARDS) {
            String number = java.util.List.of("II", "III", "IV", "V").get(card.get().transferTier() - 1);
            event.register(card.get(), (graphics, font, stack, x, y) -> {
                graphics.text(font, number, x, y, 0xffffe399, true);
                return true;
            });
        }
    }

    @SubscribeEvent
    public static void manaCellModels(net.neoforged.neoforge.client.event.RegisterBlockStateModels event) {
        if (GtoceumCore.hasAE2Fork()) ManaKeyRenderer.registerCells();
    }

    @SubscribeEvent
    public static void magicStorage(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        if (net.neoforged.fml.ModList.get().isLoaded("botania")) ManaPoolClient.renderers(event);
        if (net.neoforged.fml.ModList.get().isLoaded("ars_nouveau"))
            event.registerBlockEntityRenderer(dev.gtoceum.core.integration.magic.SourceJars.LARGE_LAURERIL_ENTITY.get(),
                    com.hollingsworth.arsnouveau.client.renderer.tile.LargeSourceJarRenderer::new);
    }

    @SubscribeEvent
    public static void manaPoolDyes(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.BlockTintSources event) {
        if (net.neoforged.fml.ModList.get().isLoaded("botania")) ManaPoolClient.dyes(event);
    }

    @SubscribeEvent
    public static void essenceColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.ItemTintSources event) {
        event.register(GtoceumCore.id("essence"), EssenceTint.CODEC);
    }

    @SubscribeEvent
    public static void manaPoolDisplays(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        if (net.neoforged.fml.ModList.get().isLoaded("botania")) ManaPoolClient.displays(event);
    }

    @SubscribeEvent
    public static void patternScreen(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        if (GtoceumCore.hasAE2Fork()) appeng.client.InitScreens.register(event,
                dev.gtoceum.core.ae.CoreAE.PREFERENCES.get(), PatternContentScreen::new,
                "/screens/gto_pattern_content.json");
    }

    @SubscribeEvent
    public static void monitors(appeng.client.api.renderer.parts.RegisterPartRendererEvent event) {
        event.register(dev.gtoceum.core.ae.ExchangeStorageMonitor.class, new appeng.client.renderer.part.MonitorRenderer());
    }

    @SubscribeEvent
    public static void leaveLevel(net.neoforged.neoforge.event.level.LevelEvent.Unload event) {
        if (event.getLevel().isClientSide() && net.neoforged.fml.ModList.get().isLoaded("corpse"))
            dev.gtoceum.core.integration.corpse.CorpsePreviews.clear();
    }

    @SubscribeEvent
    public static void setupSearch(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        if (net.neoforged.fml.ModList.get().isLoaded("ae2")) event.enqueueWork(TerminalSearch::register);
        if (GtoceumCore.hasAE2Fork()) event.enqueueWork(() -> {
            FacilityWaypoints.register();
            ManaKeyRenderer.register();
        });
    }

    @SubscribeEvent
    public static void mapButton(net.neoforged.neoforge.client.event.ScreenEvent.Init.Post event) {
        if (net.neoforged.fml.ModList.get().isLoaded("stellaris")) StarMapScreen.addButton(event);
        if (net.neoforged.fml.ModList.get().isLoaded("extendedae")) TagBrowser.install(event);
    }

    @SubscribeEvent
    public static void mapCommand(net.neoforged.neoforge.client.event.RegisterClientCommandsEvent event) {
        if (net.neoforged.fml.ModList.get().isLoaded("stellaris"))
            event.getDispatcher().register(net.minecraft.commands.Commands.literal("gto_starmap").executes(ctx -> {
                var client = net.minecraft.client.Minecraft.getInstance();
                client.schedule(() -> client.setScreen(new StarMapScreen()));
                return 1;
            }));
    }

    // Stellaris 2.0.12 registers its blender renderer on NeoForge but not the model layer. Without the layer every
    // resource reload fails, and Minecraft drops the selected resource packs.
    @SubscribeEvent
    public static void registerLayers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions event) {
        if (net.neoforged.fml.ModList.get().isLoaded("stellaris")) event.registerLayerDefinition(
                org.exodusstudio.stellaris.client.renderers.blender.BlenderBlockModel.LAYER_LOCATION,
                org.exodusstudio.stellaris.client.renderers.blender.BlenderBlockModel::createBodyLayer);
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void secondaryItemName(ItemTooltipEvent event) {
        if (!net.neoforged.fml.ModList.get().isLoaded("bilingualtooltips") || event.getItemStack().isEmpty()) return;
        var stack = event.getItemStack();
        var name = stack.getHoverName();
        if (!name.getSiblings().isEmpty() || name.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text
                && text.getArgs().length > 0) SecondaryNames.add(event.getToolTip(), name, stack.getItem().getDescriptionId());
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void secondaryFluidName(net.neoforged.neoforge.event.entity.player.FluidTooltipEvent event) {
        if (net.neoforged.fml.ModList.get().isLoaded("bilingualtooltips") && !event.getFluidStack().isEmpty())
            SecondaryNames.add(event.getToolTip(), event.getFluidStack().getHoverName(), null);
    }

    /**
     * Adds an item's summary line (its {@code <description id>.tooltip} text, as GTOCore does) and the lines in
     * {@link ItemTooltips}.
     */
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        var tooltip = event.getToolTip();
        String key = stack.getItem().getDescriptionId();
        // Several translations give a plate and its placeable pane the same name.
        if (stack.getItem() instanceof TagPrefixItem plate && plate.tagPrefix == TagPrefix.plate.value() &&
                (plate.material == GTMaterials.Glass.value() || plate.material == GTOMaterials.ChromaticGlass.value() ||
                        plate.material == GTOMaterials.ElfGlass.value() || plate.material == GTOMaterials.ManaGlass.value())) {
            tooltip.add(Math.min(1, tooltip.size()),
                    Component.translatable("gtoceum_core.building.glass_plate"));
        }
        if (key.startsWith(ITEM_PREFIX) || key.startsWith(BLOCK_PREFIX)) {
            long capacity = DataCrystal.capacity(stack);
            if (capacity > 0) {
                var data = DataCrystal.read(stack);
                var points = data != null && data.fits(stack) ? data.points() : null;
                tooltip.add(Component.translatable("gtoceum_core.research.capacity",
                        formatNumbers(points == null ? 0 : points.bytes()),
                                formatNumbers(capacity)).withStyle(ChatFormatting.AQUA));
                if (points != null) {
                    for (var tag : ResearchTag.values()) {
                        if (points.get(tag) > 0) tooltip.add(tag.describe(points.get(tag)));
                    }
                }
            }
            String summary = key + ".tooltip";
            if (I18n.exists(summary)) {
                tooltip.add(Math.min(1, tooltip.size()), Component.translatable(summary).withStyle(ChatFormatting.GRAY));
            }
        }
        for (var line : ItemTooltips.get(stack.getItem())) {
            tooltip.add(line.get());
        }
    }

    /** Says which catalog of the quest book has the item's stories and details. */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOW)
    public static void catalog(ItemTooltipEvent event) {
        if (!net.neoforged.fml.ModList.get().isLoaded("ftbquests")) return;
        var stack = event.getItemStack();
        String name = stack.is(MACHINES) ? "machines" : stack.is(CIRCUITS) ? "circuits" : null;
        if (name != null) event.getToolTip().add(
                Component.translatable("gtoceum_core.catalog." + name).withStyle(ChatFormatting.DARK_GRAY));
    }
}
