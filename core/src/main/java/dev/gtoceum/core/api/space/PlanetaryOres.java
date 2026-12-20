// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at d34d1408:
// src/main/java/com/gtocore/api/data/tag/GTOTagPrefix.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Resolve host stone lazily by ID and restrict Modern's ore blocks to actual vein materials.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.block.OreBlock;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconType;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.data.worldgen.SimpleWorldGenLayer;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import com.gregtechceu.gtceu.api.registry.registrate.entry.TagPrefixEntry;
import com.gregtechceu.gtceu.utils.TagUtil;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

public final class PlanetaryOres {
    private static final Map<SpaceBody, TagPrefixEntry> PREFIXES = new EnumMap<>(SpaceBody.class);
    private static final ResourceKey<Level> ALFHEIM = ResourceKey.create(Registries.DIMENSION,
            Identifier.fromNamespaceAndPath("masterfulbotany", "alfheim"));
    private static @Nullable TagPrefixEntry alfheim;

    private PlanetaryOres() {}

    public static void addPacks(AddPackFindersEvent event) {
        if (SpaceBody.MOON.installed()) addPack(event, "stellaris");
        if (SpaceBody.MARS.installed()) addPack(event, "mars");
        if (SpaceBody.IO.installed()) addPack(event, "stellaris_far_orbits");
        if (alfheimInstalled()) event.addPackFinders(GtoceumCore.id("magic/alfheim"), PackType.SERVER_DATA,
                Component.literal("GTOCEuM Alfheim deposits"), PackSource.BUILT_IN, true, Pack.Position.TOP);
    }

    private static boolean alfheimInstalled() {
        return net.neoforged.fml.ModList.get().isLoaded("masterfulbotany");
    }

    private static void addPack(AddPackFindersEvent event, String profile) {
        event.addPackFinders(GtoceumCore.id("space/" + profile), PackType.SERVER_DATA,
                Component.literal("GTOCEuM planetary deposits (" + profile + ")"),
                PackSource.BUILT_IN, true, Pack.Position.TOP);
    }

    public static void init() {
        for (var body : SpaceBody.values()) {
            if (!body.installed() || (body != SpaceBody.BARNARDA_C && PlanetaryMaterials.forBody(body).isEmpty())) continue;
            var stone = body.surface().identifier().withSuffix("_stone");
            REGISTRATE.simple(body.path(), GTRegistries.Keys.WORLD_GEN_LAYER,
                    () -> new SimpleWorldGenLayer(GtoceumCore.id(body.path()),
                            () -> body == SpaceBody.GLACIO || body == SpaceBody.MOON ?
                                    new TagMatchTest(TagKey.create(Registries.BLOCK,
                                            GtoceumCore.id(body.path() + "_ore_replaceables"))) :
                                    new BlockMatchTest(body == SpaceBody.BARNARDA_C ? Blocks.STONE :
                                    BuiltInRegistries.BLOCK.getValue(stone)), Set.of(body.surface())));
            if (body == SpaceBody.BARNARDA_C) continue;
            PREFIXES.put(body, prefix(stone.getPath(), stone,
                    Character.toUpperCase(body.path().charAt(0)) + body.path().substring(1)));
        }
        if (!alfheimInstalled()) return;
        var livingrock = Identifier.fromNamespaceAndPath("botania", "livingrock");
        REGISTRATE.simple("alfheim", GTRegistries.Keys.WORLD_GEN_LAYER,
                () -> new SimpleWorldGenLayer(GtoceumCore.id("alfheim"),
                        () -> new BlockMatchTest(BuiltInRegistries.BLOCK.getValue(livingrock)), Set.of(ALFHEIM)));
        alfheim = prefix("living_rock", livingrock, "Livingrock");
    }

    private static TagPrefixEntry prefix(String name, Identifier stone, String lang) {
        // The standard ore prefix resolves c:ores/<material> even for ignored pairs. That would
        // trigger hammer and macerator recipes for a stone with no matching block.
        return REGISTRATE.tagPrefix(name)
                .customTagPath("ores/%s", (prefix, material) -> TagUtil.createItemTag(
                        (prefix.isIgnored(material) ? "ores_in_ground/" + name + "/" : "ores/") + material.getName()))
                .prefixOnlyTagPath("ores_in_ground/%s").unformattedTagPath("ores")
                .materialIconType(MaterialIconType.ore).miningToolTag(BlockTags.MINEABLE_WITH_PICKAXE)
                .unificationEnabled(true).blockConstructor(OreBlock::new)
                .generationCondition(TagPrefix.Conditions.hasOreProperty)
                .lang(lang + " %s Ore")
                .registerOre(() -> BuiltInRegistries.BLOCK.getValue(stone).defaultBlockState(), null,
                        BlockBehaviour.Properties.of().mapColor(MapColor.STONE).requiresCorrectToolForDrops()
                                .strength(3.0F, 3.0F), stone.withPrefix("block/"))
                .register();
    }

    /** Modern's ore block registration uses the ignore list, independent of the prefix generation predicate. */
    public static void restrictMaterials() {
        PREFIXES.forEach((body, entry) -> restrict(entry, PlanetaryMaterials.forBody(body)));
        if (alfheim != null) restrict(alfheim, PlanetaryMaterials.forAlfheim());
    }

    private static void restrict(TagPrefixEntry entry, Set<MaterialRegistryEntry> materials) {
        var allowed = materials.stream().map(holder -> holder.get()).collect(Collectors.toSet());
        for (var material : GTRegistries.MATERIALS) {
            if (!allowed.contains(material)) entry.value().setIgnored(material);
        }
    }

    public static @Nullable TagPrefix prefix(SpaceBody body) {
        var entry = PREFIXES.get(body);
        return entry == null ? null : entry.value();
    }

    /** The ore prefix of a dimension with its own host stone. */
    public static @Nullable TagPrefix prefix(ResourceKey<Level> dimension) {
        if (dimension.equals(ALFHEIM)) return alfheim == null ? null : alfheim.value();
        var body = SpaceBody.of(dimension);
        return body == null ? null : prefix(body);
    }
}
