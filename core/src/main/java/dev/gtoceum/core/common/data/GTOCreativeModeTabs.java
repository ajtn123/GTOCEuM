// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.data;

import com.gregtechceu.gtceu.common.data.GTCreativeModeTabs.RegistrateDisplayItemsGenerator;
import com.tterrag.registrate.util.entry.RegistryEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;

import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

/** GTOCEuM Core's creative tabs. Declaring a tab makes it the tab for the entries declared after it. */
public final class GTOCreativeModeTabs {
    private GTOCreativeModeTabs() {}

    public static final RegistryEntry<CreativeModeTab, CreativeModeTab> ITEM = REGISTRATE.defaultCreativeTab("item",
            builder -> builder.displayItems(new RegistrateDisplayItemsGenerator("item", REGISTRATE))
                    .icon(() -> GTOItems.PULSATING_CRYSTAL.asStack())
                    .title(Component.translatable("itemGroup.gtoceum_core.item"))
                    .build())
            .register();

    public static void init() {}
}
