// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff6:
// src/main/java/com/gtocore/data/CraftingComponents.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Moved from com.gtocore to dev.gtoceum.core. Runs in GregTech's CraftingComponentModificationEvent, after GregTech
//   Modern 8 has filled in its own list. Rows of materials replace the single calls.
// - Fills only the tiers that GregTech Modern 8 leaves at its placeholders of wood, iron, lead and red alloy: UEV to
//   MAX and the UHV voltage coil. UHV transformers also step up with the UEV cable. GTOCore's other values for ULV to
//   UHV are left out, so GregTech Modern 8's recipes there stay as they are.
// - The quadruple cables are under CABLE_QUAD. GTOCore added them to WIRE_ELECTRIC, over the wires it had just set,
//   and left double cables under CABLE_QUAD.
// - The UXV and OpV saw blades are Neutron's. Amprosium, which GregTech's Neutronium field points to, has none.
// - The springs of the power transformers are added. GTOCore left them at red alloy and tin.
// - The buffers, fluid regulators, control cores and stronger field generators are left out. The ported recipes name
//   those items themselves.
package dev.gtoceum.core.data;

import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.data.recipe.CraftingComponent;
import com.gregtechceu.gtceu.data.recipe.event.CraftingComponentModificationEvent;

import com.tterrag.registrate.util.entry.ItemProviderEntry;

import net.minecraft.core.Holder;

import dev.gtoceum.core.common.data.GTOBlocks;
import dev.gtoceum.core.common.data.GTOItems;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;
import static com.gregtechceu.gtceu.common.data.GTMaterials.*;
import static com.gregtechceu.gtceu.data.recipe.GTCraftingComponents.*;
import static dev.gtoceum.core.common.data.GTOMaterials.*;

/** The parts of UEV to MAX machines, hatches and transformers in the recipes GregTech makes for every voltage. */
public final class CraftingComponents {

    private CraftingComponents() {}

    public static void addHighTiers(CraftingComponentModificationEvent event) {
        items(MOTOR, MAX, GTOItems.MAX_ELECTRIC_MOTOR);
        items(PUMP, MAX, GTOItems.MAX_ELECTRIC_PUMP);
        items(PISTON, MAX, GTOItems.MAX_ELECTRIC_PISTON);
        items(CONVEYOR, MAX, GTOItems.MAX_CONVEYOR_MODULE);
        items(ROBOT_ARM, MAX, GTOItems.MAX_ROBOT_ARM);
        items(EMITTER, MAX, GTOItems.MAX_EMITTER);
        items(SENSOR, MAX, GTOItems.MAX_SENSOR);
        items(FIELD_GENERATOR, MAX, GTOItems.MAX_FIELD_GENERATOR);

        // Neutronium is Amprosium here, see GTMaterialExtend.
        MaterialRegistryEntry[] cables = {Mithril, Neutronium, Taranium, CrystalMatrix, CosmicNeutronium};
        parts(WIRE_QUAD, UEV, wireGtQuadruple, cables);
        parts(WIRE_OCT, UEV, wireGtOctal, cables);
        parts(WIRE_HEX, UEV, wireGtHex, cables);
        parts(CABLE, UEV, cableGtSingle, cables);
        parts(CABLE_DOUBLE, UEV, cableGtDouble, cables);
        parts(CABLE_QUAD, UEV, cableGtQuadruple, cables);
        parts(CABLE_OCT, UEV, cableGtOctal, cables);
        parts(CABLE_HEX, UEV, cableGtHex, cables);
        parts(SPRING, UEV, spring, cables);
        parts(SMALL_SPRING_TRANSFORMER, UEV, springSmall, cables);

        // The cable of the next voltage. SpaceTime has no cable and no spring.
        parts(CABLE_TIER_UP, UHV, cableGtSingle, cables);
        parts(CABLE_TIER_UP_DOUBLE, UHV, cableGtDouble, cables);
        parts(CABLE_TIER_UP_QUAD, UHV, cableGtQuadruple, cables);
        parts(CABLE_TIER_UP_OCT, UHV, cableGtOctal, cables);
        parts(CABLE_TIER_UP_HEX, UHV, cableGtHex, cables);
        parts(CABLE_TIER_UP, MAX, wireGtSingle, SpaceTime);
        parts(CABLE_TIER_UP_DOUBLE, MAX, wireGtDouble, SpaceTime);
        parts(CABLE_TIER_UP_QUAD, MAX, wireGtQuadruple, SpaceTime);
        parts(CABLE_TIER_UP_OCT, MAX, wireGtOctal, SpaceTime);
        parts(CABLE_TIER_UP_HEX, MAX, wireGtHex, SpaceTime);
        parts(SPRING_TRANSFORMER, UHV, spring, cables);
        parts(SPRING_TRANSFORMER, MAX, spring, CosmicNeutronium);

        parts(WIRE_ELECTRIC, UEV, wireGtSingle, Mendelevium, Mendelevium, Mendelevium, Uruium, Uruium);
        parts(PIPE_NORMAL, UEV, pipeNormalFluid, Neutronium, Enderium, Enderium, HeavyQuarkDegenerateMatter,
                HeavyQuarkDegenerateMatter);
        parts(PIPE_LARGE, UEV, pipeLargeFluid, Neutronium, Enderium, Enderium, HeavyQuarkDegenerateMatter,
                HeavyQuarkDegenerateMatter);
        parts(PIPE_NONUPLE, UEV, pipeNonupleFluid, Neutronium, Enderium, Enderium, HeavyQuarkDegenerateMatter,
                HeavyQuarkDegenerateMatter);
        items(GLASS, UEV, GTBlocks.FUSION_GLASS, GTOBlocks.FORCE_FIELD_GLASS, GTOBlocks.FORCE_FIELD_GLASS,
                GTOBlocks.FORCE_FIELD_GLASS, GTOBlocks.FORCE_FIELD_GLASS);

        parts(PLATE, UEV, plate, Quantanium, Adamantium, Vibranium, Draconium, ChaosInfinityAlloy);
        parts(HULL_PLATE, UEV, plate, Polyetheretherketone, Zylon, Zylon, FullerenePolymerMatrixPulp, Radox);
        parts(ROTOR, UEV, rotor, Quantanium, Adamantium, Vibranium, Draconium, TranscendentMetal);
        parts(FRAME, UEV, frameGt, Neutronium, Quantanium, Adamantium, Draconium, Infinity);
        items(GRINDER, UEV, GTItems.COMPONENT_GRINDER_TUNGSTEN, GTItems.COMPONENT_GRINDER_TUNGSTEN,
                GTOItems.BEDROCK_DRILL, GTOItems.BEDROCK_DRILL, GTOItems.BEDROCK_DRILL);
        parts(SAWBLADE, UEV, toolHeadBuzzSaw, Duranium, Duranium, Neutron, Neutron, Neutron);

        parts(COIL_HEATING, UEV, wireGtDouble, TitanSteel, Adamantine, NaquadriaticTaranium, Starmetal, Hypogen);
        parts(COIL_HEATING_DOUBLE, UEV, wireGtQuadruple, TitanSteel, Adamantine, NaquadriaticTaranium, Starmetal, Hypogen);
        parts(COIL_ELECTRIC, UEV, wireGtOctal, Mithril);
        parts(COIL_ELECTRIC, UIV, wireGtHex, Mithril, Mithril);
        parts(COIL_ELECTRIC, OpV, wireGtOctal, CrystalMatrix);
        parts(COIL_ELECTRIC, MAX, wireGtHex, CrystalMatrix);
        parts(ROD_DISTILLATION, UEV, spring, cables);
        parts(ROD_ELECTROMAGNETIC, UEV, rod, EnergeticNetherite, Mithril, Mithril, Echoite, Echoite);

        parts(PIPE_REACTOR, UEV, pipeLargeFluid, Polybenzimidazole);
        parts(PIPE_REACTOR, UIV, pipeHugeFluid, Polybenzimidazole);
        parts(PIPE_REACTOR, UXV, pipeNormalFluid, FullerenePolymerMatrixPulp);
        parts(PIPE_REACTOR, OpV, pipeLargeFluid, FullerenePolymerMatrixPulp);
        parts(PIPE_REACTOR, MAX, pipeHugeFluid, FullerenePolymerMatrixPulp);

        items(POWER_COMPONENT, UEV, GTOItems.NM_CHIP, GTOItems.PM_CHIP, GTOItems.PM_CHIP, GTOItems.FM_CHIP,
                GTOItems.FM_CHIP);
        items(VOLTAGE_COIL, UHV, GTOItems.UHV_VOLTAGE_COIL, GTOItems.UEV_VOLTAGE_COIL, GTOItems.UIV_VOLTAGE_COIL,
                GTOItems.UXV_VOLTAGE_COIL, GTOItems.OPV_VOLTAGE_COIL, GTOItems.MAX_VOLTAGE_COIL);
        items(CRATE, UEV, GTMachines.SUPER_CHEST[HV], GTMachines.SUPER_CHEST[EV], GTMachines.QUANTUM_CHEST[IV],
                GTMachines.QUANTUM_CHEST[LuV], GTMachines.QUANTUM_CHEST[ZPM]);
        items(DRUM, UEV, GTMachines.SUPER_TANK[HV], GTMachines.SUPER_TANK[EV], GTMachines.QUANTUM_TANK[IV],
                GTMachines.QUANTUM_TANK[LuV], GTMachines.QUANTUM_TANK[ZPM]);
    }

    /** One material for each voltage from the first one up. */
    @SafeVarargs
    private static void parts(CraftingComponent component, int first, Holder<TagPrefix> prefix,
                              Holder<Material>... materials) {
        for (int i = 0; i < materials.length; i++) component.add(first + i, prefix, materials[i]);
    }

    /** One item for each voltage from the first one up. */
    private static void items(CraftingComponent component, int first, ItemProviderEntry<?, ?>... items) {
        for (int i = 0; i < items.length; i++) component.add(first + i, items[i].asStack());
    }
}
