// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/space/SpaceProbeSurfaceReceptionMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a compact receiver with a roof-level aperture and base yields in Stellaris orbits.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

public final class ProbeReceiver extends ElectricMultiblockMachine {
    public ProbeReceiver(BlockEntityCreationInfo info) { super(info); }

    boolean openSky() {
        if (!(getLevel() instanceof ServerLevel level) || !SpaceBody.isOrbit(level.dimension())) return false;
        var center = getBlockPos().relative(getFrontFacing().getOpposite()).above(2);
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                var pos = center.offset(x, 0, z);
                if (!level.hasChunkAt(pos) ||
                        level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) > pos.getY()) return false;
            }
        }
        return true;
    }

    @Override
    public GTRecipe doModifyRecipe(GTRecipe recipe) {
        return SpaceWorkspaceCondition.require(super.doModifyRecipe(recipe), -1);
    }
}
