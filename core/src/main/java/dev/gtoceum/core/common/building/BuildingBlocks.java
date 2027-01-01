// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.building;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.building.BuildingFamily.Entry;
import dev.gtoceum.core.common.building.BuildingFamily.Form;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.GlazedTerracottaBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.ArrayList;
import java.util.List;

public final class BuildingBlocks {
    private static final List<Entry> ENTRIES = new ArrayList<>();

    private BuildingBlocks() {}

    public static List<Entry> entries() {
        return List.copyOf(ENTRIES);
    }

    public static void init(IEventBus bus) {
        bus.addListener(GlassBlocks::configureMaterial);
        // Wait for Registrate and GT's material blocks. A Core-only run has fewer families than the pack.
        bus.addListener(EventPriority.LOWEST, BuildingBlocks::register);
        bus.addListener(BuildingBlocks::shelves);
        bus.addListener(BuildingSigns::entities);
    }

    private static void register(RegisterEvent event) {
        event.register(Registries.BLOCK, registry -> {
            var blocks = BuiltInRegistries.BLOCK;
            for (var family : BuildingFamily.load()) {
                if (!blocks.containsKey(family.source())) continue;
                var source = blocks.getValue(family.source());
                for (var form : family.forms()) {
                    var id = family.id(form);
                    var properties = properties(source, form).setId(ResourceKey.create(Registries.BLOCK, id));
                    var block = create(family, form, source, properties);
                    registry.register(id, block);
                    var entry = new Entry(family, form, id, source, block);
                    ENTRIES.add(entry);
                    if (form == Form.SIGN || form == Form.HANGING_SIGN) BuildingSigns.registerWall(entry, registry);
                }
            }
            GtoceumCore.LOGGER.info("Registered {} building blocks", ENTRIES.size());
        });
        event.register(Registries.ITEM, registry -> {
            for (var entry : ENTRIES) {
                var key = ResourceKey.create(Registries.ITEM, entry.id());
                var properties = new Item.Properties().setId(key).useBlockDescriptionPrefix();
                var form = entry.form();
                var slab = form == Form.VERTICAL_SLAB || form == Form.QUARTER_SLAB ? entry.family().woodenSlab() : null;
                registry.register(entry.id(), switch (form) {
                    case DOOR -> new DoubleHighBlockItem(entry.block(), properties);
                    case SIGN, HANGING_SIGN -> BuildingSigns.item(entry, properties);
                    default -> slab == null ? new BlockItem(entry.block(), properties)
                            : new WoodenSlabItem(entry.block(), properties, slab, form == Form.QUARTER_SLAB);
                });
            }
        });
        event.register(Registries.CREATIVE_MODE_TAB, registry -> registry.register(GtoceumCore.id("building"),
                CreativeModeTab.builder()
                        .title(Component.translatable("itemGroup.gtoceum_core.building"))
                        .icon(() -> ENTRIES.getFirst().block().asItem().getDefaultInstance())
                        .displayItems((parameters, output) -> ENTRIES.forEach(entry -> output.accept(entry.block())))
                        .build()));
    }

    private static void shelves(BlockEntityTypeAddBlocksEvent event) {
        Block[] shelves = ENTRIES.stream().filter(e -> e.form() == Form.SHELF).map(Entry::block).toArray(Block[]::new);
        if (shelves.length > 0) event.modify(BlockEntityType.SHELF, shelves);
    }

    /** Copy physical values from the representative state, not callbacks that expect e.g. an axis or a machine. */
    @SuppressWarnings("deprecation")
    private static Properties properties(Block base, Form form) {
        BlockState state = base.defaultBlockState();
        int light = state.getLightEmission();
        var p = Properties.of().mapColor(base.defaultMapColor()).sound(state.getSoundType())
                .strength(base.defaultDestroyTime(), base.getExplosionResistance())
                .friction(base.getFriction()).lightLevel(ignored -> light);
        if (state.ignitedByLava()) p.ignitedByLava();
        if (state.requiresCorrectToolForDrops()) p.requiresCorrectToolForDrops();
        if (!state.canOcclude() || form == Form.PILLAR || form == Form.PANE || form == Form.SHELF) p.noOcclusion();
        if (form == Form.WALL || form == Form.FENCE || form == Form.FENCE_GATE) p.forceSolidOn();
        if (form == Form.SHELF) p.sound(SoundType.SHELF);
        if (form == Form.PRESSURE_PLATE || form == Form.BUTTON) {
            p.noCollision().strength(0.5F).pushReaction(PushReaction.DESTROY);
        }
        return p;
    }

    private static Block create(BuildingFamily family, Form form, Block base, Properties p) {
        if (family.glass()) return GlassBlocks.shape(form, base, p);
        if (base instanceof WeatheringCopper copper) return CopperShapes.create(form, base, copper.getAge(), p);
        if (base == Blocks.REDSTONE_BLOCK) return redstone(form, p);
        var type = switch (family.name()) {
            case "iron", "netherite", "desh", "titanium", "novite" -> BlockSetType.IRON;
            case "gold" -> BlockSetType.GOLD;
            case "waxed_copper", "waxed_exposed_copper", "waxed_weathered_copper", "waxed_oxidized_copper" ->
                    BlockSetType.COPPER;
            default -> family.wood() ? BlockSetType.OAK : BlockSetType.STONE;
        };
        var source = base.defaultBlockState();
        return switch (form) {
            case BLOCK -> family.name().equals("glazed_terracotta") ? new GlazedTerracottaBlock(p)
                    : new BuildingFire.Full(source, p);
            case DOOR -> new DoorBlock(type, p.noOcclusion().strength(3).pushReaction(PushReaction.DESTROY));
            case TRAPDOOR -> new TrapDoorBlock(type, p.noOcclusion().strength(3));
            case SIGN, HANGING_SIGN -> BuildingSigns.create(family, form, p);
            case BARK, LOG, PILLAR -> new BuildingFire.Pillar(source, p);
            case STAIRS -> new BuildingFire.Stairs(source, p);
            case SLAB -> new BuildingFire.Slab(source, p);
            case VERTICAL_SLAB -> new BuildingFire.Vertical(source, p);
            case QUARTER_SLAB -> new QuarterSlabBlock(source, p);
            case WALL -> new BuildingFire.Wall(source, p);
            case FENCE -> new BuildingFire.Fence(source, p);
            case FENCE_GATE -> new BuildingFire.Gate(source, p);
            case BUTTON -> type == BlockSetType.COPPER ? new CopperShapes.CopperButton(p)
                    : new ButtonBlock(type, family.wood() ? 30 : 20, p);
            case PRESSURE_PLATE -> type == BlockSetType.COPPER ? new CopperShapes.CopperPlate(p)
                    : new PressurePlateBlock(type, p);
            case PANE -> throw new IllegalArgumentException("No glass source for " + family.name());
            case SHELF -> new BuildingFire.Shelf(source, p);
        };
    }

    // Match the weak, constant signal of a redstone block, including when the slab is doubled.
    private static Block redstone(Form form, Properties p) {
        p.isRedstoneConductor((state, level, pos) -> false);
        return switch (form) {
            case STAIRS -> new StairBlock(Blocks.REDSTONE_BLOCK.defaultBlockState(), p) {
                @Override protected boolean isSignalSource(BlockState state) { return true; }
                @Override protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) { return 15; }
            };
            case SLAB -> new SlabBlock(p) {
                @Override protected boolean isSignalSource(BlockState state) { return true; }
                @Override protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) { return 15; }
            };
            case VERTICAL_SLAB -> new VerticalSlabBlock(p) {
                @Override protected boolean isSignalSource(BlockState state) { return true; }
                @Override protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) { return 15; }
            };
            case QUARTER_SLAB -> new QuarterSlabBlock(Blocks.REDSTONE_BLOCK.defaultBlockState(), p) {
                @Override protected boolean isSignalSource(BlockState state) { return true; }
                @Override protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) { return 15; }
            };
            case WALL -> new BuildingWallBlock(p) {
                @Override protected boolean isSignalSource(BlockState state) { return true; }
                @Override protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) { return 15; }
            };
            default -> throw new IllegalArgumentException("Unsupported redstone shape " + form);
        };
    }
}
