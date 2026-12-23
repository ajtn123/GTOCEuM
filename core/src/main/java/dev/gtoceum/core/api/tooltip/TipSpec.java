// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.tooltip;

import java.util.function.Consumer;

/**
 * The tooltip of a machine or a family of machines. The lines are made each time the tooltip shows, so they may name
 * fluids, materials and configured numbers that are not known yet when the machine registers.
 */
public record TipSpec(Consumer<GTOTips> body) implements TipSource {
    @Override
    public void addTo(TipLayout layout) {
        layout.close();
        body.accept(new GTOTips(layout));
        layout.close();
    }
}
