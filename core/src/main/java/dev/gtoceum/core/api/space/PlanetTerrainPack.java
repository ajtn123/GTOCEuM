// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.resource.EmptyPackResources;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Build the two planets independently from the installed mods. This keeps Terralith data out of
 * the distributed JAR and avoids changing the biomes and density functions shared by other worlds.
 */
final class PlanetTerrainPack extends EmptyPackResources {
    private static final String ORBITS = "stellaris_far_orbits";
    private static final String TERRALITH = "terralith";
    private static final String LOCAL = "gtoceum_core:viridia/";
    private static final String FOREST = "terralith:yosemite/oaks";
    private static final String DIMENSION = "dimension/barnarda_c.json";
    private static final String SETTINGS = "worldgen/noise_settings/barnarda_c.json";
    private static final List<String> LAND = List.of("yosemite_lowlands", "warm_river", "blooming_valley", "cloud_forest", "orchid_swamp");
    private static final List<String> COAST = List.of("beach", "lukewarm_ocean", "deep_lukewarm_ocean");
    private static final Set<String> OMIT = Set.of("minecraft:monster_room", "minecraft:monster_room_deep",
            "minecraft:fossil_upper", "minecraft:fossil_lower", "minecraft:amethyst_geode");
    private final Map<Identifier, byte[]> data = new HashMap<>();

    static void add(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA || !ModList.get().isLoaded(TERRALITH)) return;
        var info = new PackLocationInfo("mod/gtoceum_core:space/terrain", Component.translatable("pack.gtoceum_core.terrain"),
                PackSource.BUILT_IN, Optional.empty());
        var pack = Pack.readMetaAndCreate(info, BuiltInPackSource.fixedResources(new PlanetTerrainPack(info)),
                PackType.SERVER_DATA, new PackSelectionConfig(true, Pack.Position.TOP, false));
        event.addRepositorySource(out -> out.accept(Objects.requireNonNull(pack)));
    }

    private PlanetTerrainPack(PackLocationInfo info) {
        super(info, new PackMetadataSection(info.title(), SharedConstants.getCurrentVersion().packVersion(PackType.SERVER_DATA).minorRange()));
        try (var vanilla = ServerPacksSource.createVanillaPackSource()) {
            new PelaraTerrain(vanilla, this::put).build(template("pelara/continents"));
            if (SpaceBody.BARNARDA_C.installed()) viridia(vanilla);
        }
    }

    // The new biomes intentionally inherit no tags. Those tags would enable Overworld structures and ores.
    private void viridia(PackResources vanilla) {
        var dimension = mod(ORBITS, DIMENSION);
        dimension.getAsJsonObject("generator").add("biome_source", template("viridia/climate"));
        put(Identifier.fromNamespaceAndPath(ORBITS, DIMENSION), dimension);

        var settings = mod(ORBITS, SETTINGS);
        settings.addProperty("ore_veins_enabled", false);
        // Retain Far Orbits' bedrock rule and terrain, replace its single-biome grass check.
        settings.getAsJsonObject("surface_rule").getAsJsonArray("sequence").set(1, template("viridia/surface"));
        put(Identifier.fromNamespaceAndPath(ORBITS, SETTINGS), settings);

        for (String name : LAND) {
            biome(name, mod(TERRALITH, "worldgen/biome/" + name + ".json"));
        }
        for (String name : COAST) {
            var key = Identifier.withDefaultNamespace("worldgen/biome/" + name + ".json");
            biome(name, read(Objects.requireNonNull(vanilla.getResource(PackType.SERVER_DATA, key), key::toString)));
        }
        lowlandTrees();
        // Keep water production separate from tags which would also bring in structures.
        pumpBiomes("aquatic", "warm_river", "beach", "lukewarm_ocean", "deep_lukewarm_ocean");
        pumpBiomes("wet", "orchid_swamp");
        pumpBiomes("temperate", "yosemite_lowlands", "blooming_valley", "cloud_forest");
        if (ModList.get().isLoaded("apotheosis")) {
            // Apotheosis injects these into nearly every biome during the ADD phase.
            // Remove them from the local biomes only, after biome modifiers have run.
            var remove = new JsonObject();
            remove.addProperty("type", "neoforge:remove_features");
            var biomes = new JsonArray();
            for (String name : LAND) biomes.add(LOCAL + name);
            for (String name : COAST) biomes.add(LOCAL + name);
            remove.add("biomes", biomes);
            var features = new JsonArray();
            for (String feature : List.of("boss_dungeon", "boss_dungeon_2", "rogue_spawner")) {
                features.add("apotheosis:" + feature);
                features.add("apotheosis:" + feature + "_deep");
            }
            remove.add("features", features);
            put(GtoceumCore.id("neoforge/biome_modifier/viridia_no_dungeons.json"), remove);
        }
    }

    private void pumpBiomes(String category, String... biomes) {
        var tag = new JsonObject();
        var values = new JsonArray();
        for (String name : biomes) values.add(LOCAL + name);
        tag.add("values", values);
        put(Identifier.fromNamespaceAndPath("gtceu", "tags/worldgen/biome/water_pump/" + category + ".json"), tag);
    }

    private void biome(String name, JsonObject biome) {
        boolean lowlands = name.equals("yosemite_lowlands");
        boolean replaced = false;
        for (JsonElement step : biome.getAsJsonArray("features")) {
            var features = step.getAsJsonArray().asList();
            // Dungeons and fossils are features, so omitting structure tags alone is insufficient.
            features.removeIf(entry -> entry.isJsonPrimitive() && (OMIT.contains(entry.getAsString()) ||
                    entry.getAsString().startsWith("minecraft:ore_")));
            if (lowlands) {
                int forest = features.indexOf(new JsonPrimitive(FOREST));
                if (forest >= 0) {
                    features.set(forest, new JsonPrimitive(LOCAL + "oaks"));
                    replaced = true;
                }
            }
        }
        if (lowlands && !replaced) throw new IllegalStateException("Missing lowland tree selector " + FOREST);
        local("biome", name, biome);
    }

    private void lowlandTrees() {
        // Local copies preserve the height/foliage placers, selection odds and placement filters.
        // The spruce and birch branches, fallen tree and all other biomes keep their original IDs.
        for (String tree : List.of("oak", "oak_mega", "oaks")) {
            var placed = mod(TERRALITH, "worldgen/placed_feature/yosemite/" + tree + ".json");
            placed.addProperty("feature", LOCAL + tree);
            local("placed_feature", tree, placed);
            var configured = mod(TERRALITH, "worldgen/configured_feature/yosemite/" + tree + ".json");
            var config = configured.getAsJsonObject("config");
            if (tree.equals("oaks")) {
                config.addProperty("default", LOCAL + "oak");
                for (var option : config.getAsJsonArray("features")) {
                    var branch = option.getAsJsonObject();
                    if (branch.get("feature").getAsString().equals("terralith:yosemite/oak_mega")) {
                        branch.addProperty("feature", LOCAL + "oak_mega");
                    }
                }
            } else {
                config.getAsJsonObject("trunk_provider").getAsJsonObject("state").addProperty("Name", ORBITS + ":barnarda_c_log");
                config.getAsJsonObject("foliage_provider").getAsJsonObject("state").addProperty("Name", ORBITS + ":barnarda_c_leaves");
            }
            local("configured_feature", tree, configured);
        }
    }

    private static JsonObject template(String name) {
        String path = "/space/" + name + ".json";
        return read(() -> Objects.requireNonNull(PlanetTerrainPack.class.getResourceAsStream(path), path));
    }

    static JsonObject terrain(Identifier id, PackResources vanilla) {
        var contents = ModList.get().getModContainerById(TERRALITH).orElseThrow().getModInfo().getOwningFile().getFile().getContents();
        var entry = contents.get("data/" + id.getNamespace() + "/" + id.getPath());
        if (entry != null) return read(entry::open);
        return read(Objects.requireNonNull(vanilla.getResource(PackType.SERVER_DATA, id), id::toString));
    }

    private static JsonObject mod(String namespace, String name) {
        var contents = ModList.get().getModContainerById(namespace).orElseThrow().getModInfo().getOwningFile().getFile().getContents();
        String path = "data/" + namespace + "/" + name;
        return read(Objects.requireNonNull(contents.get(path), path)::open);
    }

    private static JsonObject read(IoSupplier<InputStream> stream) {
        try (var reader = new InputStreamReader(stream.get(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private void local(String registry, String name, JsonObject object) {
        put(GtoceumCore.id("worldgen/" + registry + "/viridia/" + name + ".json"), object);
    }

    private void put(Identifier id, JsonObject object) {
        data.put(id, object.toString().getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.SERVER_DATA ? Set.of(GtoceumCore.ID, ORBITS, "minecraft", "gtceu") : Set.of();
    }

    @Override
    public @Nullable IoSupplier<InputStream> getResource(PackType type, Identifier id) {
        byte[] bytes = data.get(id);
        return type == PackType.SERVER_DATA && bytes != null ? () -> new ByteArrayInputStream(bytes) : null;
    }

    @Override
    public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
        if (type != PackType.SERVER_DATA) return;
        data.forEach((id, bytes) -> {
            if (id.getNamespace().equals(namespace) && (path.isEmpty() || id.getPath().startsWith(path + "/"))) {
                output.accept(id, () -> new ByteArrayInputStream(bytes));
            }
        });
    }
}
