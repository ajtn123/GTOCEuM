// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at c63ceb70:
// src/main/java/com/gtocore/api/machine/part/GTOPartAbility.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core.
// - The parts that registered for the abilities in init() register when they are ported.
package dev.gtoceum.core.api.machine.part;

import cc.aoii.chemistry.machine.ChemicalHatches;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;

public final class GTOPartAbility extends PartAbility {

    private GTOPartAbility(String name) {
        super(name);
    }

    public static final PartAbility NEUTRON_ACCELERATOR = new GTOPartAbility("neutron_accelerator");
    public static final PartAbility THREAD_HATCH = new GTOPartAbility("thread_hatch");
    public static final PartAbility OVERCLOCK_HATCH = new GTOPartAbility("overclock_hatch");
    public static final PartAbility ACCELERATE_HATCH = new GTOPartAbility("accelerate_hatch");
    public static final PartAbility DRONE_HATCH = new GTOPartAbility("drone_hatch");
    public static final PartAbility PASSTHROUGH_HATCH_MANA = new GTOPartAbility("passthrogh_hatch_mana");
    public static final PartAbility INPUT_MANA = new GTOPartAbility("input_mana");
    public static final PartAbility OUTPUT_MANA = new GTOPartAbility("output_mana");
    public static final PartAbility EXTRACT_MANA = new GTOPartAbility("extract_mana");
    public static final PartAbility COMPUTING_COMPONENT = new GTOPartAbility("computing_component");
    public static final PartAbility CATALYST_HATCH = ChemicalHatches.CATALYST;
    public static final PartAbility MANA_AMPLIFIER_HATCH = new GTOPartAbility("mana_amplifier_hatch");
    public static final PartAbility ITEMS_INPUT_BUS = new GTOPartAbility("items_input");
    public static final PartAbility ITEMS_OUTPUT_BUS = new GTOPartAbility("items_output");
    public static final PartAbility STEAM_IMPORT_FLUIDS = new GTOPartAbility("steam_import_fluids");
    public static final PartAbility STEAM_EXPORT_FLUIDS = new GTOPartAbility("steam_export_fluids");
    public static final PartAbility HEAT_CONDUCTION = new GTOPartAbility("heat_conduct");
    public static final PartAbility RADIATION_HATCH = new GTOPartAbility("radiation_hatch");
    public static final PartAbility EXTRA_ENERGY_HATCH = new GTOPartAbility("extra_energy_hatch");
    public static final PartAbility ME_STORAGE_ACCESS = new GTOPartAbility("me_storage_access");

    public static void init() {}
}
