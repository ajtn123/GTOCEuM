// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.registry;

/**
 * Stands in for GTOLib's block registration helpers in GTOCore's machine definitions. scripts/core-port/gen_lang.py
 * writes the core's language files, so the language helper does nothing.
 */
public final class BlockRegisterUtils {

    private BlockRegisterUtils() {}

    /** GTOLib's: adds the Chinese name of a block. The core's names come from gen_lang.py. */
    public static void addLang(String name, String cn) {}
}
