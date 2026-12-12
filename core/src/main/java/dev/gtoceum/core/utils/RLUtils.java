// SPDX-License-Identifier: MIT
package dev.gtoceum.core.utils;

import net.minecraft.resources.Identifier;

import dev.gtoceum.core.GtoceumCore;

/**
 * Identifier helpers named as GTOLib's, which GTOCore's code calls. GTOLib is not available, so these are written from
 * how GTOCore uses them. GTOCore's namespace is GTOCEuM Core's, and Forge's tag namespace is NeoForge's {@code c}.
 */
public final class RLUtils {

    private RLUtils() {}

    public static Identifier parse(String id) {
        return namespaced(Identifier.parse(id));
    }

    public static Identifier fromNamespaceAndPath(String namespace, String path) {
        return namespaced(Identifier.fromNamespaceAndPath(namespace, path));
    }

    public static Identifier mc(String path) {
        return Identifier.withDefaultNamespace(path);
    }

    public static Identifier forge(String path) {
        return Identifier.fromNamespaceAndPath("c", path);
    }

    public static Identifier ae(String path) {
        return Identifier.fromNamespaceAndPath("ae2", path);
    }

    public static Identifier ad(String path) {
        return Identifier.fromNamespaceAndPath("ad_astra", path);
    }

    public static Identifier bot(String path) {
        return Identifier.fromNamespaceAndPath("botania", path);
    }

    public static Identifier exbot(String path) {
        return Identifier.fromNamespaceAndPath("extrabotany", path);
    }

    public static Identifier ars(String path) {
        return Identifier.fromNamespaceAndPath("ars_nouveau", path);
    }

    public static Identifier fd(String path) {
        return Identifier.fromNamespaceAndPath("farmersdelight", path);
    }

    public static Identifier fr(String path) {
        return Identifier.fromNamespaceAndPath("farmersrespite", path);
    }

    public static Identifier sp(String path) {
        return Identifier.fromNamespaceAndPath("sophisticatedbackpacks", path);
    }

    /** GTOCore's own IDs are GTOCEuM Core's. */
    static Identifier namespaced(Identifier id) {
        return id.getNamespace().equals("gtocore") ? Identifier.fromNamespaceAndPath(GtoceumCore.ID, id.getPath()) : id;
    }
}
