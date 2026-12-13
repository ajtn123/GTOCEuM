// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at c63ceb70:
// src/main/java/com/gtocore/data/techtree/BaseNodes.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: derive the first fully discounted nodes from saved scan keys and prerequisites. No tree UI.
package dev.gtoceum.core.api.research;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.util.StringRepresentable;

import java.util.UUID;
import java.util.function.Supplier;

import static dev.gtoceum.core.api.research.scanning.DataScanningManager.*;

/** These nodes have a 100% computation discount for their discovery. Resolve dependencies in either scan order. */
public enum ResearchNode implements StringRepresentable {
    DataBase("data_base", () -> itemKey(GTResearchMachines.DATA_ACCESS_HATCH.asItem())),
    ComputationArray("computation_array", () -> itemKey(GTItems.COVER_SCREEN.asItem()), DataBase),
    ScanStation("scan_station", () -> itemKey(GTMachines.SCANNER[GTValues.LuV].asItem()), DataBase),
    LaserFoundations("laser_foundations", () -> itemKey(GTBlocks.LASER_PIPES[0].asItem())),
    NuclearPhysics("nuclear_physics", () -> itemKey(ChemicalHelper.get(
            GTOTagPrefix.STAINLESS_STEEL_TARGET, GTMaterials.Uranium238).getItem())),
    SuperConductingMaterialResearch("super_conducting_material_research",
            () -> materialKey(GTMaterials.IndiumTinBariumTitaniumCuprate.get())),
    SupercriticalPhaseBasicResearch("supercritical_phase_basic_research",
            () -> materialKey(GTOMaterials.SupercriticalSteam.get())),
    TokamakFusionReactor("tokamak_fusion_reactor", () -> itemKey(GTBlocks.SUPERCONDUCTING_COIL.asItem()),
            SuperConductingMaterialResearch, NuclearPhysics);

    private final String id;
    private final Supplier<String> discovery;
    private final ResearchNode[] prerequisites;

    ResearchNode(String id, Supplier<String> discovery, ResearchNode... prerequisites) {
        this.id = id;
        this.discovery = discovery;
        this.prerequisites = prerequisites;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public boolean unlocked(TeamResearch history, UUID team) {
        if (team == null || !history.scanned(team, discovery.get())) return false;
        for (var parent : prerequisites) if (!parent.unlocked(history, team)) return false;
        return true;
    }

    public static boolean isDiscovery(String key, String group) {
        for (var node : values()) {
            String target = node.discovery.get();
            if (target.equals(key) || target.equals(group)) return true;
        }
        return false;
    }
}
