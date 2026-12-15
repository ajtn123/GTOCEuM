// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 66e57625.
// Source: src/main/java/com/gtocore/common/machine/multiblock/electric/research/IntelligentScanningManagementPlatformMachine.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Use the shared crystal scanner and native ME selection. Settle one sample per powered cycle.
package dev.gtoceum.core.common.machine.multiblock.electric.research;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import dev.gtoceum.core.api.machine.multiblock.ElectricMultiblockMachine;
import dev.gtoceum.core.api.research.DataCrystal;
import dev.gtoceum.core.api.research.ResearchNode;
import dev.gtoceum.core.api.research.TeamResearch;
import dev.gtoceum.core.api.research.scanning.CrystalScanner;
import dev.gtoceum.core.api.research.scanning.DataScanningManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class IntelligentScanningManagementPlatformMachine extends ElectricMultiblockMachine {
    public IntelligentScanningManagementPlatformMachine(BlockEntityCreationInfo info) { super(info); }

    public boolean wants(ItemStack stack) {
        if (stack.isEmpty() || DataCrystal.capacity(stack) > 0 || !(getLevel() instanceof ServerLevel level)) return false;
        var team = TeamResearch.team(getOwnerUUID());
        if (team == null) return false;
        var sample = DataScanningManager.sample(stack.getItem());
        var history = TeamResearch.get(level);
        return (!history.scanned(team, sample.group()) && !sample.reward().values().isEmpty())
                || (!history.scanned(team, sample.key()) && ResearchNode.isDiscovery(sample.key(), sample.group()));
    }

    @Override public @Nullable GTRecipe doModifyRecipe(GTRecipe recipe) {
        if (recipe.data == null || !recipe.data.contains(CrystalScanner.SCAN)) return null;
        return super.doModifyRecipe(recipe);
    }
}
