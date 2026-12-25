// SPDX-License-Identifier: MIT
package dev.gtoceum.core.common.data;

import com.gregtechceu.gtceu.api.recipe.gui.ProgressBarTextureSet;

import brachy.modularui.drawable.ColorType;
import brachy.modularui.drawable.UITexture;
import dev.gtoceum.core.GtoceumCore;

/** Original GTOCEuM recipe progress textures. */
final class ProgressBarTextures {
    private static final String ROOT = "textures/gui/progress_bar/progress_bar_";

    static final ProgressBarTextureSet ARC_FURNACE = bar("arc_furnace");
    static final ProgressBarTextureSet UNPACKER = bar("unpacker");
    static final ProgressBarTextureSet REPLICATOR = bar("replicator");
    static final ProgressBarTextureSet RECYCLER = bar("recycler");
    static final ProgressBarTextureSet MINING_MODULE = bar("mining_module");
    static final ProgressBarTextureSet DRILLING_MODULE = bar("drilling_module");

    private ProgressBarTextures() {}

    private static ProgressBarTextureSet bar(String name) {
        var texture = UITexture.fullImage(GtoceumCore.id(ROOT + name + ".png"), ColorType.DEFAULT);
        return new ProgressBarTextureSet(texture);
    }
}
