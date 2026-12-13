// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

/**
 * Names where a structure module attaches, as in GTOCore's GregTech fork. GTOCEuM ports only towers, which continue a
 * piece from its last aisle ({@link #OUT}) with pieces that start at their first ({@link #IN}); other keys only name
 * their port.
 */
public record PortKey(String name) {

    public static final PortKey IN = of("in");
    public static final PortKey OUT = of("out");

    public static PortKey of(String name) {
        return new PortKey(name);
    }
}
