// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.space;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.data.GTORecipeDataKeys;
import dev.gtoceum.core.common.data.GTORecipeTypes;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.Map;

import static com.gregtechceu.gtceu.utils.FormattingUtil.formatNumbers;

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

    private static final class ModuleLogic extends RecipeLogic {
        private long retryAt;

        private ActionResult checkShipment(IO io) {
            var module = (ElevatorModuleMachine) getMachine();
            var team = TeamResearch.team(module.getOwnerUUID());
            if (team == null || !(module.getLevel() instanceof ServerLevel level)) return ActionResult.FAIL_NO_REASON;
            long now = level.getServer().overworld().getGameTime();
            long wait = ElevatorShipments.get(level).remaining(team, now, io);
            if (wait == 0) return ActionResult.SUCCESS;
            // Refresh the countdown once per second instead of searching the entire recipe map on every tick.
            retryAt = now + Math.min(20, wait);
            return ActionResult.fail(Component.translatable("gtoceum_core.space.mining_cooldown",
                    formatNumbers(Math.ceilDiv(wait, 20))), null, io);
        }

        @Override
        public void serverTick() {
            if (retryAt > 0 && getMachine().getLevel() instanceof ServerLevel level &&
                    level.getServer().overworld().getGameTime() < retryAt &&
                    ((isIdle() && getRLMachine().getRecipeType() == GTORecipeTypes.MINER_MODULE_RECIPES.get()) ||
                            (isWaiting() && progress >= duration))) return;
            retryAt = 0;
            super.serverTick();
        }

        @Override
        protected ActionResult checkRecipe(GTRecipe recipe) {
            if (recipe.recipeType == GTORecipeTypes.MINER_MODULE_RECIPES.get()) {
                var ready = checkShipment(IO.IN);
                if (!ready.isSuccess()) return ready;
            }
            return super.checkRecipe(recipe);
        }

        @Override
        public void onRecipeFinish() {
            // A stalled job may resume after another lift has delivered. Keep the paid cargo until its turn.
            if (lastRecipe != null && lastRecipe.recipeType == GTORecipeTypes.MINER_MODULE_RECIPES.get()) {
                var ready = checkShipment(IO.OUT);
                if (ready.isSuccess()) ready = RecipeHelper.checkConditions(lastRecipe, this);
                if (ready.isSuccess()) ready = RecipeHelper.handleRecipe(getRLMachine(), lastRecipe, IO.OUT,
                        lastRecipe.outputs, Map.of(), false, true);
                if (!ready.isSuccess()) {
                    setWaiting(ready.reason());
                    return;
                }
            }
            super.onRecipeFinish();
        }

        @Override
        protected ActionResult handleRecipeIO(GTRecipe recipe, IO io) {
            boolean mining = recipe.recipeType == GTORecipeTypes.MINER_MODULE_RECIPES.get();
            if (mining && io == IO.IN) {
                // Direct setup can skip the search and its checkRecipe call.
                if (recipe.getTotalRuns() != 1) return ActionResult.FAIL_NO_REASON;
                var ready = checkShipment(io);
                if (!ready.isSuccess()) return ready;
            }
            var result = super.handleRecipeIO(recipe, io);
            if (!result.isSuccess()) return result;
            var module = (ElevatorModuleMachine) getMachine();
            if (mining && module.getLevel() instanceof ServerLevel level) {
                var team = TeamResearch.team(module.getOwnerUUID());
                ElevatorShipments.get(level).record(team, level.getServer().overworld().getGameTime(), io);
            }
            if (io == IO.OUT) {
                var lift = module.parent();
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
        if (getRecipeType() == GTORecipeTypes.MINER_MODULE_RECIPES.get()) return 1;
        var lift = parent();
        return lift == null ? 1 : 1L << ((assemblyLine ? 1 : mega ? 3 : 2) * Math.max(0, lift.moduleTier() - 1));
    }

    @Override
    public boolean isBatchEnabled() {
        return getRecipeType() != GTORecipeTypes.MINER_MODULE_RECIPES.get() && super.isBatchEnabled();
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
