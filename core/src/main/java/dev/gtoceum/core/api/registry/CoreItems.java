// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry;

import java.util.Locale;
import java.util.function.IntFunction;
import java.util.function.Supplier;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;
import com.gregtechceu.gtceu.api.item.ComponentItem;
import com.gregtechceu.gtceu.api.cover.CoverDefinition;
import dev.gtoceum.core.common.cover.AirVentCover;
import dev.gtoceum.core.common.cover.HeatDetectorCover;
import dev.gtoceum.core.common.cover.HeatInterfaceCover;
import dev.gtoceum.core.common.cover.SteamPumpCover;
import dev.gtoceum.core.common.item.CoverInspectorBehavior;
import dev.gtoceum.core.common.item.GrassHarvesterBehaviour;
import com.gregtechceu.gtceu.api.item.component.ElectricStats;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.cover.ConveyorCover;
import com.gregtechceu.gtceu.common.cover.RobotArmCover;
import com.gregtechceu.gtceu.common.cover.PumpCover;
import com.gregtechceu.gtceu.common.cover.FluidRegulatorCover;
import com.gregtechceu.gtceu.common.item.behavior.CoverPlaceBehavior;
import com.gregtechceu.gtceu.client.renderer.cover.IOCoverRenderer;
import com.gregtechceu.gtceu.client.renderer.cover.SimpleCoverRenderer;
import com.gregtechceu.gtceu.GTCEu;
import com.tterrag.registrate.builders.ItemBuilder;
import com.tterrag.registrate.util.entry.ItemEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;

import dev.gtoceum.core.GtoceumCore;
import dev.gtoceum.core.api.lang.ItemTooltips;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;
import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

/**
 * Registers GTOCEuM Core's plain items. These stand in for GTOLib's item registration helpers.
 * <p>
 * Names come from the language files. {@code dev.ps1 port-items} writes them and the models and tags, because the core
 * does not run Registrate's data generators.
 */
public final class CoreItems {
    private CoreItems() {}

    public static ItemEntry<ComponentItem> amplifier(String id, int tier) {
        var cover = REGISTRATE.cover(id, (def, host, side) ->
                        new dev.gtoceum.core.common.cover.PowerAmplifierCover(def, host, side, tier),
                () -> () -> new SimpleCoverRenderer(GtoceumCore.id("block/cover/" + id)));
        return REGISTRATE.item(id, ComponentItem::new)
                .onRegister(value -> value.attachComponents(new CoverPlaceBehavior(cover)))
                .onRegister(value -> ItemTooltips.add(value, () -> Component.translatable(
                        "gtoceum_core.upgrade.amplifier", formatNumbers(1 + 0.5 * tier)))).register();
    }

    public static ItemEntry<Item> upgrade(String id, boolean speed) {
        return REGISTRATE.item(id, properties -> (Item) new dev.gtoceum.core.common.item.UpgradeModuleItem(properties, speed))
                .onRegister(item -> ItemTooltips.add(item, () -> Component.translatable("gtoceum_core.upgrade.levels")))
                .register();
    }

    public static ItemEntry<Item> slotEnhancer(String id) {
        return REGISTRATE.item(id, properties -> (Item) new dev.gtoceum.core.common.item.SlotEnhancerItem(properties))
                .onRegister(item -> ItemTooltips.add(item, () -> Component.translatable("gtoceum_core.slot_enhancer.choose")))
                .onRegister(item -> ItemTooltips.add(item, () -> Component.translatable("gtoceum_core.slot_enhancer.spend",
                        formatNumbers(dev.gtoceum.core.common.item.SlotEnhancerItem.XP_PER_SLOT))))
                .register();
    }

    public static ItemEntry<ComponentItem> ulvCover(String id) {
        // Modern's pump rate formula rounds down to zero at ULV. Use the rates on GTO's component tooltips.
        var cover = REGISTRATE.cover(id, (def, host, side) -> switch (id) {
            case "ulv_electric_pump" -> new PumpCover(def, host, side, GTValues.ULV, 32);
            case "ulv_fluid_regulator" -> new FluidRegulatorCover(def, host, side, GTValues.ULV, 16);
            case "ulv_conveyor_module" -> new ConveyorCover(def, host, side, GTValues.ULV, 2);
            case "ulv_robot_arm" -> new RobotArmCover(def, host, side, GTValues.ULV, 2);
            default -> throw new IllegalArgumentException(id);
        }, () -> () -> {
            if (id.equals("ulv_electric_pump") || id.equals("ulv_fluid_regulator"))
                return IOCoverRenderer.PUMP_LIKE_COVER_RENDERER;
            String texture = "block/cover/" + (id.equals("ulv_robot_arm") ? "arm" : "conveyor");
            return new IOCoverRenderer(GTCEu.id(texture), null, GTCEu.id(texture + "_emissive"),
                    GTCEu.id(texture + "_inverted_emissive"));
        });
        return REGISTRATE.item(id, ComponentItem::new)
                .onRegister(value -> value.attachComponents(new CoverPlaceBehavior(cover)))
                .register();
    }

    public static ItemEntry<ComponentItem> battery(String id, int tier) {
        return battery(id, tier, Long.MAX_VALUE);
    }

    public static ItemEntry<ComponentItem> rotor(String id, int durability) {
        return REGISTRATE.item(id, ComponentItem::new).properties(p -> p.durability(durability)).register();
    }

    public static ItemEntry<ComponentItem> utilityCover(String id) {
        CoverDefinition.CoverBehaviourProvider factory = switch (id) {
            case "air_vent" -> AirVentCover::new;
            case "steam_pump" -> SteamPumpCover::new;
            case "heat_interface" -> HeatInterfaceCover::new;
            case "heat_detector_cover" -> HeatDetectorCover::new;
            default -> throw new IllegalArgumentException(id);
        };
        var cover = REGISTRATE.cover(id, factory, () -> () -> {
            var texture = GtoceumCore.id("block/cover/" + id);
            return id.equals("steam_pump")
                    ? new IOCoverRenderer(texture, texture.withSuffix("_inverted"), null, null)
                    : new SimpleCoverRenderer(texture);
        });
        return REGISTRATE.item(id, ComponentItem::new)
                .onRegister(item -> item.attachComponents(new CoverPlaceBehavior(cover)))
                .onRegister(item -> ItemTooltips.add(item, () -> Component.translatable("gtoceum_core.utilities." + id)))
                .register();
    }

    public static ItemEntry<Item> insulation(String id, ArmorType slot) {
        var base = ArmorMaterials.CHAINMAIL;
        var insulated = new ArmorMaterial(base.durability(), base.defense(), base.enchantmentValue(), base.equipSound(),
                base.toughness(), base.knockbackResistance(), base.repairIngredient(),
                ResourceKey.create(EquipmentAssets.ROOT_ID, GtoceumCore.id("heat_insulation")));
        return REGISTRATE.item(id, Item::new)
                .properties(p -> p.humanoidArmor(insulated, slot))
                .onRegister(item -> ItemTooltips.add(item, () -> Component.translatable("gtoceum_core.insulation")))
                .register();
    }

    public static ItemEntry<ComponentItem> fieldTool(String id) {
        var item = REGISTRATE.item(id, ComponentItem::new);
        switch (id) {
            case "grass_harvester" -> item.properties(p -> p.durability(128))
                    .onRegister(GTItems.attach(new GrassHarvesterBehaviour()));
            case "cover_inspector" -> item.properties(p -> p.stacksTo(1))
                    .onRegister(GTItems.attach(new CoverInspectorBehavior()));
            default -> throw new IllegalArgumentException(id);
        }
        return item.onRegister(value -> ItemTooltips.add(value,
                () -> Component.translatable("gtoceum_core.utilities." + id))).register();
    }

    public static ItemEntry<ComponentItem> chargerCover(String id) {
        var cover = REGISTRATE.cover(id, dev.gtoceum.core.common.cover.WirelessChargerCover::new,
                () -> () -> new SimpleCoverRenderer(GtoceumCore.id("block/cover/" + id)));
        return REGISTRATE.item(id, ComponentItem::new)
                .onRegister(item -> item.attachComponents(new CoverPlaceBehavior(cover)))
                .onRegister(item -> ItemTooltips.add(item, () -> Component.translatable("gtoceum_core.charger.cover")))
                .register();
    }

    public static ItemEntry<ComponentItem> drone(String id, int tier) {
        return REGISTRATE.item(id, ComponentItem::new)
                .onRegister(GTItems.attach(new dev.gtoceum.core.common.item.MaintenanceDrone(tier)))
                .register();
    }

    public static ItemEntry<ComponentItem> battery(String id, int tier, long capacity) {
        return REGISTRATE.item(id, ComponentItem::new)
                .onRegister(GTItems.attach(ElectricStats.createRechargeableBattery(capacity, tier)))
                .register();
    }

    /** Vacuum-frozen Ender Pearl for packs without Torchmaster. */
    public static final ItemEntry<Item> FROZEN_PEARL = item("frozen_pearl");
    // The retired Ad Astra mobs have no entity types in Stellaris. Keep the four reusable recipe keys distinct.
    public static final ItemEntry<Item> PYGRO_SAMPLE = item("pygro_sample");
    public static final ItemEntry<Item> PYGRO_BRUTE_SAMPLE = item("pygro_brute_sample");
    public static final ItemEntry<Item> MOGLER_SAMPLE = item("mogler_sample");
    public static final ItemEntry<Item> SULFUR_CREEPER_SAMPLE = item("sulfur_creeper_sample");

    /** A plain item. */
    public static ItemEntry<Item> item(String id) {
        return builder(id).register();
    }

    /** A plain item with a tooltip line, built each time the tooltip shows. */
    public static ItemEntry<Item> item(String id, Supplier<Component> tooltip) {
        return builder(id).onRegister(item -> ItemTooltips.add(item, tooltip)).register();
    }

    /**
     * A circuit for each tier from {@code low} to {@code high}, {@code <name>_<tier>}, indexed by tier, as GTOLib's
     * registerCircuits made them.
     */
    @SuppressWarnings("unchecked")
    public static ItemEntry<Item>[] circuits(String name, int low, int high, IntFunction<Component> tooltip) {
        ItemEntry<Item>[] entries = new ItemEntry[GTValues.VN.length];
        for (int tier = low; tier <= high; tier++) {
            int t = tier;
            entries[tier] = item(name + "_" + GTValues.VN[tier].toLowerCase(Locale.ROOT), () -> tooltip.apply(t));
        }
        return entries;
    }

    /** A plain item's builder, for items that set properties. */
    public static ItemBuilder<Item, GTRegistrate> builder(String id) {
        return REGISTRATE.item(id, Item::new);
    }
}
