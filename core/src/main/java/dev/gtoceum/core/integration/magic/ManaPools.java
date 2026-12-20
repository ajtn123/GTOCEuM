// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTOCreativeModeTabs;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.common.block.block_entity.mana.ManaPoolBlockEntity;

import java.util.List;
import java.util.function.Supplier;

/** GTO's mana pools. Loaded only with Botania installed. */
public final class ManaPools {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GtoceumCore.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GtoceumCore.ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GtoceumCore.ID);

    /** The mana of one 3×3 unit. */
    public static final long LARGE_CAPACITY = 36_000_000;

    public static final DeferredBlock<LargeManaPool> LARGE = large("large_mana_pool", 1);
    public static final DeferredBlock<LargeManaPool> LARGE_LAURERIL = large("large_laureril_mana_pool", LaurerilManaPool.FACTOR);
    public static final DeferredBlock<LaurerilManaPool> LAURERIL = BLOCKS.registerBlock("laureril_mana_pool",
            LaurerilManaPool::new, ManaPools::properties);
    public static final DeferredBlock<FluixManaPool> FLUIX = BLOCKS.registerBlock("fluix_mana_pool",
            FluixManaPool::new, ManaPools::properties);

    public static final Supplier<BlockEntityType<LargeManaPoolEntity>> LARGE_ENTITY = ENTITIES.register("large_mana_pool",
            () -> new BlockEntityType<>(LargeManaPoolEntity::new, LARGE.get(), LARGE_LAURERIL.get()));
    public static final Supplier<BlockEntityType<LaurerilManaPool.Entity>> LAURERIL_ENTITY = ENTITIES.register("laureril_mana_pool",
            () -> new BlockEntityType<>(LaurerilManaPool.Entity::new, LAURERIL.get()));
    public static final Supplier<BlockEntityType<FluixManaPool.Entity>> FLUIX_ENTITY = ENTITIES.register("fluix_mana_pool",
            () -> new BlockEntityType<>(FluixManaPool.Entity::new, FLUIX.get()));

    private ManaPools() {}

    private static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(2, 10)
                .requiresCorrectToolForDrops();
    }

    private static DeferredBlock<LargeManaPool> large(String id, int factor) {
        return BLOCKS.registerBlock(id, p -> new LargeManaPool(p, factor * LARGE_CAPACITY, factor * LargeManaPoolEntity.CELLS),
                () -> properties().pushReaction(PushReaction.BLOCK));
    }

    public static void register(IEventBus bus) {
        for (var block : List.of(LARGE, LARGE_LAURERIL)) {
            ITEMS.registerItem(block.getId().getPath(),
                    p -> new LargeManaPoolItem(block.get(), p.useBlockDescriptionPrefix()));
        }
        for (var block : List.of(LAURERIL, FLUIX))
            ITEMS.registerItem(block.getId().getPath(), p -> new BlockItem(block.get(), p.useBlockDescriptionPrefix()));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        bus.addListener((RegisterCapabilitiesEvent event) -> {
            capabilities(event, LARGE_ENTITY.get());
            capabilities(event, LAURERIL_ENTITY.get());
            capabilities(event, FLUIX_ENTITY.get());
        });
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == GTOCreativeModeTabs.BLOCK.getKey()) ITEMS.getEntries().forEach(item -> event.accept(item.get()));
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event, BlockEntityType<? extends ManaPoolBlockEntity> type) {
        event.registerBlockEntity(BotaniaCapabilities.MANA_RECEIVER, type, (pool, side) -> pool);
        event.registerBlockEntity(BotaniaCapabilities.SPARK_ATTACHABLE, type, (pool, side) -> pool);
        event.registerBlockEntity(BotaniaCapabilities.WANDABLE, type, (pool, side) -> pool);
    }
}
