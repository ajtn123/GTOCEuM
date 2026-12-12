// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.UUID;

import appeng.api.AECapabilities;
import appeng.api.implementations.blockentities.PatternProviderTargetSource.Destination;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKeyType;
import appeng.api.storage.MEStorage;
import appeng.me.storage.CompositeStorage;
import appeng.parts.automation.StackWorldBehaviors;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.resource.Resource;

public final class TargetMarker extends Item {
    static final int LIMIT = 20;
    record Target(GlobalPos address, Direction side) {
        static final Codec<Target> CODEC = RecordCodecBuilder.create(b -> b.group(
                GlobalPos.CODEC.fieldOf("address").forGetter(Target::address),
                Direction.CODEC.fieldOf("side").forGetter(Target::side)).apply(b, Target::new));
    }

    TargetMarker(Properties props) {
        super(props);
    }

    static List<Target> targets(ItemStack card) {
        return card.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
                .read("targets", Target.CODEC.listOf(0, LIMIT)).orElse(List.of());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (level.getBlockState(pos).is(CoreAE.ROUTER.get())) return InteractionResult.PASS;
        if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
        var card = context.getItemInHand();
        var owner = card.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().read("owner", UUIDUtil.CODEC);
        if (owner.isPresent() && !owner.get().equals(player.getUUID())) return InteractionResult.FAIL;
        if (!player.mayUseItemAt(pos, context.getClickedFace(), card) || !level.mayInteract(player, pos)
                || level.getBlockEntity(pos) == null) return InteractionResult.FAIL;
        var list = new ArrayList<>(targets(card));
        var target = new Target(GlobalPos.of(level.dimension(), pos), context.getClickedFace());
        if (!list.remove(target)) {
            if (list.size() == LIMIT) return InteractionResult.FAIL;
            list.add(target);
        }
        CustomData.update(DataComponents.CUSTOM_DATA, card, tag -> {
            tag.store("targets", Target.CODEC.listOf(), list);
            tag.store("owner", UUIDUtil.CODEC, player.getUUID());
        });
        TerminalAction.tell(player, "marked", list.size(), pos.toShortString(), target.side().getName());
        return InteractionResult.SUCCESS;
    }

    static final class Router {
        private final NetworkMachine host;
        private ItemStack card = ItemStack.EMPTY;
        private List<Target> destinations = List.of();
        private boolean resolving;

        Router(NetworkMachine host) {
            this.host = host;
        }

        void use(ServerPlayer player, ItemStack held) {
            if (held.is(CoreAE.MARKER.get()) && card.isEmpty()) {
                var owner = held.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                        .copyTag().read("owner", UUIDUtil.CODEC);
                if (owner.isEmpty() || !owner.get().equals(player.getUUID())) return;
                card = held.split(1);
                destinations = targets(card);
            } else if (held.isEmpty() && !card.isEmpty() && player.isShiftKeyDown()) {
                player.getInventory().placeItemBackInInventory(card);
                card = ItemStack.EMPTY;
                destinations = List.of();
            }
            host.invalidateCapabilities();
            TerminalAction.tell(player, "routes", destinations.size());
        }

        private ServerLevel resolve(ServerLevel level, Target target) {
            var remote = level.getServer().getLevel(target.address().dimension());
            var pos = target.address().pos();
            if (remote == null || !remote.hasChunkAt(pos) || NetworkMachine.stormBetween(level, remote)) return null;
            var entity = remote.getBlockEntity(pos);
            return entity == null || entity instanceof NetworkMachine ? null : remote;
        }

        // Adjacent pipes can cache the capability. Recheck loaded chunks and weather at transfer time.
        <T extends Resource> ResourceHandler<T> handler(BlockCapability<ResourceHandler<T>, Direction> capability) {
            ResourceHandler<T> empty = new CombinedResourceHandler<>(List.of());
            return new DelegatingResourceHandler<>(() -> {
                if (resolving || host.isRemoved() || !(host.getLevel() instanceof ServerLevel level)) return empty;
                resolving = true;
                try {
                    var handlers = new ArrayList<ResourceHandler<T>>();
                    for (var target : destinations) {
                        var remote = resolve(level, target);
                        if (remote == null) continue;
                        var handler = remote.getCapability(capability, target.address().pos(), target.side());
                        if (handler != null) handlers.add(handler);
                    }
                    return handlers.isEmpty() ? empty : new CombinedResourceHandler<>(handlers);
                } finally {
                    resolving = false;
                }
            });
        }

        List<Destination> destinations(IActionSource source) {
            if (!(host.getLevel() instanceof ServerLevel level)) return List.of();
            if (source.player().orElse(null) instanceof ServerPlayer player && !host.authorized(player)) return List.of();
            var from = source.machine().map(machine -> machine.getActionableNode()).orElse(null);
            if (from != null && host.owner != null && from.getOwningPlayerProfileId() != null
                    && !host.owner.equals(from.getOwningPlayerProfileId())) return List.of();
            var results = new ArrayList<Destination>();
            for (var target : destinations) {
                var remote = resolve(level, target);
                if (remote == null) continue;
                var pos = target.address().pos();
                var entity = remote.getBlockEntity(pos);
                var side = target.side();
                var storage = remote.getCapability(AECapabilities.ME_STORAGE, pos, side);
                if (storage == null) {
                    var map = new IdentityHashMap<AEKeyType, MEStorage>();
                    var strategies = StackWorldBehaviors.createExternalStorageStrategies(remote, pos, side);
                    strategies.forEach((type, strategy) -> {
                        var wrapper = strategy.createWrapper(false, () -> {});
                        if (wrapper != null) map.put(type, wrapper);
                    });
                    if (map.isEmpty()) continue;
                    storage = new CompositeStorage(map);
                }
                results.add(new Destination(entity, side, storage));
            }
            return results;
        }

        void drop(List<ItemStack> drops) {
            if (!card.isEmpty()) drops.add(card);
            card = ItemStack.EMPTY;
            destinations = List.of();
        }

        void save(ValueOutput output) {
            if (!card.isEmpty()) output.store("card", ItemStack.CODEC, card);
        }

        void load(ValueInput input) {
            card = input.read("card", ItemStack.CODEC).orElse(ItemStack.EMPTY);
            destinations = targets(card);
        }
    }
}
