// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

/** Identifies an attachment point for a tower or optional piece. */
public record PortKey(String name) {

    public static final PortKey IN = of("in");
    public static final PortKey OUT = of("out");

    public static PortKey of(String name) {
        return new PortKey(name);
    }
}
