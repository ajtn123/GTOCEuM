// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/ElectrochemicalWorkstation.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Schedule distinct recipes on the server using Modern's shared handlers and coil parallelism.
package dev.gtoceum.core.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeHandlerList;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import dev.gtoceum.core.api.machine.multiblock.CoilMultiblockMachine;
import dev.gtoceum.core.common.machine.multiblock.part.ProgrammableHatchPartMachine;
import dev.gtoceum.core.common.machine.multiblock.part.SemipermeableMembraneHatch;
import dev.gtoceum.core.common.machine.multiblock.part.ThreadPartMachine;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

public final class ElectrochemicalWorkstation extends CoilMultiblockMachine {
    private record Group(@Nullable ProgrammableHatchPartMachine hatch, ElectrochemicalMachine.Side handlers) {}

    private final List<Group> groups = new ArrayList<>();
    private @Nullable Group selected;

    public ElectrochemicalWorkstation(BlockEntityCreationInfo info) {
        super(info, new WorkstationLogic(), CoilMultiblockMachine::getCoilParallel);
    }

    public int threadLimit() {
        for (var part : getParts()) {
            if (part instanceof ThreadPartMachine hatch) return hatch.threads();
        }
        return 1;
    }

    public int runningRecipes() {
        return ((WorkstationLogic) getRecipeLogic()).runningRecipes();
    }

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        groups.clear();
        if (!isFormed() || isRemote()) return;
        var ordinary = new Group(null, new ElectrochemicalMachine.Side());
        var shared = new ArrayList<RecipeHandlerList>();
        for (var part : getParts()) {
            if (part instanceof ProgrammableHatchPartMachine hatch) {
                var group = new Group(hatch, new ElectrochemicalMachine.Side());
                hatch.getRecipeHandlers().forEach(group.handlers::addHandlerList);
                groups.add(group);
            } else {
                for (var list : part.getRecipeHandlers()) {
                    if (list.getHandlerIO() == IO.IN && (list.getHandlerMap().containsKey(ItemRecipeCapability.CAP)
                            || list.getHandlerMap().containsKey(FluidRecipeCapability.CAP))) {
                        ordinary.handlers.addHandlerList(list);
                    } else {
                        shared.add(list);
                    }
                }
            }
        }
        if (groups.isEmpty()) return;
        if (ordinary.handlers.hasCapabilityProxies()) groups.add(ordinary);
        for (var group : groups) shared.forEach(group.handlers::addHandlerList);
    }

    @Override
    public void invalidateStructure(String name) {
        groups.clear();
        super.invalidateStructure(name);
    }

    @Override
    public void onPartUnload() {
        groups.clear();
        super.onPartUnload();
    }

    // Modern queries the controller throughout lookup, parallel calculation, simulation and input drain.
    // Keep the same view for the whole start attempt, then expose all shared handlers for ticking.
    boolean searchGroups(BooleanSupplier search) {
        if (groups.isEmpty()) return search.getAsBoolean();
        try {
            for (var group : groups) {
                selected = group;
                if (search.getAsBoolean()) return true;
            }
            return false;
        } finally {
            selected = null;
        }
    }

    @Override
    public GTRecipeType getRecipeType() {
        return selected == null || selected.hatch == null ? super.getRecipeType() :
                selected.hatch.effectiveType(this);
    }

    @Override
    public Map<IO, List<RecipeHandlerList>> getCapabilitiesProxy() {
        return selected == null ? super.getCapabilitiesProxy() : selected.handlers.getCapabilitiesProxy();
    }

    @Override
    public Map<IO, Map<RecipeCapability<?>, List<IRecipeHandler<?>>>> getCapabilitiesFlat() {
        return selected == null ? super.getCapabilitiesFlat() : selected.handlers.getCapabilitiesFlat();
    }

    @Nullable SemipermeableMembraneHatch hatch() {
        for (var part : getParts()) {
            if (part instanceof SemipermeableMembraneHatch hatch) return hatch;
        }
        return null;
    }

    @Override
    public long getParallelLimit() {
        var logic = (ElectrochemicalMachine.ReactionLogic) getRecipeLogic();
        return logic.parallelLimit(hatch(), super.getParallelLimit());
    }
}
