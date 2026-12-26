// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import appeng.api.AECapabilities;
import appeng.api.features.GridLinkables;
import appeng.api.networking.InterdimensionalLinkEvent;
import appeng.api.networking.WirelessTerminalAccessEvent;
import appeng.api.stacks.GenericStack;
import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.items.materials.StorageComponentItem;
import appeng.items.parts.PartItem;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.items.tools.powered.powersink.PoweredItemCapabilities;
import cc.aoii.mineralogy.gto.AncientDeposit;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredBlock;

public final class CoreAE {
    private static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, GtoceumCore.ID);
    public static final Supplier<net.minecraft.world.inventory.MenuType<PatternContentMenu>> PREFERENCES =
            MENUS.register("pattern_content", id -> appeng.menu.implementations.MenuTypeBuilder
                    .create(PatternContentMenu::new, PatternContentTerminal.class)
                    .withMenuTitle(PatternContentTerminal::getName).buildUnregistered(id));
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GtoceumCore.ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GtoceumCore.ID);
    private static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, GtoceumCore.ID);
    public static net.minecraft.world.level.block.Block ancientReactor() { return REACTOR.get(); }

    static final DeferredBlock<AncientWorld.Reactor> REACTOR = BLOCKS.registerBlock("ancient_reactor_core",
            AncientWorld.Reactor::new, () -> BlockBehaviour.Properties.of().strength(5, 10));
    static final Supplier<AncientWorld.Reactor> RETURN = BLOCKS.registerBlock("ancient_return_anchor",
            AncientWorld.Reactor::new, () -> BlockBehaviour.Properties.of().strength(5, 1200).noLootTable());
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GtoceumCore.ID);

    public static final Supplier<IssueTerminal> ISSUE_TERMINAL = ITEMS.registerItem("gregtech_terminal",
            p -> new IssueTerminal(p.stacksTo(1)));
    public static final Supplier<PartItem<ExchangeStorageMonitor>> MONITOR = ITEMS.registerItem("exchange_storage_monitor",
            p -> new PartItem<>(p, ExchangeStorageMonitor.class, ExchangeStorageMonitor::new));
    public static final Supplier<PartItem<PatternContentTerminal>> CONTENT = ITEMS.registerItem("me_pattern_content_sort_machine",
            p -> new PartItem<>(p, PatternContentTerminal.class, PatternContentTerminal::new));
    static final List<Supplier<PartItem<TieredInterface.Part>>> INTERFACE_PARTS = new ArrayList<>();
    public static final Supplier<PartItem<DualTerminal>> DUAL = ITEMS.registerItem("me_2in1_terminal",
            p -> new PartItem<>(p, DualTerminal.class, DualTerminal::new));
    public static final Supplier<WirelessTerminalItem> WIRELESS = ITEMS.registerItem("wireless_facility_terminal",
            p -> hasWirelessPages() ? WirelessPages.create(p) : new WirelessFacility(p.stacksTo(1)));

    public static final Supplier<Item> DRIVE = ITEMS.registerSimpleItem("me_disk", () -> new Item.Properties().stacksTo(1));
    public static final Supplier<Item> PICKUP = ITEMS.registerItem("cell_pickup_card", Upgrades::createUpgradeCardItem);
    public static final Supplier<Item> MAGNET = ITEMS.registerItem("cell_magnet_card", Upgrades::createUpgradeCardItem);
    public static final Supplier<Item> RESTOCK = ITEMS.registerItem("cell_restock_card", Upgrades::createUpgradeCardItem);
    public static final Supplier<Item> DEPOSIT = ITEMS.registerItem("cell_deposit_card", Upgrades::createUpgradeCardItem);
    public static final Supplier<Item> CONFIGURATOR = ITEMS.registerItem("me_wireless_machine_configurator",
            p -> new Item(p.stacksTo(1)));
    public static final Supplier<Item> WILDCARD = ITEMS.registerSimpleItem("pattern_wildcard");
    public static final List<Supplier<AccelerationCard>> SPEED_CARDS = new ArrayList<>();
    static final List<DeferredBlock<TieredInterface>> INTERFACES = new ArrayList<>();
    static final List<Supplier<BlockEntityType<appeng.blockentity.misc.InterfaceBlockEntity>>> INTERFACE_TYPES = new ArrayList<>();
    static final List<Supplier<? extends net.minecraft.world.level.block.Block>> CORES = new ArrayList<>();
    public static final List<Supplier<? extends net.minecraft.world.level.block.Block>> STORAGE = new ArrayList<>();
    public static final Supplier<Item> MARKER = ITEMS.registerItem("tesseract_target_marker",
            p -> new TargetMarker(p.stacksTo(1)));

    public static final Supplier<NetworkBlock> CPU = machine("crafting_cpu_interface");
    public static final Supplier<NetworkBlock> DISK = machine("me_disk_box");
    public static final Supplier<NetworkBlock> ARRAY = machine("me_disk_storage");
    public static final Supplier<NetworkBlock> ACCESS = machine("me_storage_access_hatch");
    public static final Supplier<NetworkBlock> ROUTER = machine("advanced_tesseract");
    public static final Supplier<NetworkBlock> SECURITY = machine("me_wireless_access_control");
    public static final Supplier<NetworkBlock> QUEST = net.neoforged.fml.ModList.get().isLoaded("ftbquests")
            ? machine("quest_ae_detector") : null;
    public static final Supplier<NetworkBlock> SUPER = machine("me_super_computer_core");
    public static final Supplier<BlockEntityType<NetworkMachine>> MACHINE = ENTITIES.register("me_machine", () -> {
        var blocks = new ArrayList<>(List.of(CPU.get(), DISK.get(), ARRAY.get(), ACCESS.get(), ROUTER.get(),
                SECURITY.get(), SUPER.get()));
        if (QUEST != null) blocks.add(QUEST.get());
        var type = new BlockEntityType<>(NetworkMachine::new, blocks.toArray(NetworkBlock[]::new));
        for (var block : blocks) {
            block.setBlockEntity(NetworkMachine.class, type, null, NetworkMachine::tick);
        }
        return type;
    });

    static boolean hasWirelessPages() {
        return net.neoforged.fml.ModList.get().isLoaded("ae2wtlib");
    }

    private static Supplier<NetworkBlock> machine(String name) {
        var block = BLOCKS.registerBlock(name, NetworkBlock::new, () -> BlockBehaviour.Properties.of().strength(3));
        ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    private static void replacer(String id, String target, boolean patterns) {
        ITEMS.registerItem(id, p -> new MachineReplacer(p, () -> MEHatches.block(target), patterns));
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(GtoceumCore.ID, path);
    }

    public static void register(IEventBus bus) {
        appeng.api.config.PowerUnit.setFePerEu(() -> com.gregtechceu.gtceu.api.capability.compat.FeCompat.ratio(false));
        // The upstream AE2 fallback does not register the brushable block or our two feature types.
        bus.addListener((AddPackFindersEvent event) -> event.addPackFinders(id("ae_progression"),
                PackType.SERVER_DATA, Component.literal("GTOCEuM AE2"), PackSource.BUILT_IN, true, Pack.Position.TOP));
        bus.addListener(cc.aoii.mineralogy.gto.VeinPack.ANCIENT_WORLD::add);
        FEATURES.register("ancient_certus", () -> AncientDeposit.certus(AncientWorld.DIMENSION,
                () -> AEBlocks.SUSPICIOUS_SKY_STONE.block()));
        FEATURES.register("ancient_sky_stone", () -> AncientDeposit.skyStone(AncientWorld.DIMENSION,
                () -> AEBlocks.SKY_STONE_BLOCK.block()));
        FEATURES.register(bus);
        ITEMS.registerSimpleBlockItem(REACTOR);
        for (String suffix : List.of("ii", "iii", "iv", "v")) {
            int index = INTERFACES.size();
            SPEED_CARDS.add(ITEMS.registerItem("speed_card_" + suffix, p -> new AccelerationCard(p, index + 1)));
            String name = "me_interface_" + suffix;
            var block = BLOCKS.registerBlock(name, p -> new TieredInterface(p, index), BlockBehaviour.Properties::of);
            ITEMS.registerSimpleBlockItem(block);
            INTERFACES.add(block);
            INTERFACE_PARTS.add(ITEMS.registerItem(name + "_part",
                    p -> new PartItem<>(p, TieredInterface.Part.class, item -> new TieredInterface.Part(item, index))));
            INTERFACE_TYPES.add(ENTITIES.register(name, () -> {
                var type = new BlockEntityType<appeng.blockentity.misc.InterfaceBlockEntity>(
                        (pos, state) -> new TieredInterface.Entity(INTERFACE_TYPES.get(index).get(), pos, state), block.get());
                block.get().setBlockEntity(appeng.blockentity.misc.InterfaceBlockEntity.class, type, null, null);
                appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(type, block.get().asItem());
                return type;
            }));
        }
        for (int tier = 1; tier <= 5; tier++) {
            var block = BLOCKS.registerSimpleBlock("t" + tier + "_crafting_storage_core",
                    () -> BlockBehaviour.Properties.of().strength(3));
            ITEMS.registerSimpleBlockItem(block);
            CORES.add(block);
            var storage = BLOCKS.registerSimpleBlock("t" + tier + "_me_storage_core",
                    () -> BlockBehaviour.Properties.of().strength(3));
            ITEMS.registerSimpleBlockItem(storage);
            STORAGE.add(storage);
        }
        for (int size : new int[] {1, 4, 16, 64, 256}) {
            ITEMS.registerItem("cell_component_" + size + "m", p -> new StorageComponentItem(p, size * 1024));
        }
        if (net.neoforged.fml.ModList.get().isLoaded("extendedae")) InfinityCells.register(ITEMS);
        replacer("me_storage_access_hatch_replacer", "me_storage_access_hatch", false);
        replacer("me_bigint_storage_access_hatch_replacer", "me_big_storage_access_hatch", false);
        replacer("me_io_port_storage_access_hatch_replacer", "me_io_storage_access_hatch", false);
        replacer("ex_pattern_buffer_upgrader", "me_extend_pattern_buffer_v2", true);
        replacer("ex_pattern_buffer_ultra_upgrader", "me_extend_pattern_buffer_ultra_v2", true);
        MENUS.register(bus);
        ManaAE.register(bus, ITEMS);
        ITEMS.register(bus);
        BLOCKS.register(bus);
        ENTITIES.register(bus);
        PatternHatches.register();
        MEHatches.register();
        if (net.neoforged.fml.ModList.get().isLoaded("ae2importexportcard")) CardJobs.register();
        // AE2 finalizes key bindings before the deferred common setup queue runs.
        appeng.api.features.HotkeyAction.register(PortableSupply::deposit, "gto_cell_deposit");
        bus.addListener(CoreAE::setup);
        bus.addListener(AccelerationCard::register);
        bus.addListener(CoreAE::capabilities);
        bus.addListener(ExtendedProviders::blocks);
        bus.addListener(ExtendedProviders::parts);
        bus.addListener((appeng.api.parts.RegisterPartCapabilitiesEvent event) -> {
            event.register(AECapabilities.GENERIC_INTERNAL_INV, (part, ctx) -> part.getInterfaceLogic().getStorage(), TieredInterface.Part.class);
            event.register(AECapabilities.ME_STORAGE, (part, ctx) -> part.getInterfaceLogic().getInventory(), TieredInterface.Part.class);
            event.register(AECapabilities.ME_STORAGE_INSERT, (part, ctx) -> part.getInterfaceLogic().getInsertInventory(), TieredInterface.Part.class);
        });
        appeng.api.networking.GridServices.register(PatternPreferences.class, PatternPreferences.class);
        bus.addListener(CoreAE::creative);
        bus.addListener(TerminalAction::register);
        NeoForge.EVENT_BUS.addListener(CoreAE::wirelessAccess);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.TagsUpdatedEvent event) -> TagSelection.tagGeneration++);
        NeoForge.EVENT_BUS.addListener((InterdimensionalLinkEvent event) -> {
            if (NetworkMachine.stormBetween(event.first(), event.second())) event.block();
        });
        if (net.neoforged.fml.loading.FMLEnvironment.getDist().isClient()) TerminalButtons.init();
    }

    public static void recipes() {
        GeneratedAERecipes.init();
        PortableSupply.recipes();
        AEProgression.add();
    }

    private static void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == dev.gtoceum.core.common.data.GTOCreativeModeTabs.MACHINE.getKey()) {
            ITEMS.getEntries().forEach(item -> event.accept(item.get()));
        }
    }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            PortableSupply.setup();
            PatternPreferences.install();
            for (var part : INTERFACE_PARTS) {
                Upgrades.add(AEItems.CRAFTING_CARD, part.get(), 1);
                Upgrades.add(AEItems.FUZZY_CARD, part.get(), 1);
            }
            GridLinkables.register(WIRELESS.get(), WirelessTerminalItem.LINKABLE_HANDLER);
            for (var block : INTERFACES) {
                Upgrades.add(AEItems.CRAFTING_CARD, block.get(), 1);
                Upgrades.add(AEItems.FUZZY_CARD, block.get(), 1);
            }
            if (Upgrades.getMaxInstallable(AEItems.ENERGY_CARD.asItem(), WIRELESS.get()) == 0) {
                Upgrades.add(AEItems.ENERGY_CARD, WIRELESS.get(), 2);
            }
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        for (var entry : INTERFACE_TYPES) {
            var type = entry.get();
            event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, type, (tile, side) -> tile);
            event.registerBlockEntity(AECapabilities.GENERIC_INTERNAL_INV, type, (tile, side) -> tile.getStorage());
            event.registerBlockEntity(AECapabilities.ME_STORAGE, type, (tile, side) -> tile.getInterfaceLogic().getInventory());
            event.registerBlockEntity(AECapabilities.ME_STORAGE_INSERT, type, (tile, side) -> tile.getInterfaceLogic().getInsertInventory());
        }
        event.registerItem(Capabilities.Energy.ITEM,
                (stack, access) -> new PoweredItemCapabilities(access, WIRELESS.get(), WIRELESS.get()), WIRELESS.get());
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, MACHINE.get(),
                (machine, context) -> machine.networked() ? machine : null);
        event.registerBlockEntity(AECapabilities.PATTERN_PROVIDER_TARGETS, MACHINE.get(),
                (machine, side) -> machine.router == null ? null : machine.router::destinations);
        event.registerBlockEntity(Capabilities.Item.BLOCK, MACHINE.get(),
                (machine, side) -> machine.router == null ? null : machine.router.handler(Capabilities.Item.BLOCK));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, MACHINE.get(),
                (machine, side) -> machine.router == null ? null : machine.router.handler(Capabilities.Fluid.BLOCK));
    }

    private static void wirelessAccess(WirelessTerminalAccessEvent event) {
        var grid = event.getGrid();
        var player = event.getPlayer();
        if (NetworkMachine.stormBetween(player.level(), grid.getPivot().getLevel())) {
            event.deny(Component.translatable("gtoceum_core.ae.storm"));
            return;
        }
        if (!permitsRemoteAccess(grid, player)) event.deny(Component.translatable("gtoceum_core.ae.denied"));
    }

    public static boolean permitsRemoteAccess(appeng.api.networking.IGrid grid,
                                              net.minecraft.server.level.ServerPlayer player) {
        for (var machine : grid.getMachines(NetworkMachine.class))
            if (machine.isSecurity() && !machine.authorized(player)) return false;
        return true;
    }
}
