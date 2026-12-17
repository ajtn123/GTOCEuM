// SPDX-License-Identifier: MIT
package dev.gtoceum.core;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;

/** Login-fixture assertions for instance-level Global Packs and Advancement Disable. */
public final class ExternalPacks {
    private static final String DATA_NAMESPACE = "gtoceum_globalpacks_test";
    private static final String DISABLED_NAMESPACE = "gtoceum_fixture_disabled";
    private static final String ALLOWED_PREFIX_NAMESPACE = "gtoceum_fixture_disabled_extra";
    private static final String ALLOWED_NAMESPACE = "gtoceum_fixture_allowed";

    private ExternalPacks() {}

    public static void server(MinecraftServer server) {
        var resourceId = Identifier.fromNamespaceAndPath(DATA_NAMESPACE, "tags/item/compat_probe.json");
        require(server.getResourceManager().getResource(resourceId).isPresent(),
                "Global Packs did not load the required_data probe resource");

        var tag = TagKey.create(Registries.ITEM,
                Identifier.fromNamespaceAndPath(DATA_NAMESPACE, "compat_probe"));
        require(Items.STONE.getDefaultInstance().is(tag),
                "Global Packs did not apply the required_data item tag");

        var advancements = server.getAdvancements();
        var disabled = advancement(DISABLED_NAMESPACE);
        var prefixLookalike = advancement(ALLOWED_PREFIX_NAMESPACE);
        var allowed = advancement(ALLOWED_NAMESPACE);
        require(advancements.get(disabled) == null,
                "Advancement Disable retained the exact disabled namespace");
        require(advancements.get(prefixLookalike) != null,
                "Advancement Disable treated the namespace pattern as a prefix");
        require(advancements.get(allowed) != null,
                "Advancement Disable removed an allowed namespace");
    }

    public static void client(net.minecraft.server.packs.resources.ResourceManager resources) {
        var id = Identifier.fromNamespaceAndPath(DATA_NAMESPACE, "textures/compat_probe.txt");
        require(resources.getResource(id).isPresent(), "Global Packs did not load the resource probe");
    }

    private static Identifier advancement(String namespace) {
        return Identifier.fromNamespaceAndPath(namespace, "compat_probe");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
