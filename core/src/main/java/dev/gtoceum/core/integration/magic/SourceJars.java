// SPDX-License-Identifier: MIT
// The capacities follow GTOCore's Laureril source jars.
package dev.gtoceum.core.integration.magic;

import com.hollingsworth.arsnouveau.common.block.LargeSourceJar;
import com.hollingsworth.arsnouveau.common.block.SourceJar;
import com.hollingsworth.arsnouveau.common.block.TickableModBlock;
import com.hollingsworth.arsnouveau.common.block.tile.LargeSourceJarTile;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.common.items.LargeSourceJarItem;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTOCreativeModeTabs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Ars Nouveau's Source jars with eight times the capacity. Loaded only with Ars Nouveau installed. */
public final class SourceJars {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GtoceumCore.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GtoceumCore.ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GtoceumCore.ID);

    public static final int CAPACITY = 80_000;
    /** The Source of one 3×3×3 unit. */
    public static final long LARGE_CAPACITY = 8 * LargeSourceJar.UNIT_CAPACITY;

    public static final DeferredBlock<Jar> LAURERIL = BLOCKS.register("standard_laureril_source_jar",
            id -> new Jar(ResourceKey.create(Registries.BLOCK, id)));
    public static final DeferredBlock<Large> LARGE_LAURERIL = BLOCKS.register("large_laureril_source_jar",
            id -> new Large(ResourceKey.create(Registries.BLOCK, id)));
    public static final Supplier<BlockEntityType<JarTile>> LAURERIL_ENTITY = ENTITIES.register("standard_laureril_source_jar",
            () -> new BlockEntityType<>(JarTile::new, LAURERIL.get()));
    public static final Supplier<BlockEntityType<LargeTile>> LARGE_LAURERIL_ENTITY = ENTITIES.register("large_laureril_source_jar",
            () -> new BlockEntityType<>(LargeTile::new, LARGE_LAURERIL.get()));

    private SourceJars() {}

    public static void register(IEventBus bus) {
        ITEMS.registerItem("standard_laureril_source_jar", p -> BlockRegistry.sourceJarItem(LAURERIL.get(), p));
        ITEMS.registerItem("large_laureril_source_jar", p -> new LargeSourceJarItem(LARGE_LAURERIL.get(), p));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(SourceJars::capabilities);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == GTOCreativeModeTabs.BLOCK.getKey()) ITEMS.getEntries().forEach(item -> event.accept(item.get()));
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityRegistry.SOURCE_CAPABILITY, LAURERIL_ENTITY.get(), (jar, side) -> jar.getSourceStorage());
        event.registerBlock(CapabilityRegistry.SOURCE_CAPABILITY, (level, pos, state, tile, side) -> {
            var core = LargeSourceJarTile.coreAt(level, LargeSourceJar.corePos(state, pos));
            return core == null ? null : core.getSourceCapability();
        }, LARGE_LAURERIL.get());
    }

    public static final class Jar extends SourceJar {
        private Jar(ResourceKey<Block> id) {
            super(TickableModBlock.defaultProperties().noOcclusion().setId(id), id.identifier().getPath());
        }

        @Override
        public int capacity() {
            return CAPACITY;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new JarTile(pos, state);
        }
    }

    public static final class JarTile extends SourceJarTile {
        public JarTile(BlockPos pos, BlockState state) {
            super(LAURERIL_ENTITY.get(), pos, state);
        }
    }

    public static final class Large extends LargeSourceJar {
        private Large(ResourceKey<Block> id) {
            super(id, LARGE_CAPACITY);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return isCore(state) ? new LargeTile(pos, state) : null;
        }
    }

    public static final class LargeTile extends LargeSourceJarTile {
        public LargeTile(BlockPos pos, BlockState state) {
            super(LARGE_LAURERIL_ENTITY.get(), pos, state);
        }
    }
}
