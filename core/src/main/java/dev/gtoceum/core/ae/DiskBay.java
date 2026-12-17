// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import appeng.api.config.Actionable;
import appeng.api.implementations.items.IStorageComponent;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Store large disk contents in the world. Moving a drive transfers only its identity. */
public final class DiskBay implements IStorageProvider, MEStorage {
    private final NetworkMachine host;
    private ItemStack components = ItemStack.EMPTY;
    private UUID id;
    private Contents cached;
    private long arrayCapacity;

    DiskBay(NetworkMachine host) {
        this.host = host;
    }

    static final class Contents extends SavedData {
        final KeyCounter stacks = new KeyCounter();
        long bytes;

        Contents(List<GenericStack> entries) {
            for (var entry : entries) change(entry.what(), entry.amount());
        }

        void change(AEKey key, long delta) {
            long previous = stacks.get(key);
            long next = Math.addExact(previous, delta);
            bytes += Math.ceilDiv(next, key.getType().getAmountPerByte())
                    - Math.ceilDiv(previous, key.getType().getAmountPerByte());
            if (next == 0) stacks.remove(key);
            else stacks.add(key, delta);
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
        var type = new SavedDataType<Contents>(CoreAE.id("disks/" + id), level -> new Contents(List.of()),
                level -> GenericStack.CODEC.listOf().xmap(Contents::new, Contents::entries));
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
        if (host.getBlockState().is(CoreAE.ACCESS.get())) return arrayCapacity;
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
        long free = (capacity() - data.bytes) * unit + Math.floorMod(-used, unit);
        long accepted = Math.max(0, Math.min(amount, free));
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

    @Override
    public Component getDescription() {
        return host.getName();
    }

    void use(ServerPlayer player, ItemStack held) {
        if (held.is(CoreAE.DRIVE.get()) && (id == null || data().bytes == 0)) {
            cached = null;
            id = held.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
                    .read("disk", UUIDUtil.CODEC).orElseGet(UUID::randomUUID);
            held.shrink(1);
        } else if (held.getItem() instanceof IStorageComponent component && component.isStorageComponent(held)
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
        TerminalAction.tell(player, "disk", id == null ? 0 : data().bytes, capacity());
    }

    void recover(KeyCounter returns, List<ItemStack> drops) {
        id = UUID.randomUUID();
        for (var entry : returns) data().change(entry.getKey(), entry.getLongValue());
        data().setDirty();
        drop(drops);
    }

    void drop(List<ItemStack> drops) {
        if (id != null && data().bytes > 0) {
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
}
