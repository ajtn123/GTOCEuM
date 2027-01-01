// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.gtoceum.core.GtoceumCore;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.ResourceFilterSection;
import net.minecraft.util.IdentifierPattern;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.resource.EmptyPackResources;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** Client assets that depend on which integrations are actually installed. */
@EventBusSubscriber(modid = GtoceumCore.ID, value = Dist.CLIENT)
public final class IntegrationResources extends EmptyPackResources {
    private static final String EXTENDED = "extendedae";
    private static final String GUIDE = "^ae2guide/(?:_[a-z_]+/)?epp_intro/";
    private static final Pattern SILICON = Pattern.compile(GUIDE + "silicon_block[.]md$");
    private static final String BOTANIA = "^(?:items|models/block(?:/flat)?)/(?:alfsteel|elementium|gaia|manasteel|terrasteel)_";
    private final Map<Identifier, IoSupplier<InputStream>> pages = new HashMap<>();
    private final MetadataSectionType.WithValue<ResourceFilterSection> filters;

    @SubscribeEvent
    public static void add(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        var info = new PackLocationInfo("mod/gtoceum_core:integrations",
                Component.translatable("pack.gtoceum_core.integrations"), PackSource.BUILT_IN, Optional.empty());
        var pack = Pack.readMetaAndCreate(info, BuiltInPackSource.fixedResources(new IntegrationResources(info)),
                PackType.CLIENT_RESOURCES, new PackSelectionConfig(true, Pack.Position.TOP, false));
        event.addRepositorySource(out -> out.accept(Objects.requireNonNull(pack)));
    }

    private IntegrationResources(PackLocationInfo info) {
        super(info, new PackMetadataSection(info.title(), SharedConstants.getCurrentVersion().packVersion(PackType.CLIENT_RESOURCES).minorRange()));
        var mods = ModList.get();
        var blocked = new ArrayList<IdentifierPattern>();
        // Minecraft loads item models even when an optional integration never registered the item.
        if (mods.isLoaded("botania")) {
            if (!mods.isLoaded("sophisticatedbackpacks")) blocked.add(path("botania", BOTANIA + "backpack[.]json$"));
            if (!mods.isLoaded("sophisticatedstorage")) blocked.add(path("botania", BOTANIA + "(?:barrel|chest|tank)[.]json$"));
            if (!mods.isLoaded("create")) skipUnregistered(blocked, "botania", "mana_motor");
            if (!mods.isLoaded("thaumaturge")) skipUnregistered(blocked, "botania", "mana_inkwell");
        }
        if (mods.isLoaded(EXTENDED) && !mods.isLoaded("appliede")) skipUnregistered(blocked, EXTENDED, "ex_emc_interface_part");
        if (mods.isLoaded(EXTENDED) && GtoceumCore.hasAE2Fork()) {
            // The blend recipes have been retired. Keep the storage page in every installed language.
            blocked.add(path(EXTENDED, GUIDE + "quartz_blend[.]md$"));
            siliconPages();
        }
        filters = ResourceFilterSection.TYPE.withValue(new ResourceFilterSection(blocked));
    }

    private static void skipUnregistered(Collection<IdentifierPattern> blocked, String namespace, String item) {
        if (!BuiltInRegistries.ITEM.containsKey(Identifier.fromNamespaceAndPath(namespace, item))) {
            blocked.add(path(namespace, "^items/" + item + "[.]json$"));
        }
    }

    private static IdentifierPattern path(String namespace, String pattern) {
        var rule = new JsonObject();
        rule.addProperty("namespace", "^" + namespace + "$");
        rule.addProperty("path", pattern);
        return IdentifierPattern.CODEC.parse(JsonOps.INSTANCE, rule).getOrThrow();
    }

    private void siliconPages() {
        var jar = ModList.get().getModContainerById(EXTENDED).orElseThrow().getModInfo().getOwningFile().getFile().getContents();
        String root = "assets/" + EXTENDED + "/";
        jar.visitContent(root + "ae2guide/", (name, entry) -> {
            String file = name.substring(root.length());
            if (!SILICON.matcher(file).matches()) return;
            var resource = entry.retain();
            pages.put(Identifier.fromNamespaceAndPath(EXTENDED, file), () -> {
                try (var in = resource.open()) {
                    String text = new String(in.readAllBytes(), StandardCharsets.UTF_8)
                            .replace("extendedae:silicon_block", "gtceu:silicon_block")
                            .replace("ae2:silicon\"", "gtceu:silicon_ingot\"");
                    return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
                }
            });
        });
    }

    @Override
    public <T> @Nullable T getMetadataSection(MetadataSectionType<T> type) {
        return filters.unwrapToType(type).orElseGet(() -> super.getMetadataSection(type));
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.CLIENT_RESOURCES && !pages.isEmpty() ? Set.of(EXTENDED) : Set.of();
    }

    @Override
    public @Nullable IoSupplier<InputStream> getResource(PackType type, Identifier key) {
        return type == PackType.CLIENT_RESOURCES ? pages.get(key) : null;
    }

    @Override
    public void listResources(PackType type, String namespace, String directory, ResourceOutput out) {
        if (type != PackType.CLIENT_RESOURCES || !namespace.equals(EXTENDED)) return;
        pages.forEach((key, stream) -> {
            if (directory.isEmpty() || key.getPath().startsWith(directory + "/")) out.accept(key, stream);
        });
    }
}
