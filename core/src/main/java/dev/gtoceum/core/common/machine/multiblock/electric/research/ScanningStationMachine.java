// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/research/ScanningStationMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: use GregTech's computation input. Bind the consumed data to the running recipe, then credit
// only on output. Holder UI locking and power-loss refunds are deferred.
package dev.gtoceum.core.common.machine.multiblock.electric.research;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.ActionResult;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.research.DataCrystal;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.common.machine.multiblock.part.research.ResearchHolderMachine;
import net.minecraft.server.level.ServerLevel;

public final class ScanningStationMachine extends ElectricMultiblockMachine {
    private ResearchHolderMachine holder;

    public ScanningStationMachine(BlockEntityCreationInfo info) {
        super(info, new ScanLogic(), machine -> 1);
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        if (!isFormed() || isRemote()) return;
        holder = getParts().stream().filter(ResearchHolderMachine.class::isInstance)
                .map(ResearchHolderMachine.class::cast).findFirst().orElse(null);
        if (holder == null || holder.getFrontFacing() != getFrontFacing()) invalidateStructure(name);
    }

    @Override
    public void invalidateStructure(String name) {
        holder = null;
        super.invalidateStructure(name);
    }

    private static final class ScanLogic extends RecipeLogic {
        private static final String CRYSTAL = "gtoceum_core:consumed_crystal";

        @Override
        protected ActionResult handleRecipeIO(GTRecipe recipe, IO io) {
            var station = (ScanningStationMachine) getMachine();
            if (io == IO.IN) {
                var holder = station.holder;
                if (holder == null || holder.getFrontFacing() != station.getFrontFacing()) return ActionResult.FAIL_NO_REASON;
                var stack = holder.getInventory().storage.getStackInSlot(0);
                var crystal = DataCrystal.read(stack);
                if (crystal == null || crystal.points().values().isEmpty() || !crystal.fits(stack) ||
                        !crystal.team().equals(TeamResearch.team(station.getOwnerUUID()))) return ActionResult.FAIL_NO_REASON;
                var input = super.handleRecipeIO(recipe, io);
                if (input.isSuccess()) {
                    recipe.data = recipe.data.copy();
                    recipe.data.store(CRYSTAL, DataCrystal.CODEC, crystal);
                }
                return input;
            }
            var result = super.handleRecipeIO(recipe, io);
            if (result.isSuccess() && station.getLevel() instanceof ServerLevel level) {
                recipe.data.read(CRYSTAL, DataCrystal.CODEC).ifPresent(TeamResearch.get(level)::credit);
                recipe.data.remove(CRYSTAL);
            }
            return result;
        }
    }
}
