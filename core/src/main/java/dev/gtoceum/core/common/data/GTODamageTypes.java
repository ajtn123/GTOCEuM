// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/data/GTODamageTypes.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core. The damage types are under gtoceum_core.
// - The damage types are data files (data/gtoceum_core/damage_type/), which dev.ps1 port-fluids copies from GTOCore's
//   generated data, so the datagen bootstrap is left out.
// - Holders are looked up with 26.1's lookupOrThrow and getOrThrow.
// - The machine heat wave source takes the machine's name and temperature instead of GTOLib's IHeatContainer.
// - GTOCore's language keys are under gtoceum_core; the death.attack keys keep their names.
package dev.gtoceum.core.common.data;

import com.gregtechceu.gtceu.api.GTValues;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import dev.gtoceum.core.GtoceumCore;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

public final class GTODamageTypes {

    private GTODamageTypes() {}

    // keys
    private static final ResourceKey<DamageType> GENERIC = key("generic");
    public static final ResourceKey<DamageType> MACHINE_HEAT_WAVE = key("machine_heat_wave");
    private static final ResourceKey<DamageType> BLAST_FURNACE = key("blast_furnace");
    private static final ResourceKey<DamageType> BLAZING_PLASMA = key("blazing_plasma");
    private static final ResourceKey<DamageType> DRONE = key("drone");

    private static ResourceKey<DamageType> key(String id) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(GtoceumCore.ID, id));
    }

    private static Holder<DamageType> type(Entity entity, ResourceKey<DamageType> key) {
        return entity.level().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(key);
    }

    public static DamageSource getGenericDamageSource(Entity entity, Component customComponent, Runnable onDeath) {
        return new GenericDamageSource(type(entity, GENERIC), entity, customComponent, onDeath);
    }

    public static DamageSource getMachineHeatWaveDamageSource(Entity entity, Component machineName, int temperature) {
        return new MachineHeatWaveDamageSource(type(entity, MACHINE_HEAT_WAVE), machineName, temperature);
    }

    public static DamageSource getBlastFurnaceDamageSource(Entity entity) {
        return new BlastFurnaceDamageSource(type(entity, BLAST_FURNACE), entity);
    }

    public static DamageSource getBlazingPlasmaDamageSource(Entity entity) {
        return new DamageSource(type(entity, BLAZING_PLASMA), entity);
    }

    public static DamageSource getDroneDamageSource(Entity entity) {
        return new DroneDamageSource(type(entity, DRONE), entity);
    }

    private static final class BlastFurnaceDamageSource extends DamageSource {

        private BlastFurnaceDamageSource(Holder<DamageType> type, Entity entity) {
            super(type, entity);
        }

        @Override
        public @NotNull Component getLocalizedDeathMessage(@NotNull LivingEntity livingEntity) {
            if (livingEntity instanceof Player player) {
                return Component.translatable(GTValues.random().nextBoolean() ? BLAST_FURNACE_MSG_ID_1 : BLAST_FURNACE_MSG_ID_2, player.getDisplayName());
            }
            return super.getLocalizedDeathMessage(livingEntity);
        }
    }

    private static final class MachineHeatWaveDamageSource extends DamageSource {

        private final Component machineName;
        private final int temperature;

        private MachineHeatWaveDamageSource(Holder<DamageType> type, Component machineName, int temperature) {
            super(type);
            this.machineName = machineName;
            this.temperature = temperature;
        }

        @Override
        public @NotNull Component getLocalizedDeathMessage(@NotNull LivingEntity livingEntity) {
            if (livingEntity instanceof Player player) {
                return Component.translatable(MACHINE_HEAT_WAVE_MSG_ID, player.getDisplayName(), machineName,
                        formatNumbers(temperature));
            }
            return super.getLocalizedDeathMessage(livingEntity);
        }
    }

    private static final class GenericDamageSource extends DamageSource {

        private final Component customComponent;
        private final Runnable onDeath;

        private GenericDamageSource(Holder<DamageType> type, Entity entity, Component customComponent, Runnable onDeath) {
            super(type, entity);
            this.customComponent = customComponent;
            this.onDeath = onDeath;
        }

        @Override
        public @NotNull Component getLocalizedDeathMessage(@NotNull LivingEntity livingEntity) {
            this.onDeath.run();
            return this.customComponent;
        }
    }

    private static final class DroneDamageSource extends DamageSource {

        private DroneDamageSource(Holder<DamageType> type, Entity entity) {
            super(type, entity);
        }

        @Override
        public @NotNull Component getLocalizedDeathMessage(@NotNull LivingEntity livingEntity) {
            if (this.getEntity() != null) {
                return Component.translatable(DRONE_MSG_ID, livingEntity.getDisplayName(), this.getEntity().getDisplayName());
            } else {
                return Component.translatable(DRONE_MSG_NO_CAUSER_ID, livingEntity.getDisplayName());
            }
        }
    }

    private static final String BLAST_FURNACE_MSG_ID_1 = "gtoceum_core.death.attack.blast_furnace.1";
    private static final String BLAST_FURNACE_MSG_ID_2 = "gtoceum_core.death.attack.blast_furnace.2";
    private static final String MACHINE_HEAT_WAVE_MSG_ID = "gtoceum_core.death.attack.machine_heat_wave";
    private static final String BLAZING_PLASMA_MSG_ID = "death.attack.blazing_plasma";
    private static final String DRONE_MSG_ID = "death.attack.drone";
    private static final String DRONE_MSG_NO_CAUSER_ID = "death.attack.drone.no_cause";
}
