// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.common.data.GTDamageTypes;
import com.gregtechceu.gtceu.common.data.GTItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.exodusstudio.stellaris.common.data.PlanetsData;
import org.exodusstudio.stellaris.common.entities.vehicles.RocketEntity;
import org.exodusstudio.stellaris.common.utils.OxygenUtils;
import org.exodusstudio.stellaris.common.utils.Utils;

/** Arrival protection is separate from the equipment installed on a rocket. */
public final class SpaceHazards {
    private SpaceHazards() {}

    enum Exposure {
        NONE(0), COLD(0), HEAT(0), RING(512), SOLAR(2048);
        final int cost;
        Exposure(int cost) { this.cost = cost; }
    }

    static Exposure exposure(ServerLevel level, net.minecraft.core.BlockPos pos) {
        var body = SpaceBody.of(level.dimension());
        if (body == null || body == SpaceBody.EARTH && level.dimension() == body.surface()) return Exposure.NONE;
        boolean pressurized = OxygenUtils.isOxygenated(level, pos);
        if (body == SpaceBody.SOLAR_SURFACE || body == SpaceBody.SATURN_RING) {
            if (pressurized && level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > pos.getY() + 1)
                return Exposure.NONE;
            return body == SpaceBody.SATURN_RING ? Exposure.RING : Exposure.SOLAR;
        }
        if (pressurized) return Exposure.NONE;
        var planet = PlanetsData.getPlanet(level.dimension());
        if (planet == null || planet.temperature().isEmpty()) return Exposure.NONE;
        var temperature = planet.temperature().get();
        var timeline = level.registryAccess().get(ResourceKey.create(Registries.TIMELINE, level.dimension().identifier()));
        float degrees = timeline.isPresent() && level.dimensionType().defaultClock().isPresent()
                ? Utils.getCurrentTemperature(planet, timeline.get(), level)
                : (temperature.dayTimeTemperature() + temperature.nightTimeTemperature()) / 2f;
        if (degrees > 60) return Exposure.HEAT;
        return degrees < -50 ? Exposure.COLD : Exposure.NONE;
    }

    static boolean protect(ServerPlayer player, Exposure exposure) {
        return protect(player, exposure, false);
    }

    public static boolean safeArrival(ServerPlayer player, ServerLevel level, net.minecraft.core.BlockPos feet) {
        if (player.isCreative() || player.getAbilities().invulnerable) return true;
        return (OxygenUtils.hasBreathableAtmosphere(level) || OxygenUtils.isOxygenated(level, feet)
                || Utils.isLivingInSpaceSuit(player)) && protect(player, exposure(level, feet), true);
    }

    private static boolean protect(ServerPlayer player, Exposure exposure, boolean simulate) {
        if (exposure == Exposure.NONE) return true;
        if (!Utils.isLivingInSpaceSuit(player)) return false;
        if (exposure.cost == 0) return true;
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!chest.is(GTItems.QUANTUM_CHESTPLATE.asItem()) &&
                !(exposure == Exposure.RING && chest.is(GTItems.NANO_CHESTPLATE.asItem()))) return false;
        var battery = GTCapabilityHelper.getElectricItem(chest);
        return battery != null && battery.canUse(exposure.cost) &&
                battery.discharge(exposure.cost, battery.getTier(), true, false, simulate) == exposure.cost;
    }

    static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) apply(player);
    }

    static void apply(ServerPlayer player) {
        if (!player.isAlive() || player.isCreative() || player.isSpectator() || player.getAbilities().invulnerable ||
                player.getVehicle() instanceof RocketEntity) return;
        var level = player.level();
        var risk = exposure(level, player.blockPosition());
        if (protect(player, risk)) return;
        player.sendOverlayMessage(Component.translatable(switch (risk) {
            case SOLAR -> "gtoceum_core.space.hazard_solar";
            case RING -> "gtoceum_core.space.hazard_ring";
            default -> "gtoceum_core.space.hazard_temperature";
        }));
        var source = switch (risk) {
            case COLD -> level.damageSources().freeze();
            case SOLAR, RING -> level.damageSources().source(GTDamageTypes.RADIATION);
            default -> level.damageSources().source(GTDamageTypes.HEAT);
        };
        player.hurtServer(level, source, risk == Exposure.SOLAR ? 4 : 2);
    }
}
