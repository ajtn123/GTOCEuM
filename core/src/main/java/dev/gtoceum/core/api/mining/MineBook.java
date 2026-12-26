// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.mining;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Per controller dimension. Unloading or reforming a machine never erases its pit. */
final class MineBook extends SavedData {
    // Only this small key lives on the block entity. Large cut records never join client sync packets.
    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, GtoceumCore.ID);
    private static final Supplier<AttachmentType<UUID>> BINDING = TYPES.register("mine_dispatch",
            () -> AttachmentType.builder(UUID::randomUUID).serialize(UUIDUtil.STRING_CODEC.fieldOf("id")).build());

    static void register(IEventBus bus) {
        TYPES.register(bus);
    }

    static final class Site {
        final UUID id;
        UUID operator;
        final ResourceKey<Level> dimension;
        final Excavation work;
        Assay assay = new Assay();
        int original = -1;

        // Transient display and throttling only. Never retain a machine, player or chunk in saved data.
        String reason = "";
        int retry;
        long nextMotion;
        int lastAddress;
        int workCredit;
        int supplySlot;
        Direction supply = Direction.UP;

        Site(UUID id, UUID operator, ResourceKey<Level> dimension, CompoundTag tag) {
            this(id, operator, dimension, decode(tag));
            original = tag.getIntOr("original", -1);
            supply = Direction.valueOf(tag.getStringOr("supply", "UP"));
            var report = tag.getCompoundOrEmpty("survey");
            assay.cursor = report.getIntOr("cursor", 0);
            assay.ore = report.getIntOr("ore", 0);
            assay.rock = report.getIntOr("rock", 0);
            assay.unknown = report.getIntOr("unknown", 0);
            report.getIntArray("density").ifPresent(values ->
                    System.arraycopy(values, 0, assay.density, 0, Math.min(values.length, Assay.CELLS)));
            var minerals = report.getCompoundOrEmpty("minerals");
            minerals.keySet().forEach(key -> assay.minerals.put(key, minerals.getIntOr(key, 0)));
        }

        Site(UUID id, UUID operator, ResourceKey<Level> dimension, Excavation work) {
            this.id = id;
            this.operator = operator;
            this.dimension = dimension;
            this.work = work;
            this.lastAddress = Math.min(work.cursor, work.plan.end() - 1);
        }

        private static Excavation decode(CompoundTag tag) {
            var origin = BlockPos.of(tag.getLongOr("origin", 0));
            var plan = new MinePlan(origin.getX(), origin.getY(), origin.getZ(), tag.getIntOr("radius", 1),
                    tag.getIntOr("depth", 1), MinePlan.Method.valueOf(tag.getStringOr("method", "SHAFT")));
            var work = new Excavation(plan, tag.getLongArray("cuts").orElseGet(() -> new long[0]));
            work.phase = Excavation.Phase.valueOf(tag.getStringOr("phase", "READY"));
            work.cursor = tag.getIntOr("cursor", 0);
            work.head = tag.getIntOr("head", -1);
            work.target = tag.getIntOr("target", -1);
            work.mined = tag.getIntOr("mined", 0);
            work.ore = tag.getIntOr("ore", 0);
            work.filled = tag.getIntOr("filled", 0);
            work.occupied = tag.getIntOr("occupied", 0);
            work.quota = tag.getIntOr("quota", 0);
            work.restore = tag.getBooleanOr("restore", false);
            work.paused = tag.getBooleanOr("paused", false);
            return work;
        }

        private CompoundTag encode() {
            var tag = new CompoundTag();
            var plan = work.plan;
            tag.putLong("origin", BlockPos.asLong(plan.x(), plan.y(), plan.z()));
            tag.putInt("original", original);
            tag.putString("supply", supply.name());
            tag.putInt("radius", plan.radius());
            tag.putInt("depth", plan.depth());
            tag.putString("method", plan.method().name());
            tag.putString("phase", work.phase.name());
            tag.putInt("cursor", work.cursor);
            tag.putInt("head", work.head);
            tag.putInt("target", work.target);
            tag.putInt("mined", work.mined);
            tag.putInt("ore", work.ore);
            tag.putInt("filled", work.filled);
            tag.putInt("occupied", work.occupied);
            tag.putInt("quota", work.quota);
            tag.putBoolean("restore", work.restore);
            tag.putBoolean("paused", work.paused);
            if (work.cuts.remaining() > 0) tag.putLongArray("cuts", work.cuts.words());
            if (assay.cursor > 0) {
                var report = new CompoundTag();
                report.putInt("cursor", assay.cursor);
                report.putInt("ore", assay.ore);
                report.putInt("rock", assay.rock);
                report.putInt("unknown", assay.unknown);
                report.putIntArray("density", assay.density);
                var minerals = new CompoundTag();
                assay.minerals.forEach(minerals::putInt);
                report.put("minerals", minerals);
                tag.put("survey", report);
            }
            return tag;
        }

        static final Codec<Site> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(site -> site.id),
                UUIDUtil.STRING_CODEC.fieldOf("operator").forGetter(site -> site.operator),
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(site -> site.dimension),
                CompoundTag.CODEC.fieldOf("operation").forGetter(Site::encode)
        ).apply(instance, Site::new));
    }

    static final class Dispatch {
        final UUID owner;
        final long controller;
        final List<Site> sites;
        int next;

        Dispatch(UUID owner, long controller, List<Site> sites) {
            this.owner = owner;
            this.controller = controller;
            this.sites = new ArrayList<>(sites);
        }

        static final Codec<Dispatch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("owner").forGetter(queue -> queue.owner),
                Codec.LONG.fieldOf("controller").forGetter(queue -> queue.controller),
                Site.CODEC.listOf().fieldOf("sites").forGetter(queue -> queue.sites)
        ).apply(instance, Dispatch::new));
    }

    private static final Codec<MineBook> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC,
            Dispatch.CODEC).xmap(MineBook::new, data -> data.controllers);
    private static final SavedDataType<MineBook> TYPE = new SavedDataType<>(
            GtoceumCore.id("mines"), level -> new MineBook(Map.of()), level -> CODEC);
    private final Map<UUID, Dispatch> controllers;
    final MineBudget budget = new MineBudget();

    private MineBook(Map<UUID, Dispatch> controllers) {
        this.controllers = new HashMap<>(controllers);
    }

    Dispatch bound(MetaMachine machine) {
        var key = machine.getExistingDataOrNull(BINDING);
        var queue = key == null ? null : controllers.get(key);
        return queue != null && queue.controller == machine.getBlockPos().asLong() ? queue : null;
    }

    /** Called only when an authorized operator opens the compass. A new controller must explicitly resume. */
    Dispatch open(MetaMachine machine, UUID owner) {
        var queue = bound(machine);
        if (queue != null && MineAccess.sameTeam(queue.owner, owner)) return queue;
        long location = machine.getBlockPos().asLong();
        for (var entry : controllers.entrySet()) {
            var saved = entry.getValue();
            if (saved.controller != location || !MineAccess.sameTeam(saved.owner, owner)) continue;
            for (var site : saved.sites) {
                if (site.work.busy()) site.work.paused = true;
                site.workCredit = 0;
                site.retry = 0;
                site.reason = "";
            }
            machine.setData(BINDING, entry.getKey());
            setDirty();
            return saved;
        }
        return new Dispatch(owner, location, List.of());
    }

    void save(MetaMachine machine, Dispatch queue) {
        if (queue.sites.isEmpty()) {
            if (bound(machine) == queue) controllers.remove(machine.removeData(BINDING));
        } else if (bound(machine) != queue) {
            var key = UUID.randomUUID();
            controllers.put(key, queue);
            machine.setData(BINDING, key);
        }
        setDirty();
    }

    static MineBook get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }
}
