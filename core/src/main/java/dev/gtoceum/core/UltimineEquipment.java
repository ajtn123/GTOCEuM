// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.block.PipeBlock;
import com.gregtechceu.gtceu.common.block.BatteryBlock;
import com.gregtechceu.gtceu.common.block.CoilBlock;
import com.gregtechceu.gtceu.common.block.MinerPipeBlock;
import dev.gtoceum.core.common.block.WirelessTowerUnit;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.SignBlock;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.resource.EmptyPackResources;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Add to Ultimine's normal exclusion tag so all shapes and both sides see the same equipment. */
final class UltimineEquipment extends EmptyPackResources {
    private static final Identifier FILE = Identifier.parse("ftbultimine:tags/block/excluded_blocks.json");

    static void add(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) return;
        var info = new PackLocationInfo("mod/gtoceum_core:ultimine", Component.translatable("pack.gtoceum_core.ultimine"),
                PackSource.BUILT_IN, Optional.empty());
        var pack = Pack.readMetaAndCreate(info, BuiltInPackSource.fixedResources(new UltimineEquipment(info)),
                PackType.SERVER_DATA, new PackSelectionConfig(true, Pack.Position.TOP, false));
        event.addRepositorySource(out -> out.accept(Objects.requireNonNull(pack)));
    }

    private UltimineEquipment(PackLocationInfo info) {
        super(info, new PackMetadataSection(info.title(),
                SharedConstants.getCurrentVersion().packVersion(PackType.SERVER_DATA).minorRange()));
    }

    private static boolean equipment(Identifier id, Block block) {
        // GT addons register the same machine and pipe classes under their own namespaces.
        if (block instanceof MetaMachineBlock || block instanceof PipeBlock<?, ?, ?> || block instanceof MinerPipeBlock
                || block instanceof BatteryBlock || block instanceof CoilBlock || block instanceof WirelessTowerUnit) return true;
        if (!(block instanceof EntityBlock)) return false;
        return switch (id.getNamespace()) {
            case "ae2" -> !Set.of("paint", "suspicious_sky_stone", "mysterious_cube").contains(id.getPath());
            case "extendedae", "merequester" -> true;
            case GtoceumCore.ID -> !(block instanceof SignBlock || block instanceof ShelfBlock);
            default -> false;
        };
    }

    private static InputStream exclusions() {
        var tag = new JsonObject();
        var values = new JsonArray();
        for (var entry : BuiltInRegistries.BLOCK.entrySet()) {
            var id = entry.getKey().identifier();
            if (equipment(id, entry.getValue())) values.add(id.toString());
        }
        tag.add("values", values);
        return new ByteArrayInputStream(tag.toString().getBytes(StandardCharsets.UTF_8));
    }

    @Override public Set<String> getNamespaces(PackType type) {
        return type == PackType.SERVER_DATA ? Set.of(FILE.getNamespace()) : Set.of();
    }

    @Override public @Nullable IoSupplier<InputStream> getResource(PackType type, Identifier id) {
        return type == PackType.SERVER_DATA && FILE.equals(id) ? UltimineEquipment::exclusions : null;
    }

    @Override public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
        if (type == PackType.SERVER_DATA && namespace.equals(FILE.getNamespace())
                && (path.isEmpty() || FILE.getPath().startsWith(path + "/"))) output.accept(FILE, UltimineEquipment::exclusions);
    }
}
