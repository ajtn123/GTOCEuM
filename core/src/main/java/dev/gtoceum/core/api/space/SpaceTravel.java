// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.common.data.GTOFluids;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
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
    public static final boolean HAS_STATS = SpaceTravel.class.getClassLoader().getResource(
            "org/exodusstudio/stellaris/common/modules/rocket/RocketStats.class") != null;
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GtoceumCore.ID);
    private static final DeferredRegister<RocketModule> MODULES = DeferredRegister.create(
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath("stellaris", "rocket_modules")), GtoceumCore.ID);
    private static final List<Supplier<Drive>> DRIVES = new ArrayList<>();
    private static final Map<SpaceBody, Supplier<Item>> CHIPS = new EnumMap<>(SpaceBody.class);
    public static final Supplier<Item> BLANK = ITEMS.registerSimpleItem("planet_data_chip");
    public static final Supplier<RocketModule> DEFLECTOR = specialModule("debris_deflector");
    public static final Supplier<RocketModule> SHIELD = specialModule("thermal_radiation_shield");

    private SpaceTravel() {}

    public static void register(IEventBus bus) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SpaceHazards::tick);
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

    private static Supplier<RocketModule> specialModule(String id) {
        var item = ITEMS.registerItem(id, p -> new Special(p.stacksTo(1)));
        MODULES.register(id, item::get);
        return item::get;
    }

    public static Drive drive(int tier) { return DRIVES.get(tier - 1).get(); }
    public static Item chip(SpaceBody body) { return CHIPS.get(body).get(); }

    private static final class Special extends Item implements RocketModule {
        private Special(Properties properties) { super(properties); }
        @Override public RocketFeature getRocketFeature() { return RocketFeature.OTHER; }
    }

    public static final class Drive extends Item implements RocketModule.CustomFuelModule {
        private final int tier;
        private Drive(Properties properties, int tier) {
            super(properties);
            this.tier = tier;
        }
        public int tier() { return tier; }
        @Override
        public RocketFeature getRocketFeature() { return RocketFeature.MOTOR; }

        /** The drive is also the matching tier's fuel module. */
        @Override
        public Fluid getFuel() { return fuelFluid(tier); }

        // Added by Stellaris 2.1. The stable API only declares getFuel().
        public float getFuelCostMultiplier() { return 1.0f; }
    }

    /** Returns the fuel accepted by the matching drive, for recipes and integrations. */
    public static Fluid fuelFluid(int tier) {
        return switch (tier) {
            case 1 -> com.gregtechceu.gtceu.common.data.GTMaterials.RocketFuel.getFluid();
            case 2 -> GTOMaterials.RocketFuelRp1.getFluid();
            case 3 -> GTOMaterials.DenseHydrazineFuelMixture.getFluid();
            case 4 -> GTOMaterials.RocketFuelCn3h7o3.getFluid();
            case 5 -> GTOMaterials.RocketFuelH8n4c2o4.getFluid();
            case 6 -> GTOFluids.CRYO_FUEL.getSource();
            case 7, 8 -> GTOMaterials.StellarEnergyRocketFuel.getFluid();
            default -> throw new IllegalArgumentException("Rocket drive tier must be in [1, 8], got " + tier);
        };
    }

    public static int driveTier(Iterable<RocketModule> modules) {
        int tier = 0;
        for (var module : modules) if (module instanceof Drive drive) tier = Math.max(tier, drive.tier());
        return tier;
    }

    public static int launchCost(int tier) { return 1000 + 250 * Math.max(0, tier - 1); }

    // The 2.1 record is absent from the release compile classpath.
    public static Object boostStats(Object stats, int tier) {
        try {
            var type = stats.getClass();
            int capacity = (int) type.getMethod("tankCapacity").invoke(stats);
            float cost = (float) type.getMethod("fuelCostMultiplier").invoke(stats);
            return type.getConstructor(int.class, float.class).newInstance(capacity + tier * 1000, cost);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unsupported Stellaris rocket stats", e);
        }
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

    public static @Nullable RocketModule requiredModule(SpaceBody body) {
        return switch (body) {
            case SATURN_RING -> DEFLECTOR.get();
            case SOLAR_SURFACE -> SHIELD.get();
            default -> null;
        };
    }

    public static @Nullable Component equipment(SpaceBody body, Iterable<RocketModule> modules) {
        var special = requiredModule(body);
        if (driveTier(modules) < body.tier()) return Component.translatable("gtoceum_core.space.drive", body.tier());
        if (special == null) return null;
        for (var module : modules) if (module == special) return null;
        return Component.translatable("gtoceum_core.space.module", special.asItem().getDefaultInstance().getHoverName());
    }
}
