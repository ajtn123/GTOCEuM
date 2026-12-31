// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import appeng.api.config.Actionable;
import appeng.api.implementations.items.IStorageComponent;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;
import com.gregtechceu.gtceu.api.sync_system.INBTSerializable;
import com.gregtechceu.gtceu.utils.GTUtil;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

/** Store large disk contents in the world. Moving a drive transfers only its identity. */
public final class DiskBay implements IStorageProvider, MEStorage, INBTSerializable<CompoundTag> {
    static final long UNLIMITED = Long.MAX_VALUE;
    private static final BigInteger MAX = BigInteger.valueOf(Long.MAX_VALUE);

    /** The block that holds a drive. */
    interface Host {
        Level getLevel();

        BlockPos getBlockPos();

        IManagedGridNode getMainNode();

        void setChanged();

        Component storageName();

        /** True when an adjacent array supplies the capacity, false for installed storage components. */
        boolean usesArray();

        /** Whether one resource can pass 64 bits. */
        default boolean unbounded() {
            return false;
        }
    }

    private final Host host;
    private ItemStack components = ItemStack.EMPTY;
    private UUID id;
    private Contents cached;
    private long arrayCapacity;

    DiskBay(Host host) {
        this.host = host;
    }

    static final class Contents extends SavedData {
        private record Excess(AEKey what, BigInteger amount) {
            static final Codec<Excess> CODEC = RecordCodecBuilder.create(group -> group.group(
                    AEKey.CODEC.fieldOf("what").forGetter(Excess::what),
                    Codec.STRING.xmap(BigInteger::new, BigInteger::toString).fieldOf("amount").forGetter(Excess::amount))
                    .apply(group, Excess::new));
        }

        static final Codec<Contents> CODEC = RecordCodecBuilder.create(group -> group.group(
                GenericStack.CODEC.listOf().fieldOf("stacks").forGetter(Contents::entries),
                Excess.CODEC.listOf().optionalFieldOf("excess", List.of()).forGetter(contents -> contents.excess
                        .entrySet().stream().map(entry -> new Excess(entry.getKey(), entry.getValue())).toList()))
                .apply(group, Contents::new));

        /** The part of each amount that fits in 64 bits. {@link #excess} holds the rest. */
        final KeyCounter stacks = new KeyCounter();
        final Map<AEKey, BigInteger> excess = new HashMap<>();
        BigInteger bytes = BigInteger.ZERO;

        Contents() {}

        private Contents(List<GenericStack> entries, List<Excess> excess) {
            for (var entry : entries) change(entry.what(), entry.amount());
            for (var entry : excess) set(entry.what(), total(entry.what()).add(entry.amount()));
        }

        BigInteger total(AEKey key) {
            var stored = BigInteger.valueOf(stacks.get(key));
            var more = excess.get(key);
            return more == null ? stored : stored.add(more);
        }

        void change(AEKey key, long delta) {
            set(key, total(key).add(BigInteger.valueOf(delta)));
        }

        private void set(AEKey key, BigInteger next) {
            if (next.signum() < 0) throw new IllegalArgumentException("Negative amount of " + key);
            var unit = BigInteger.valueOf(key.getType().getAmountPerByte());
            bytes = bytes.add(toBytes(next, unit)).subtract(toBytes(total(key), unit));
            var stored = next.min(MAX);
            if (stored.signum() == 0) stacks.remove(key);
            else stacks.set(key, stored.longValue());
            var more = next.subtract(stored);
            if (more.signum() == 0) excess.remove(key);
            else excess.put(key, more);
        }

        private static BigInteger toBytes(BigInteger amount, BigInteger unit) {
            return amount.add(unit).subtract(BigInteger.ONE).divide(unit);
        }

        long usedBytes() {
            return bytes.min(MAX).longValue();
        }

        List<GenericStack> entries() {
            var entries = new ArrayList<GenericStack>();
            for (var entry : stacks) entries.add(new GenericStack(entry.getKey(), entry.getLongValue()));
            return entries;
        }
    }

    private Contents data() {
        if (cached == null) cached = contents((ServerLevel) host.getLevel(), id);
        return cached;
    }

    private static Contents contents(ServerLevel world, UUID id) {
        var type = new SavedDataType<Contents>(CoreAE.id("disks/" + id), level -> new Contents(),
                level -> Contents.CODEC);
        return world.getServer().overworld().getDataStorage().computeIfAbsent(type);
    }

    static ItemStack recoveryDisk(ServerLevel world, KeyCounter stock) {
        var id = UUID.randomUUID();
        var data = contents(world, id);
        for (var entry : stock) data.change(entry.getKey(), entry.getLongValue());
        data.setDirty();
        return drive(id);
    }

    private static ItemStack drive(UUID id) {
        var drive = new ItemStack(CoreAE.DRIVE.get());
        CustomData.update(DataComponents.CUSTOM_DATA, drive, tag -> tag.store("disk", UUIDUtil.CODEC, id));
        return drive;
    }

    long capacity() {
        if (host.usesArray()) return arrayCapacity;
        return components.getItem() instanceof IStorageComponent component
                ? 2L * components.getCount() * component.getBytes(components) : 0;
    }

    void refreshArray() {
        arrayCapacity = DiskArray.capacity(host.getLevel(), host.getBlockPos());
        if (id == null && arrayCapacity > 0) {
            id = UUID.randomUUID();
            host.setChanged();
            IStorageProvider.requestUpdate(host.getMainNode());
        }
    }

    @Override
    public void mountInventories(IStorageMounts mounts) {
        if (id != null) mounts.mount(this);
    }

    @Override
    public long insert(AEKey key, long amount, Actionable mode, IActionSource source) {
        if (id == null || amount <= 0 || key.getType().getAmountPerByte() <= 0) return 0;
        var data = data();
        long unit = key.getType().getAmountPerByte();
        long used = data.stacks.get(key);
        long capacity = capacity();
        long accepted;
        if (capacity == UNLIMITED) {
            accepted = host.unbounded() ? amount : Math.min(amount, Long.MAX_VALUE - used);
        } else {
            long freeBytes = capacity - data.usedBytes();
            accepted = freeBytes < 0 || !data.excess.isEmpty() ? 0
                    : Math.min(amount, freeBytes * unit + Math.floorMod(-used, unit));
        }
        if (accepted > 0 && mode == Actionable.MODULATE) {
            data.change(key, accepted);
            data.setDirty();
        }
        return accepted;
    }

    @Override
    public long extract(AEKey key, long amount, Actionable mode, IActionSource source) {
        if (id == null || amount <= 0) return 0;
        long taken = Math.min(amount, data().stacks.get(key));
        if (taken > 0 && mode == Actionable.MODULATE) {
            data().change(key, -taken);
            data().setDirty();
        }
        return taken;
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        if (id != null) out.addAll(data().stacks);
    }

    /** The stored amount, or the largest long for more than that. */
    long stored(AEKey key) {
        return id == null ? 0 : data().stacks.get(key);
    }

    long usedBytes() {
        return id == null ? 0 : data().usedBytes();
    }

    /** The full amounts of resources that pass 64 bits. */
    Map<AEKey, BigInteger> beyondLong() {
        var amounts = new HashMap<AEKey, BigInteger>();
        if (id != null) for (var key : data().excess.keySet()) amounts.put(key, data().total(key));
        return amounts;
    }

    @Override
    public Component getDescription() {
        return host.storageName();
    }

    /** A drive and its storage components on their way to another bay. */
    record Carried(UUID id, ItemStack components) {}

    Carried detach() {
        var carried = new Carried(id, components);
        id = null;
        components = ItemStack.EMPTY;
        cached = null;
        host.setChanged();
        return carried;
    }

    void attach(Carried carried) {
        id = carried.id();
        components = carried.components();
        cached = null;
        host.setChanged();
        IStorageProvider.requestUpdate(host.getMainNode());
    }

    /** Puts back what a failed transfer took out, whatever the capacity is by now. */
    void restore(AEKey key, long amount) {
        data().change(key, amount);
        data().setDirty();
    }

    void use(ServerPlayer player, ItemStack held) {
        if (held.is(CoreAE.DRIVE.get()) && usedBytes() == 0) {
            cached = null;
            id = held.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
                    .read("disk", UUIDUtil.CODEC).orElseGet(UUID::randomUUID);
            held.shrink(1);
        } else if (held.getItem() instanceof IStorageComponent component && component.isStorageComponent(held) && !host.usesArray()
                && (components.isEmpty() || ItemStack.isSameItemSameComponents(components, held))) {
            int count = Math.min(held.getCount(), Math.min(64, held.getMaxStackSize()) - components.getCount());
            if (components.isEmpty()) components = held.split(count);
            else {
                components.grow(count);
                held.shrink(count);
            }
            if (id == null) id = UUID.randomUUID();
        } else if (held.isEmpty() && player.isShiftKeyDown()) {
            var drops = new ArrayList<ItemStack>();
            drop(drops);
            for (var stack : drops) player.getInventory().placeItemBackInInventory(stack);
        }
        IStorageProvider.requestUpdate(host.getMainNode());
        TerminalAction.tell(player, "disk", formatNumbers(usedBytes()), formatNumbers(capacity()));
    }

    void recover(KeyCounter returns, List<ItemStack> drops) {
        id = UUID.randomUUID();
        for (var entry : returns) data().change(entry.getKey(), entry.getLongValue());
        data().setDirty();
        drop(drops);
    }

    void drop(List<ItemStack> drops) {
        if (usedBytes() > 0) {
            drops.add(drive(id));
        }
        if (!components.isEmpty()) drops.add(components);
        id = null;
        components = ItemStack.EMPTY;
        cached = null;
    }

    void load(ValueInput in) {
        id = in.read("disk", UUIDUtil.CODEC).orElse(null);
        components = in.read("storage_components", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        cached = null;
    }

    void save(ValueOutput out) {
        if (id != null) out.store("disk", UUIDUtil.CODEC, id);
        if (!components.isEmpty()) out.store("storage_components", ItemStack.CODEC, components);
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        return GTUtil.writeToTag(provider, this::save);
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        load(GTUtil.readFromTag(provider, tag));
    }
}
