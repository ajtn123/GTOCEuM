// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.data;

import com.gregtechceu.gtceu.common.data.GTCreativeModeTabs.RegistrateDisplayItemsGenerator;
import com.tterrag.registrate.util.entry.RegistryEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;

import dev.gtoceum.core.common.data.machines.MultiBlockA;

import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

/** GTOCEuM Core's creative tabs. GTOItems and GTOBlocks each pick their tab before declaring their entries, and the core picks the machine tab before GTOMachines declares the machines. */
public final class GTOCreativeModeTabs {
    private GTOCreativeModeTabs() {}

    public static final RegistryEntry<CreativeModeTab, CreativeModeTab> ITEM = REGISTRATE.defaultCreativeTab("item",
            builder -> builder.displayItems(new RegistrateDisplayItemsGenerator("item", REGISTRATE))
                    .icon(() -> GTOItems.PULSATING_CRYSTAL.asStack())
                    .title(Component.translatable("itemGroup.gtoceum_core.item"))
                    .build())
            .register();

    public static final RegistryEntry<CreativeModeTab, CreativeModeTab> BLOCK = REGISTRATE.defaultCreativeTab("block",
            builder -> builder.displayItems(new RegistrateDisplayItemsGenerator("block", REGISTRATE))
                    .icon(() -> GTOBlocks.IRIDIUM_CASING.asStack())
                    .title(Component.translatable("itemGroup.gtoceum_core.block"))
                    .withTabsBefore(ITEM.getKey())
                    .build())
            .register();

    public static final RegistryEntry<CreativeModeTab, CreativeModeTab> MACHINE = REGISTRATE.defaultCreativeTab(
            "machine",
            builder -> builder.displayItems(new RegistrateDisplayItemsGenerator("machine", REGISTRATE))
                    .icon(() -> MultiBlockA.EVAPORATION_PLANT.asStack())
                    .title(Component.translatable("itemGroup.gtoceum_core.machine"))
                    .withTabsBefore(BLOCK.getKey())
                    .build())
            .register();

    public static void init() {}
}
