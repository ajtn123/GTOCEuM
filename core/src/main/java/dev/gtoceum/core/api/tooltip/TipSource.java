// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.tooltip;

/** Something that adds lines to a machine's tooltip: one line from {@link Tips}, or a whole {@link TipSpec}. */
@FunctionalInterface
public interface TipSource {
    void addTo(TipLayout layout);
}
