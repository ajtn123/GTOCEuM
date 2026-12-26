// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry;

/**
 * Stands in for GTOLib's block registration helpers in GTOCore's machine definitions. {@code dev.ps1 port-lang} writes
 * the core's language files, so the language helper does nothing.
 */
public final class BlockRegisterUtils {

    private BlockRegisterUtils() {}

    /** GTOLib's: adds the Chinese name of a block. The core's names come from its language files. */
    public static void addLang(String name, String cn) {}
}
