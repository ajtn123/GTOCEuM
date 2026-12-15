// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/common/machine/multiblock/electric/ElectrochemicalWorkstation.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Schedule distinct recipes on the server using Modern's shared handlers and coil parallelism.
package dev.gtoceum.core.api.machine.multiblock;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeHandlerList;
import dev.gtoceum.core.common.machine.multiblock.part.ProgrammableHatchPartMachine;
import org.jetbrains.annotations.Nullable;

import com.gregtechceu.gtceu.api.capability.recipe.IRecipeCapabilityHolder;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import java.util.EnumMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

final class GroupedInputs {
    private static final class Side implements IRecipeCapabilityHolder {
        private final Map<IO, List<RecipeHandlerList>> proxy = new EnumMap<>(IO.class);
        private final Map<IO, Map<RecipeCapability<?>, List<IRecipeHandler<?>>>> flat = new EnumMap<>(IO.class);
        @Override public Map<IO, List<RecipeHandlerList>> getCapabilitiesProxy() { return proxy; }
        @Override public Map<IO, Map<RecipeCapability<?>, List<IRecipeHandler<?>>>> getCapabilitiesFlat() { return flat; }
    }

    private record Group(@Nullable ProgrammableHatchPartMachine hatch, Side handlers) {}
    private final List<Group> groups = new ArrayList<>();
    private @Nullable Group selected;

    void clear() { groups.clear(); selected = null; }
    @Nullable IRecipeCapabilityHolder view() { return selected == null ? null : selected.handlers; }
    @Nullable ProgrammableHatchPartMachine program() { return selected == null ? null : selected.hatch; }

    void form(WorkableMultiblockMachine controller) {
        clear();
        if (!controller.isFormed() || controller.isRemote()) return;
        var ordinary = new Group(null, new Side());
        var shared = new ArrayList<RecipeHandlerList>();
        for (var part : controller.getParts()) {
            if (part instanceof ProgrammableHatchPartMachine hatch) {
                var group = new Group(hatch, new Side());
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

}
