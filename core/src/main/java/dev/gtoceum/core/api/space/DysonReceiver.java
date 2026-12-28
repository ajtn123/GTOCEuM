// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/space/DysonSphereReceivingStationMcahine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Modern energy and CWU hatches, shared galaxy access and stellar distance scaling.
package dev.gtoceum.core.api.space;

import cc.aoii.chemistry.material.ChemicalMaterials;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.machine.trait.CustomRecipeLogic;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.FluidStack;

public final class DysonReceiver extends ElectricMultiblockMachine implements CustomRecipeLogic.Holder {
    public DysonReceiver(BlockEntityCreationInfo info) {
        super(info, new ReceiverLogic(), machine -> 1);
        getRecipeLogic().setKeepSubscribing(true);
    }

    @Override
    public GTRecipe createCustomRecipe() {
        if (!(getLevel() instanceof ServerLevel level)) return null;
        var body = SpaceBody.of(level.dimension());
        if (body == null) return null;
        var data = DysonSphere.get(level);
        var sphere = data.state(level);
        if (sphere.launches() == 0 || !data.available(level, this)) return null;
        return SpaceWorkspaceCondition.require(GTRecipeBuilder.ofRaw().duration(20)
                .CWUt(body.receiverCWU(sphere.launches())).EUt(-sphere.power())
                .inputFluids(new FluidStack(ChemicalMaterials.GELID_CRYOTHEUM.getFluid(),
                        (int) Math.sqrt(sphere.launches()))).build(), -2);
    }

    @Override
    public boolean beforeWorking(GTRecipe recipe) {
        return super.beforeWorking(recipe) && getLevel() instanceof ServerLevel level &&
                DysonSphere.get(level).claim(level, this);
    }

    @Override
    public void afterWorking() {
        if (getLevel() instanceof ServerLevel level) DysonSphere.get(level).release(level, this);
        super.afterWorking();
    }

    @Override
    public void onUnload() {
        if (getLevel() instanceof ServerLevel level) DysonSphere.get(level).release(level, this);
        super.onUnload();
    }

    @Override
    public int getOutputSignal(Direction side) {
        if (!isFormed() || side != getFrontFacing().getOpposite() || !(getLevel() instanceof ServerLevel level)) return 0;
        return Math.max(0, (15 * (DysonSphere.get(level).state(level).damage() - 60) + 39) / 40);
    }

    @Override
    public boolean canConnectRedstone(Direction side) { return side == getFrontFacing(); }

    private static final class ReceiverLogic extends CustomRecipeLogic {
        @Override
        public void onRecipeFinish() {
            if (lastRecipe != null && getMachine().getLevel() instanceof ServerLevel level) {
                var data = DysonSphere.get(level);
                data.update(level, data.state(level).wear(level.getRandom().nextFloat()));
                getMachine().notifyBlockUpdate();
            }
            super.onRecipeFinish();
        }
    }
}
