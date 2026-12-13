// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore) at c63ceb70:
// src/main/java/com/gtocore/data/techtree/BaseNodes.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: derive unlocks from saved scan keys, points and computation. No tree UI.
package dev.gtoceum.core.api.research;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import dev.gtoceum.core.api.data.tag.GTOTagPrefix;
import dev.gtoceum.core.common.data.GTOMaterials;
import net.minecraft.util.StringRepresentable;

import java.util.UUID;
import java.util.function.Supplier;

import static dev.gtoceum.core.api.research.scanning.DataScanningManager.*;

/** Resolve prerequisites in either scan order. Research points are thresholds and remain available after an unlock. */
public enum ResearchNode implements StringRepresentable {
    DataBase("data_base", 12800, () -> itemKey(GTResearchMachines.DATA_ACCESS_HATCH.asItem())),
    ComputationArray("computation_array", 12800, () -> itemKey(GTItems.COVER_SCREEN.asItem()), DataBase),
    ScanStation("scan_station", 38400, () -> itemKey(GTMachines.SCANNER[GTValues.LuV].asItem()), DataBase),
    DataCenter("data_in_research", 20, () -> itemKey(GTResearchMachines.DATA_BANK.asItem()), DataBase),
    LaserFoundations("laser_foundations", 15, () -> itemKey(GTBlocks.LASER_PIPES[0].asItem())),
    NuclearPhysics("nuclear_physics", 15, () -> itemKey(ChemicalHelper.get(
            GTOTagPrefix.STAINLESS_STEEL_TARGET, GTMaterials.Uranium238).getItem())),
    SuperConductingMaterialResearch("super_conducting_material_research", 192000,
            () -> materialKey(GTMaterials.IndiumTinBariumTitaniumCuprate.get())),
    SupercriticalPhaseBasicResearch("supercritical_phase_basic_research", 192000,
            () -> materialKey(GTOMaterials.SupercriticalSteam.get())),
    TokamakFusionReactor("tokamak_fusion_reactor", 12800, () -> itemKey(GTBlocks.SUPERCONDUCTING_COIL.asItem()),
            SuperConductingMaterialResearch, NuclearPhysics),
    TokamakFusionReactor2("tokamak_fusion_reactor2", 64 * 20 * 240, 0.92f,
            () -> itemKey(GTMultiMachines.FUSION_REACTOR[GTValues.LuV].asItem()), TokamakFusionReactor),
    TokamakFusionReactor3("tokamak_fusion_reactor3", 128 * 20 * 1200, 0.92f,
            () -> itemKey(GTMultiMachines.FUSION_REACTOR[GTValues.ZPM].asItem()), TokamakFusionReactor2);

    private final String id;
    private final long computation;
    private final float discount;
    private final Supplier<String> discovery;
    private final ResearchNode[] prerequisites;

    ResearchNode(String id, long computation, Supplier<String> discovery, ResearchNode... prerequisites) {
        this(id, computation, 1f, discovery, prerequisites);
    }

    ResearchNode(String id, long computation, float discount, Supplier<String> discovery, ResearchNode... prerequisites) {
        this.id = id;
        this.computation = computation;
        this.discount = discount;
        this.discovery = discovery;
        this.prerequisites = prerequisites;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public long requiredWork(TeamResearch history, UUID team) {
        return history.scanned(team, discovery.get()) ? (long) (computation * (1 - discount)) : computation;
    }

    public boolean prerequisitesMet(TeamResearch history, UUID team) {
        if (team == null) return false;
        for (var parent : prerequisites) if (!parent.unlocked(history, team)) return false;
        return true;
    }

    public boolean unlocked(TeamResearch history, UUID team) {
        if (!prerequisitesMet(history, team) || history.work(team, this) < requiredWork(history, team)) return false;
        return this != DataCenter || (history.points(team).get(ResearchTag.DATA_STORAGE) >= 14 &&
                history.points(team).get(ResearchTag.COMPUTATION) >= 120);
    }

    public static boolean isDiscovery(String key, String group) {
        for (var node : values()) {
            String target = node.discovery.get();
            if (target.equals(key) || target.equals(group)) return true;
        }
        return false;
    }
}
