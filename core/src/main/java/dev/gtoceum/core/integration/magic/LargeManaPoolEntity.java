// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.magic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import velrondevs.botania.api.BotaniaAPI;
import velrondevs.botania.api.BotaniaCapabilities;
import velrondevs.botania.api.mana.ManaBlockType;
import velrondevs.botania.api.mana.ManaNetworkAction;
import velrondevs.botania.api.mana.spark.ManaSpark;
import velrondevs.botania.api.recipe.ManaInfusionRecipe;
import velrondevs.botania.client.fx.WispParticleData;
import velrondevs.botania.common.block.block_entity.mana.ManaPoolBlockEntity;
import velrondevs.botania.registry.BotaniaSounds;
import velrondevs.botania.common.helper.EntityHelper;
import velrondevs.botania.integration.thaumaturge.NodeBoostApi;

import java.util.Optional;

/**
 * One cell of a {@link LargeManaPool}. All cells act as the whole pool for bursts, sparks, spreaders, portals and
 * machines, through the {@link LargeManaPoolGroup} their center belongs to. Botania's pool is the base class because
 * its portal, wand and item displays look for it.
 */
public final class LargeManaPoolEntity extends ManaPoolBlockEntity implements NodeBoostApi.Boosted {
    /** Nine cells move nine pools' worth of mana through a spark and into an item. */
    public static final int CELLS = 9;
    private static final int ITEM_RATE = 1000 * CELLS;
    private static final String MANA = "unitMana", TOTAL = "poolMana", CAPACITY = "poolCapacity", COLOR = "petal",
            OUTPUTTING = "outputting";

    /** The unit's own share while it has no group. The group keeps the running total. */
    long mana;
    boolean outputting;
    @Nullable DyeColor color;
    @Nullable LargeManaPoolGroup group;
    private long shownMana, shownCapacity;
    private boolean announced;
    private long lastSound;
    private int ticks;

    public LargeManaPoolEntity(BlockPos pos, BlockState state) {
        super(ManaPools.LARGE_ENTITY.get(), pos, state);
        shownCapacity = block().unitCapacity;
    }

    LargeManaPool block() {
        return (LargeManaPool) getBlockState().getBlock();
    }

    static @Nullable LargeManaPoolEntity coreAt(Level level, BlockPos pos, Block block) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof LargeManaPoolEntity pool && !pool.isRemoved()
                && pool.getBlockState().is(block) && LargeManaPool.isCore(pool.getBlockState()) ? pool : null;
    }

    public @Nullable LargeManaPoolEntity core() {
        if (level == null || isRemoved()) return null;
        return LargeManaPool.isCore(getBlockState()) ? this
                : coreAt(level, LargeManaPool.corePos(getBlockState(), worldPosition), getBlockState().getBlock());
    }

    /** The pool this cell belongs to. Null on the client, and while the unit's center is not loaded. */
    public @Nullable LargeManaPoolGroup group() {
        if (!(level instanceof ServerLevel)) return null;
        var core = core();
        if (core == null) return null;
        if (core.group == null) LargeManaPoolGroup.form(core);
        return core.group;
    }

    public long storedMana() {
        var group = group();
        if (group != null) return group.mana();
        var core = core();
        return core == null ? 0 : core.shownMana;
    }

    public long capacity() {
        var group = group();
        if (group != null) return group.capacity();
        var core = core();
        return core == null ? 0 : core.shownCapacity;
    }

    /** Botania counts mana in ints, so it sees at most this much of a very large pool at once. */
    private static int clamp(long amount) {
        return (int) Math.clamp(amount, 0L, (long) Integer.MAX_VALUE);
    }

    @Override
    public int getCurrentMana() {
        return clamp(storedMana());
    }

    @Override
    public int getMaxMana() {
        return clamp(capacity());
    }

    @Override
    public int getAvailableSpaceForMana() {
        return clamp(capacity() - storedMana());
    }

    @Override
    public boolean isFull() {
        return storedMana() >= capacity();
    }

    @Override
    public void receiveMana(int amount) {
        var group = group();
        if (group != null) group.add(amount);
    }

    int comparatorLevel() {
        long stored = storedMana(), capacity = capacity();
        return stored <= 0 || capacity <= 0 ? 0 : Math.clamp((long) (15.0 * stored / capacity), 1, 15);
    }

    @Override
    public boolean isOutputtingPower() {
        var group = group();
        if (group != null) return group.outputting();
        var core = core();
        return core != null && core.outputting;
    }

    @Override
    public boolean onUsedByWand(@Nullable Player player, ItemStack stack, Direction side) {
        var group = group();
        if (group != null && (player == null || player.isShiftKeyDown())) group.setOutputting(!group.outputting());
        return true;
    }

    @Override
    public Optional<DyeColor> getColor() {
        var group = group();
        if (group != null) return Optional.ofNullable(group.color());
        var core = core();
        return core == null ? Optional.empty() : Optional.ofNullable(core.color);
    }

    @Override
    public void setColor(Optional<DyeColor> color) {
        var group = group();
        if (group != null) group.setColor(color.orElse(null));
    }

    /** One spark per 3×3 unit, on any of its cells. */
    @Override
    public @Nullable ManaSpark getAttachedSpark() {
        if (level == null) return null;
        var core = LargeManaPool.corePos(getBlockState(), worldPosition).above();
        var sparks = level.getEntitiesOfClass(Entity.class, new AABB(core).inflate(1, 0, 1), ManaSpark.class::isInstance);
        return sparks.isEmpty() ? null : (ManaSpark) sparks.getFirst();
    }

    @Override
    public double getNodeBoostMultiplier() {
        return CELLS;
    }

    /** The catalyst lies under the unit's center, whichever cell the item is in. */
    @Override
    public @Nullable RecipeHolder<ManaInfusionRecipe> getMatchingRecipeHolder(ItemStack stack, BlockState below) {
        return super.getMatchingRecipeHolder(stack,
                level.getBlockState(LargeManaPool.corePos(getBlockState(), worldPosition).below()));
    }

    @Override
    public boolean collideEntityItem(ItemEntity item) {
        // An item that touches two cells counts in the one its center is in.
        return item.getBlockX() == worldPosition.getX() && item.getBlockZ() == worldPosition.getZ()
                && PoolInfusion.infuse(this, item, block().infusionRate);
    }

    @Override
    public void craftingEffect(boolean playSound) {
        long now = level.getGameTime();
        if (playSound && now - lastSound >= 6) {
            lastSound = now;
            level.playSound(null, worldPosition, BotaniaSounds.manaPoolCraft, SoundSource.BLOCKS, 1, 1);
        }
        super.craftingEffect(false);
    }

    private void announce() {
        if (announced) return;
        announced = true;
        BotaniaAPI.instance().getManaNetworkInstance().fireManaNetworkEvent(this, ManaBlockType.POOL, ManaNetworkAction.ADD);
    }

    void serverTick() {
        announce();
        var group = group();
        if (group == null) return;
        group.tick();
        ticks++;
        for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(worldPosition).inflate(1, 0, 1))) {
            if (Math.abs(item.getBlockX() - worldPosition.getX()) <= 1 && Math.abs(item.getBlockZ() - worldPosition.getZ()) <= 1)
                transfer(group, item);
        }
    }

    private void transfer(LargeManaPoolGroup group, ItemEntity entity) {
        var stack = entity.getItem();
        var item = entity.isAlive() && !stack.isEmpty() ? stack.getCapability(BotaniaCapabilities.MANA_ITEM) : null;
        if (item == null) return;
        int moved;
        if (group.outputting()) {
            if (!item.canReceiveManaFromPool(this)) return;
            moved = (int) Math.min(group.mana(), Math.min(ITEM_RATE, item.getMaxMana() - item.getMana()));
        } else {
            if (!item.canExportManaToPool(this)) return;
            moved = -(int) Math.min(group.capacity() - group.mana(), Math.min(ITEM_RATE, item.getMana()));
        }
        if (moved == 0) return;
        item.addMana(moved);
        group.add(-moved);
        if (ticks % 10 == 0) EntityHelper.syncItem(entity);
    }

    /** The water's height in blocks from the pool's bottom. */
    public static float surface(float fill) {
        return Mth.lerp(Mth.clamp(fill, 0, 1), LargeManaPool.FLOOR / 16f + 0.001f, 15 / 16f);
    }

    public float fill() {
        long capacity = capacity();
        return capacity <= 0 ? 0 : (float) ((double) storedMana() / capacity);
    }

    void clientTick() {
        announce();
        float fill = fill();
        var random = level.getRandom();
        if (random.nextFloat() >= fill * 0.3f) return;
        level.addParticle(WispParticleData.wisp(random.nextFloat() / 3, PARTICLE_COLOR_RED, PARTICLE_COLOR_GREEN,
                        PARTICLE_COLOR_BLUE, 2), worldPosition.getX() - 0.7 + random.nextDouble() * 2.4,
                worldPosition.getY() + surface(fill), worldPosition.getZ() - 0.7 + random.nextDouble() * 2.4,
                0, random.nextFloat() / 25, 0);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        // The share of this unit stays behind with it. The others form a new pool on their next tick.
        if (group != null) group.dissolve();
    }

    @Override
    public void writePacketNBT(CompoundTag tag, HolderLookup.Provider registries) {
        if (!LargeManaPool.isCore(getBlockState())) return;
        tag.putLong(MANA, group == null ? mana : group.share(this));
        tag.putLong(TOTAL, group == null ? mana : group.mana());
        tag.putLong(CAPACITY, group == null ? block().unitCapacity : group.capacity());
        tag.putBoolean(OUTPUTTING, group == null ? outputting : group.outputting());
        var dye = group == null ? color : group.color();
        if (dye != null) tag.putInt(COLOR, dye.getId());
    }

    @Override
    public void readPacketNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.readPacketNBT(tag, registries); // Keeps the direction that Botania's wand display reads.
        mana = Math.clamp(tag.getLongOr(MANA, 0), 0L, block().unitCapacity);
        outputting = tag.getBooleanOr(OUTPUTTING, false);
        var previous = color;
        color = tag.contains(COLOR) ? DyeColor.byId(tag.getIntOr(COLOR, 0)) : null;
        shownMana = tag.getLongOr(TOTAL, 0);
        shownCapacity = tag.getLongOr(CAPACITY, block().unitCapacity);
        if (level != null && level.isClientSide() && previous != color) {
            for (var cell : LargeManaPool.cells(worldPosition)) {
                var state = level.getBlockState(cell);
                level.sendBlockUpdated(cell, state, state, Block.UPDATE_IMMEDIATE);
            }
        }
    }
}
