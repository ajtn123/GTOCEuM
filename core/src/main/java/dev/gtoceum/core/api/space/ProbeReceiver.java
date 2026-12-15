// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/space/SpaceProbeSurfaceReceptionMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use a compact receiver with a roof-level aperture and base yields in Stellaris orbits.
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

public final class ProbeReceiver extends ElectricMultiblockMachine {
    public ProbeReceiver(BlockEntityCreationInfo info) {
        super(info);
        getRecipeLogic().setKeepSubscribing(true);
    }

    boolean openSky() {
        if (!(getLevel() instanceof ServerLevel level) || !SpaceBody.isOrbit(level.dimension())) return false;
        var center = getBlockPos().relative(getFrontFacing().getOpposite()).above(2);
        return clearSky(level, center, 4);
    }

    static boolean clearSky(ServerLevel level, net.minecraft.core.BlockPos center, int radius) {
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                var pos = center.offset(x, 0, z);
                if (!level.hasChunkAt(pos) ||
                        level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) > pos.getY()) return false;
            }
        }
        return true;
    }

    @Override
    public GTRecipe doModifyRecipe(GTRecipe recipe) {
        var base = SpaceWorkspaceCondition.require(super.doModifyRecipe(recipe), -1);
        if (base == null || !(getLevel() instanceof ServerLevel level)) return base;
        var data = DysonSphere.get(level);
        int multiplier = data.state(level).launches() / 100;
        if (multiplier < 2 || !data.available(level, this)) return base;
        var boosted = SpaceWorkspaceCondition.require(base, -2);
        var fluids = boosted.outputs.get(FluidRecipeCapability.CAP);
        if (fluids == null || fluids.isEmpty()) return base;
        var outputs = new java.util.ArrayList<>(fluids);
        outputs.set(0, fluids.getFirst().copy(FluidRecipeCapability.CAP, ContentModifier.multiplier(multiplier)));
        boosted.outputs.put(FluidRecipeCapability.CAP, outputs);
        return boosted;
    }

    @Override
    public boolean beforeWorking(GTRecipe recipe) {
        if (!super.beforeWorking(recipe)) return false;
        return recipe.conditions.stream().noneMatch(c -> c instanceof SpaceWorkspaceCondition w && w.tier() == -2) ||
                getLevel() instanceof ServerLevel level && DysonSphere.get(level).claim(level, this);
    }

    @Override
    public void afterWorking() {
        getRecipeLogic().markLastRecipeDirty();
        if (getLevel() instanceof ServerLevel level) DysonSphere.get(level).release(level, this);
        super.afterWorking();
    }

    @Override
    public void onUnload() {
        if (getLevel() instanceof ServerLevel level) DysonSphere.get(level).release(level, this);
        super.onUnload();
    }
}
