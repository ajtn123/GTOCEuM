// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

/**
 * Names where an optional structure module attaches, as in GTOCore's GregTech fork. GTOCEuM does not port optional
 * modules yet, so a key only names its port.
 */
public record PortKey(String name) {

    public static PortKey of(String name) {
        return new PortKey(name);
    }
}
