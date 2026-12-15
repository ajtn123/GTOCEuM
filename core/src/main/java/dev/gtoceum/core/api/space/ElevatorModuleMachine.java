// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

public final class ElevatorModuleMachine extends ElectricMultiblockMachine {
    private final boolean mega;
    private final boolean assemblyLine;

    public ElevatorModuleMachine(BlockEntityCreationInfo info, boolean mega) {
        this(info, mega, false);
    }

    public ElevatorModuleMachine(BlockEntityCreationInfo info, boolean mega, boolean assemblyLine) {
        super(info, new ModuleLogic(), machine -> 1);
        this.mega = mega;
        this.assemblyLine = assemblyLine;
    }

    private static final class ModuleLogic extends com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic {
        @Override
        protected com.gregtechceu.gtceu.api.recipe.ActionResult handleRecipeIO(GTRecipe recipe,
                com.gregtechceu.gtceu.api.capability.recipe.IO io) {
            var result = super.handleRecipeIO(recipe, io);
            if (io == com.gregtechceu.gtceu.api.capability.recipe.IO.OUT && result.isSuccess()) {
                var lift = ((ElevatorModuleMachine) getMachine()).parent();
                if (lift != null && lift.running()) EngineeringModule.record(lift, Math.max(1, recipe.batchParallels));
            }
            return result;
        }
    }

    @Override
    public void setActiveRecipeType(int type) {
        if (type != getActiveRecipeType()) getRecipeLogic().markLastRecipeDirty();
        super.setActiveRecipeType(type);
    }

    @Override
    public long getParallelLimit() {
        var lift = parent();
        return lift == null ? 1 : 1L << ((assemblyLine ? 1 : mega ? 3 : 2) * Math.max(0, lift.moduleTier() - 1));
    }

    /** The two 3-wide structures meet side to side, with their controllers facing the same way. */
    public SpaceElevatorMachine parent() {
        if (!isFormed() || !(getLevel() instanceof ServerLevel level)) return null;
        var team = TeamResearch.team(getOwnerUUID());
        var front = getFrontFacing();
        for (Direction side : new Direction[]{front.getClockWise(), front.getCounterClockWise()}) {
            var pos = getBlockPos().relative(side, 3);
            if (level.hasChunkAt(pos) && MetaMachine.getMachine(level, pos) instanceof SpaceElevatorMachine lift &&
                    lift.isFormed() && (!mega || lift.supportsMegaModules()) &&
                    lift.getFrontFacing() == front && StationNode.owned(lift, team)) return lift;
        }
        return null;
    }

    @Override
    public GTRecipe doModifyRecipe(GTRecipe recipe) {
        return SpaceWorkspaceCondition.require(super.doModifyRecipe(recipe),
                recipe.data == null ? 1 : Math.max(1, recipe.data.getIntOr(GTORecipeDataKeys.POWER_MODULE_TIER, 1)));
    }
}
