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

public final class ElevatorAssemblerMachine extends ElectricMultiblockMachine {
    public ElevatorAssemblerMachine(BlockEntityCreationInfo info) { super(info); }

    /** The two 3-wide structures meet side to side, with their controllers facing the same way. */
    public SpaceElevatorMachine parent() {
        if (!isFormed() || !(getLevel() instanceof ServerLevel level)) return null;
        var team = TeamResearch.team(getOwnerUUID());
        var front = getFrontFacing();
        for (Direction side : new Direction[]{front.getClockWise(), front.getCounterClockWise()}) {
            var pos = getBlockPos().relative(side, 3);
            if (level.hasChunkAt(pos) && MetaMachine.getMachine(level, pos) instanceof SpaceElevatorMachine lift &&
                    lift.isFormed() && lift.getFrontFacing() == front && StationNode.owned(lift, team)) return lift;
        }
        return null;
    }

    @Override
    public GTRecipe doModifyRecipe(GTRecipe recipe) {
        return SpaceWorkspaceCondition.require(super.doModifyRecipe(recipe),
                recipe.data == null ? 1 : Math.max(1, recipe.data.getIntOr(GTORecipeDataKeys.POWER_MODULE_TIER, 1)));
    }
}
