// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import dev.gtoceum.core.GtoceumCore;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.exodusstudio.stellaris.common.modules.rocket.RocketModule;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Loaded only in Stellaris profiles. Both versions serialize installed modules by registry ID. */
public final class SpaceTravel {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GtoceumCore.ID);
    private static final DeferredRegister<RocketModule> MODULES = DeferredRegister.create(
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath("stellaris", "rocket_modules")), GtoceumCore.ID);
    private static final List<Supplier<Drive>> DRIVES = new ArrayList<>();
    private static final Map<SpaceBody, Supplier<Item>> CHIPS = new EnumMap<>(SpaceBody.class);
    public static final Supplier<Item> BLANK = ITEMS.registerSimpleItem("planet_data_chip");
    public static final Supplier<Drive> DEFLECTOR = module("debris_deflector", 0);
    public static final Supplier<Drive> SHIELD = module("thermal_radiation_shield", 0);

    private SpaceTravel() {}

    public static void register(IEventBus bus) {
        for (int tier = 1; tier <= 8; tier++) DRIVES.add(module("rocket_drive_" + tier, tier));
        for (var body : SpaceBody.values()) {
            if (body != SpaceBody.EARTH) CHIPS.put(body, ITEMS.registerSimpleItem(body.path() + "_data_chip"));
        }
        ITEMS.register(bus);
        MODULES.register(bus);
    }

    private static Supplier<Drive> module(String id, int tier) {
        var item = ITEMS.registerItem(id, p -> new Drive(p.stacksTo(1), tier));
        MODULES.register(id, item::get);
        return item;
    }

    public static Drive drive(int tier) { return DRIVES.get(tier - 1).get(); }
    public static Item chip(SpaceBody body) { return CHIPS.get(body).get(); }

    public static final class Drive extends Item implements RocketModule {
        private final int tier;
        private Drive(Properties properties, int tier) {
            super(properties);
            this.tier = tier;
        }
        @Override
        public RocketFeature getRocketFeature() { return RocketFeature.OTHER; }
    }

    public static @Nullable Component failure(@Nullable Player player, Iterable<RocketModule> modules,
                                               ResourceKey<Level> destination) {
        var body = SpaceBody.of(destination);
        if (body == null || body == SpaceBody.EARTH || player != null && player.isCreative()) return null;
        if (player == null || !PlanetDiscovery.unlocked(player, body)) {
            return Component.translatable("gtoceum_core.space.unknown", Component.translatable(body.translationKey()), body.tier());
        }
        return equipment(body, modules);
    }

    public static @Nullable Component equipment(SpaceBody body, Iterable<RocketModule> modules) {
        int tier = 0;
        var special = switch (body) {
            case SATURN_RING -> DEFLECTOR.get();
            case SOLAR_SURFACE -> SHIELD.get();
            default -> null;
        };
        boolean protectedFlight = special == null;
        for (var module : modules) {
            if (module instanceof Drive drive) tier = Math.max(tier, drive.tier);
            if (module == special) protectedFlight = true;
        }
        if (tier < body.tier()) return Component.translatable("gtoceum_core.space.drive", body.tier());
        if (!protectedFlight) return Component.translatable("gtoceum_core.space.module", special.getDefaultInstance().getHoverName());
        return null;
    }
}
