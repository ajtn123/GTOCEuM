// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.gregtechceu.gtceu.api.data.chemical.material.event.PostMaterialEvent;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

import dev.gtoceum.core.api.data.material.GTOMaterialIconSet;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOCreativeModeTabs;
import dev.gtoceum.core.common.data.GTOEffects;
import dev.gtoceum.core.common.data.GTOElements;
import dev.gtoceum.core.common.data.GTOFluids;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import dev.gtoceum.core.common.data.GTOItems;
import dev.gtoceum.core.common.data.GTOMaterials;
import dev.gtoceum.core.common.data.material.GTMaterialExtend;
import dev.gtoceum.core.common.data.material.MaterialIgnored;

@Mod(GtoceumCore.ID)
public final class GtoceumCore {
    public static final String ID = "gtoceum_core";

    public GtoceumCore(IEventBus modBus) {
        // Registrate entries must be declared before the registry events fire.
        GTOElements.init();
        GTOMaterialIconSet.init();
        // Before GTOCore's materials, whose definitions read GregTech's Neutronium field as Amprosium.
        GTMaterialExtend.declare();
        GTOMaterials.init();
        GTOTagPrefix.init();
        GTOCreativeModeTabs.init();
        GTOItems.init();
        GTOBlocks.init();
        GTOFluids.init();
        GTOEffects.init(modBus);
        GTORecipeTypes.init();

        // Edits to GregTech's materials and prefixes. NeoForge runs each priority for every mod before the next one,
        // so HIGH runs after GregTech's own HIGHEST setup and before its alloy blast properties (NORMAL), which
        // read GTOCore's DISABLE_ALLOY_PROPERTY flags.
        modBus.addListener(EventPriority.HIGH, false, PostMaterialEvent.class, GTMaterialExtend::modify);
        modBus.addListener(EventPriority.HIGH, false, PostMaterialEvent.class, MaterialIgnored::init);
        modBus.addListener(EventPriority.HIGH, false, PostMaterialEvent.class, GTOTagPrefix::modifyGregTechPrefixes);
        LogUtils.getLogger().info("GTOCEuM Core initialized");
    }
}
