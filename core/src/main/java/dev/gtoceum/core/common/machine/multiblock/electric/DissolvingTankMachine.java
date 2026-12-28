// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/DissolvingTankMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Compare aggregate hatch contents before parallel execution. Keep inputs paid on a bad ratio.
package dev.gtoceum.core.common.machine.multiblock.electric;

import cc.aoii.chemistry.machine.ProcessLimits;
import cc.aoii.chemistry.machine.ProcessTanks;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.RecordedFluid;
import dev.gtoceum.core.api.pattern.GTOPredicates;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.pattern.StructureModuleKeys;
import dev.gtoceum.core.api.pattern.StructureModules;

public final class DissolvingTankMachine extends ElectricMultiblockMachine {
    public DissolvingTankMachine(BlockEntityCreationInfo info) {
        super(info, ElectricMultiblockMachine::getHatchParallel);
    }

    private final RecordedFluid fluid = RecordedFluid.attach(this, GTOPredicates.DataKeys.A);

    @Override
    public void formStructure(String name) {
        super.formStructure(name);
        fluid.record(name);
    }

    public static boolean balanced(long a, long b, int first, int second) {
        return ProcessLimits.balanced(a, b, first, second);
    }

    @Override public GTRecipe doModifyRecipe(GTRecipe recipe) {
        var batch = ProcessTanks.dissolve(this, recipe,
                StructureModules.has(this, StructureModuleKeys.DISSOLVING_TANK_EXTENSION.nameKey()));
        return batch == null ? null : super.doModifyRecipe(batch);
    }
}
