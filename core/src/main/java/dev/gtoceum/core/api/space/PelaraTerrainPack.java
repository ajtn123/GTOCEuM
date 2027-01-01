// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Add local density functions and a noise router only for Pelara. */
final class PelaraTerrainPack extends EmptyPackResources {
    private static final String TERRALITH = "terralith";
    private final Map<Identifier, byte[]> data = new HashMap<>();

    static void add(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA || !ModList.get().isLoaded(TERRALITH)) return;
        var info = new PackLocationInfo("mod/gtoceum_core:space/terrain", Component.translatable("pack.gtoceum_core.terrain"),
                PackSource.BUILT_IN, Optional.empty());
        var pack = Pack.readMetaAndCreate(info, BuiltInPackSource.fixedResources(new PelaraTerrainPack(info)),
                PackType.SERVER_DATA, new PackSelectionConfig(true, Pack.Position.TOP, false));
        event.addRepositorySource(out -> out.accept(Objects.requireNonNull(pack)));
    }

    private PelaraTerrainPack(PackLocationInfo info) {
        super(info, new PackMetadataSection(info.title(), SharedConstants.getCurrentVersion().packVersion(PackType.SERVER_DATA).minorRange()));
        try (var vanilla = ServerPacksSource.createVanillaPackSource()) {
            new PelaraTerrain(vanilla, this::put).build(template("pelara/continents"));
        }
    }

    private static JsonObject template(String name) {
        String path = "/space/" + name + ".json";
        return read(() -> Objects.requireNonNull(PelaraTerrainPack.class.getResourceAsStream(path), path));
    }

    static JsonObject terrain(Identifier id, PackResources vanilla) {
        var contents = ModList.get().getModContainerById(TERRALITH).orElseThrow().getModInfo().getOwningFile().getFile().getContents();
        var entry = contents.get("data/" + id.getNamespace() + "/" + id.getPath());
        if (entry != null) return read(entry::open);
        return read(Objects.requireNonNull(vanilla.getResource(PackType.SERVER_DATA, id), id::toString));
    }

    private static JsonObject read(IoSupplier<InputStream> stream) {
        try (var reader = new InputStreamReader(stream.get(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private void put(Identifier id, JsonObject object) {
        data.put(id, object.toString().getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.SERVER_DATA ? Set.of(GtoceumCore.ID, "minecraft") : Set.of();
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
