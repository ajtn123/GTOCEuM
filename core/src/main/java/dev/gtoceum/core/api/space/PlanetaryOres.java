// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at d34d1408:
// src/main/java/com/gtocore/api/data/tag/GTOTagPrefix.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Delegate ore layers and material restrictions to Mineralogy. Core supplies destinations and enables packs.
package dev.gtoceum.core.api.space;

import cc.aoii.mineralogy.gto.OreLayers;
import cc.aoii.mineralogy.gto.VeinPack;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import dev.gtoceum.core.CoreRegistration;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/** Bind Mineralogy's ore catalog to the pack's destinations. Mineralogy also supplies planetary reservoirs. */
public final class PlanetaryOres {
    private static final OreLayers LAYERS = new OreLayers();

    private PlanetaryOres() {}

    public static void addPacks(AddPackFindersEvent event) {
        VeinPack.OVERWORLD.add(event);
        VeinPack.STELLARIS.add(event);
        VeinPack.ALFHEIM.add(event);
        PelaraTerrainPack.add(event);
        if (SpaceBody.MOON.installed()) {
            // The same pack holds the server's planet records and the client's names for them.
            event.addPackFinders(GtoceumCore.id("space/stellaris"), event.getPackType(),
                    Component.translatable("pack.gtoceum_core.planet_records"), PackSource.BUILT_IN, true, Pack.Position.TOP);
        }
    }

    public static void init() {
        LAYERS.register(CoreRegistration.REGISTRATE, VeinPack.STELLARIS.enabled()
                ? Arrays.stream(SpaceBody.values()).map(SpaceBody::surface).toList()
                : List.of());
    }

    public static void restrictMaterials() {
        LAYERS.restrictMaterials();
    }

    public static @Nullable TagPrefix prefix(SpaceBody body) {
        return LAYERS.prefix(body.surface());
    }

    public static @Nullable TagPrefix prefix(ResourceKey<Level> dimension) {
        var body = SpaceBody.of(dimension);
        return LAYERS.prefix(body == null ? dimension : body.surface());
    }
}
