// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry;

import java.util.function.Supplier;

import dev.gtoceum.core.common.block.WirelessTowerUnit;

import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.block.ActiveBlock;
import com.gregtechceu.gtceu.api.block.IFilterType;
import com.gregtechceu.gtceu.api.block.ICoilType;
import com.gregtechceu.gtceu.common.block.CoilBlock;
import com.tterrag.registrate.util.entry.BlockEntry;
import com.tterrag.registrate.util.nullness.NonNullFunction;
import com.tterrag.registrate.util.nullness.NonNullSupplier;
import com.tterrag.registrate.util.nullness.NonNullUnaryOperator;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;

import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

/**
 * Registers GTOCEuM Core's plain blocks. These stand in for GTOLib's block registration helpers, and follow GregTech
 * Modern 8's casing, glass, coil and hermetic casing helpers in GTBlocks.
 * <p>
 * Names come from the language files, which {@code scripts/core-port/gen_lang.py} writes. Blockstates, models, loot
 * tables and tags are written by {@code scripts/core-port/port_blocks.py}, because the core does not run Registrate's
 * data generators. GregTech's mining tags, such as {@code gtceu:mineable/pickaxe_or_wrench}, are part of that data.
 */
public final class CoreBlocks {
    private CoreBlocks() {}

    /** A machine casing: iron-like, and mobs do not spawn on it. */
    public static BlockEntry<Block> casing(String id) {
        return block(id, Block::new, () -> Blocks.IRON_BLOCK);
    }

    /** A machine casing that is one tier of a multiblock's tiered part. */
    public static BlockEntry<Block> casing(String id, Int2ObjectMap<Supplier<?>> tiers, int tier) {
        return tier(casing(id), tiers, tier);
    }

    public static BlockEntry<WirelessTowerUnit> wirelessUnit(String id, int tier, boolean transfer, boolean boost) {
        return block(id, p -> new WirelessTowerUnit(p, tier, transfer, boost), () -> Blocks.IRON_BLOCK);
    }

    /** A glass casing. */
    public static BlockEntry<TransparentBlock> glass(String id) {
        return block(id, TransparentBlock::new, () -> Blocks.GLASS);
    }

    /** A glass casing that is one tier of the multiblocks' glass. */
    public static BlockEntry<TransparentBlock> glass(String id, Int2ObjectMap<Supplier<?>> tiers, int tier) {
        return tier(glass(id), tiers, tier);
    }

    /** A casing with an active state, which multiblocks switch on while they run. */
    public static BlockEntry<ActiveBlock> active(String id) {
        return block(id, ActiveBlock::new, () -> Blocks.IRON_BLOCK);
    }

    /** An active casing that is one tier of a multiblock's tiered part. */
    public static BlockEntry<ActiveBlock> active(String id, Int2ObjectMap<Supplier<?>> tiers, int tier) {
        return tier(active(id), tiers, tier);
    }

    /** A heating coil, registered with GregTech's coils. */
    public static BlockEntry<CoilBlock> coil(ICoilType type) {
        var entry = block(type.getName() + "_coil_block", p -> new CoilBlock(p, type), () -> Blocks.IRON_BLOCK);
        GTCEuAPI.HEATING_COILS.put(type, entry);
        return entry;
    }

    /** A hermetic casing of a voltage tier, named as GregTech names its own. */
    public static BlockEntry<Block> hermetic(int tier, Int2ObjectMap<Supplier<?>> tiers) {
        return tier(casing(GTValues.VNL[tier] + "_hermetic_casing"), tiers, tier);
    }

    /** A cleanroom filter casing, registered with GregTech's filters as GregTech registers its own. */
    public static BlockEntry<Block> cleanroomFilter(String id, IFilterType type) {
        var entry = REGISTRATE.block(id, Block::new)
                .initialProperties(() -> Blocks.IRON_BLOCK)
                .properties(p -> p.strength(2.0f, 8.0f).sound(SoundType.METAL)
                        .isValidSpawn((state, level, pos, entity) -> false))
                .item(BlockItem::new).build()
                .register();
        GTCEuAPI.CLEANROOM_FILTERS.put(type, entry);
        return entry;
    }

    /** A natural stone block. */
    public static BlockEntry<Block> stone(String id) {
        return REGISTRATE.block(id, Block::new)
                .initialProperties(() -> Blocks.STONE)
                .item(BlockItem::new).build()
                .register();
    }

    /** A natural sand-like block. It does not fall. */
    public static BlockEntry<Block> sand(String id) {
        return REGISTRATE.block(id, Block::new)
                .initialProperties(() -> Blocks.SAND)
                .item(BlockItem::new).build()
                .register();
    }

    /** GTOCore's Star Stones, I to XII. Each grade is brighter than the one before, from light level 4 to 15. */
    @SuppressWarnings("unchecked")
    public static BlockEntry<Block>[] starStones(int grades) {
        var stones = (BlockEntry<Block>[]) new BlockEntry<?>[grades];
        for (int i = 0; i < grades; i++) {
            int light = i + 4;
            stones[i] = block("star_stone_" + (i + 1), Block::new, p -> p.mapColor(MapColor.TERRACOTTA_WHITE)
                    .lightLevel(state -> light).strength(4, 8).sound(SoundType.STONE)
                    .instrument(NoteBlockInstrument.BASS).requiresCorrectToolForDrops());
        }
        return stones;
    }

    /** A block with its own properties. */
    public static <T extends Block> BlockEntry<T> block(String id, NonNullFunction<BlockBehaviour.Properties, T> factory,
                                                        NonNullUnaryOperator<BlockBehaviour.Properties> properties) {
        return REGISTRATE.block(id, factory)
                .properties(properties)
                .item(BlockItem::new).build()
                .register();
    }

    private static <T extends Block> BlockEntry<T> block(String id, NonNullFunction<BlockBehaviour.Properties, T> factory,
                                                         NonNullSupplier<? extends Block> initial) {
        return REGISTRATE.block(id, factory)
                .initialProperties(initial)
                .properties(p -> p.isValidSpawn((state, level, pos, entity) -> false))
                .item(BlockItem::new).build()
                .register();
    }

    private static <T extends Block> BlockEntry<T> tier(BlockEntry<T> entry, Int2ObjectMap<Supplier<?>> tiers, int tier) {
        tiers.put(tier, entry);
        return entry;
    }
}
