// Adapted from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at a5e871ef.
// Source: src/main/java/com/gtocore/integration/ftbquests/PendingItemRewardDelivery.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Persist undelivered stacks by recipient in overworld saved data. Retry after respawn or reconnect.
package dev.gtoceum.core.integration.ftb;

import com.mojang.serialization.Codec;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** A death-time item belongs to the player who claimed it, even if their party changes. */
public final class PendingRewards extends SavedData {
    private static final Codec<Map<UUID, List<ItemStack>>> ITEMS = Codec.unboundedMap(UUIDUtil.STRING_CODEC, ItemStack.CODEC.listOf());
    private static final SavedDataType<PendingRewards> TYPE = new SavedDataType<>(
            GtoceumCore.id("pending_quest_rewards"), level -> new PendingRewards(Map.of()),
            level -> ITEMS.xmap(PendingRewards::new, PendingRewards::snapshot));
    private final Map<UUID, List<ItemStack>> items = new HashMap<>();

    private PendingRewards(Map<UUID, List<ItemStack>> saved) {
        saved.forEach((id, stacks) -> items.put(id, new ArrayList<>(stacks)));
    }

    private Map<UUID, List<ItemStack>> snapshot() {
        var copy = new HashMap<UUID, List<ItemStack>>();
        items.forEach((id, stacks) -> copy.put(id, stacks.stream().map(ItemStack::copy).toList()));
        return copy;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) deliver(player);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) deliver(player);
        });
    }

    private static PendingRewards get(ServerPlayer player) {
        return player.level().getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private static boolean ready(ServerPlayer player) {
        return player.isAlive() && !player.isRemoved() && player.getHealth() > 0;
    }

    public static boolean contains(ServerPlayer player, ItemStack item) {
        return get(player).items.getOrDefault(player.getUUID(), List.of()).stream()
                .anyMatch(stack -> ItemStack.isSameItemSameComponents(stack, item));
    }

    public static Consumer<ItemStack> receiver(ServerPlayer player, Consumer<ItemStack> normal) {
        if (ready(player)) return normal;
        return stack -> {
            if (stack.isEmpty()) return;
            var pending = get(player);
            pending.items.computeIfAbsent(player.getUUID(), ignored -> new ArrayList<>()).add(stack.copy());
            pending.setDirty();
        };
    }

    static void deliver(ServerPlayer player) {
        if (!ready(player)) return;
        var pending = get(player);
        var stacks = pending.items.remove(player.getUUID());
        if (stacks == null) return;
        pending.setDirty();
        // Remove before inventory callbacks fire. Vanilla returns overflow to the player's feet.
        stacks.forEach(player.getInventory()::placeItemBackInInventory);
    }
}
