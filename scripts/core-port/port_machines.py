# /// script
# requires-python = ">=3.11"
# dependencies = ["ruamel.yaml==0.18.16"]
# ///
"""Ports GTOCore's machine definitions into GTOCEuM Core.

Usage: uv run --script port_machines.py <GTOCore-Main checkout> <GTOCEuM core/ directory>
JAVA_HOME must point to JDK 25, and the workspace dependencies must be published (see docs/core-port.md).

Rewrites the GTOCore machine definition sources listed in SOURCES into core/src/main/java/dev/gtoceum/core/common/data/:
- imports point to the classes on core's compile classpath, as port_recipes.py does. GTOCore's GregTech fork's
  structure API and renderers, and GTOLib's builders, structure reader and generic machine classes point to the
  core's stand-ins (dev.gtoceum.core.api.pattern, api.registry, api.registry.model and api.machine.multiblock);
- definition fields hold GregTech Modern 8's MachineEntry.
Then it compiles the result with javac, round by round, until the files compile. At each error it leaves out the
innermost builder call that only adds to a machine (a tooltip, a renderer, a part option, a structure module), or
else the whole definition. What it leaves out waits for content the core has not ported yet, such as GTOCore's own
machine classes, renderers and tooltips; docs/core-port-machines.md lists it. Rerunning after porting more brings
those machines back.

The output files keep GTOCore's license.
"""
# SPDX-License-Identifier: MIT
import collections
import pathlib
import re
import sys
import textwrap

sys.dont_write_bytecode = True
sys.path.insert(0, str(pathlib.Path(__file__).parent))
import port_recipes as pr  # noqa: E402
import port_platforms  # noqa: E402
import port_tooltips  # noqa: E402
import translations  # noqa: E402
from java_source import write_changed  # noqa: E402
from java_structure import Source  # noqa: E402

GTO = pr.GTO
CORE = pr.CORE
CORE_JAVA = pr.CORE_JAVA
OUT = CORE_JAVA / 'dev/gtoceum/core/common/data'
REPORT = CORE.parent / 'docs/core-port-machines.md'

# GTOCore's machine definitions, under common/data/. Not here: most mana machines, which are
# in MagicMultiblocks and MagicPorts (see MANA_BASELINE). Not yet: the AE2
# machines (with the AE2 integration), GTOCore's copies and changes of GregTech's machines (GTMachineModify and, apart
# from LARGE_MACHINES and the Large Crusher in MagicMultiblocks, GCYMMachines), which need each change checked against
# GregTech Modern 8, and the space station protocols and modules (StationModules, Towers, GTOMachineProtocols).
SOURCES = ['GTOMachines.java'] + [f'machines/{name}.java' for name in [
    'MultiBlockA', 'MultiBlockB', 'MultiBlockC', 'MultiBlockD', 'MultiBlockE', 'MultiBlockF', 'MultiBlockG',
    'MultiBlockH', 'MultiBlockI', 'GeneratorMultiblock', 'GeneratorMultiblockRegisters', 'SpaceMultiblock',
    'ExResearchMachines', 'OptionalMachine', 'ManaMachine', 'GCYMMachines']]

# The large machines whose recipe types GregTech Modern 8 has no large machine for. Its Large Material Press covers the
# Large Bender and Large Forming Press, and its own controllers replace the mega variants.
LARGE_MACHINES = {'LARGE_ROCK_CRUSHER', 'LARGE_ROLLING', 'LARGE_ARC_GENERATOR', 'LARGE_LAMINATOR', 'LARGE_LASER_WELDER'}
# Classes that would share a simple name with one of GregTech Modern 8's
RENAMED_SOURCES = {'machines/GCYMMachines.java': 'machines/LargeMachines.java'}

MANA_BASELINE = {
    'MANA_HULL', 'MANA_INPUT_HATCH', 'MANA_OUTPUT_HATCH', 'MANA_GENERATOR', 'PRIMITIVE_MAGIC_ENERGY',
}

STAND_INS = {
    'com.gregtechceu.gtceu.api.pattern.Predicates': 'com.gregtechceu.gtceu.api.multiblock.Predicates',
    'com.gregtechceu.gtceu.api.machine.multiblockpro.constraint.StructureCellPredicate':
        'com.gregtechceu.gtceu.api.multiblock.MultiPredicate',
    'com.gregtechceu.gtceu.api.pattern.util.RelativeDirection':
        'com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection',
    'com.gregtechceu.gtceu.api.machine.multiblock.PartAbility':
        'com.gregtechceu.gtceu.api.machine.multiblock.PartAbility',
    'com.gtolib.utils.MultiBlockFileReader': 'dev.gtoceum.core.api.pattern.MultiBlockFileReader',
    'com.gtolib.api.registries.MultiblockBuilder': 'dev.gtoceum.core.api.registry.MultiblockBuilder',
    'com.gtocore.utils.register.MachineRegisterUtils': 'dev.gtoceum.core.api.registry.MachineRegisterUtils',
    'com.gtolib.api.registries.GTOMachineBuilder': 'dev.gtoceum.core.api.registry.GTOMachineBuilder',
    'com.gtolib.api.GTOValues': 'dev.gtoceum.core.api.GTOValues',
    'com.gtolib.api.machine.feature.multiblock.ITierCasingMachine':
        'dev.gtoceum.core.api.machine.multiblock.ITierCasingMachine',
    'com.gtolib.api.registries.GTORegistration': 'dev.gtoceum.core.api.registry.GTORegistration',
    'com.gtolib.utils.register.BlockRegisterUtils': 'dev.gtoceum.core.api.registry.BlockRegisterUtils',
    'com.gtolib.api.machine.impl.CraftingStationMachine': 'dev.gtoceum.core.common.machine.noenergy.CraftingStationMachine',
    'com.gtolib.api.machine.impl.ProcessingEncapsulatorMachine': 'dev.gtoceum.core.api.machine.multiblock.ProcessingEncapsulatorMachine',
    'com.gtolib.api.machine.impl.EncapsulatorExecutionModuleMachine': 'dev.gtoceum.core.api.machine.multiblock.EncapsulatorExecutionModuleMachine',
    'com.gtolib.api.machine.impl.DrillingControlCenterMachine': 'dev.gtoceum.core.api.machine.multiblock.DrillingControlCenterMachine',
    'com.gtolib.api.machine.impl.DroneControlCenterMachine': 'dev.gtoceum.core.api.machine.multiblock.DroneControlCenterMachine',
    'com.gtolib.api.machine.part.ItemPartMachine': 'dev.gtoceum.core.api.machine.part.ItemPartMachine',
    'com.gtolib.api.machine.multiblock.ThermalReactorMachine': 'dev.gtoceum.core.common.machine.multiblock.generator.ThermalReactorMachine',
    'com.gtolib.api.machine.multiblock.ThermalReactorSpec': 'dev.gtoceum.core.common.machine.multiblock.generator.ThermalReactorSpec',
}
STAND_INS.update(port_tooltips.STAND_INS)
for _name in ('OverlayTieredMachineRenderer', 'OverlayTieredActiveMachineRenderer', 'MaintenanceHatchPartRenderer',
              'OverlaySteamMachineRenderer', 'SimpleGeneratorMachineRenderer', 'WorkableSteamMachineRenderer',
              'MachineRenderer'):
    STAND_INS[f'com.gregtechceu.gtceu.client.renderer.machine.{_name}'] = f'dev.gtoceum.core.api.registry.model.{_name}'
# The structure API of GTOCore's GregTech fork, and what the core has under dev.gtoceum.core.api.pattern for it
STRUCTURE_API = {
    'StructureDefinition': 'Structure',
    'composition.StructureParameterKey': 'ParamKey',
    'composition.StructureSlot': 'Slot',
    'constraint.StructureConstraints': 'Symbols',
    'shape.StructurePortKey': 'PortKey',
    'shape.StructureShape': 'Piece',
}
for _path, _name in STRUCTURE_API.items():
    STAND_INS[f'com.gregtechceu.gtceu.api.machine.multiblockpro.{_path}'] = f'dev.gtoceum.core.api.pattern.{_name}'
for _path in (CORE_JAVA / 'dev/gtoceum/core/api/machine/multiblock').glob('*.java'):
    STAND_INS[f'com.gtolib.api.machine.multiblock.{_path.stem}'] = \
        f'dev.gtoceum.core.api.machine.multiblock.{_path.stem}'

# GTOCore's Tags fields with the same tag ID in GregTech Modern 8's CustomTags (c:lenses)
SAME_ID_TAGS = ('LENSES',)

WILDCARDS = {
    'com.gtolib.api.machine.multiblock': 'dev.gtoceum.core.api.machine.multiblock',
    'com.gregtechceu.gtceu.api.machine.multiblockpro': 'dev.gtoceum.core.api.pattern',
    'com.gregtechceu.gtceu.client.renderer.machine': 'dev.gtoceum.core.api.registry.model',
}

# GTOCore's renderers that draw an effect: the casing they draw the controller with, and the effect's name in
# client.effect.EffectKind. The core has no art for two of their overlays, so all use the fusion reactor's.
EFFECTS = {
    'GodforgeRenderer': ('GTOCore.id("block/transcendentally_amplified_magnetic_confinement_casing")', 'god_forge'),
    'EyeOfHarmonyRenderer': ('GTCEu.id("block/casings/hpca/high_power_casing")', 'eye_of_harmony'),
    'AdvancedHyperRenderer': ('GTOCore.id("block/casings/enhance_hyper_mechanical_casing")', 'blue_star'),
    'DimensionalFocusEngravingArrayRenderer': ('GTCEu.id("block/casings/gcym/laser_safe_engraving_casing")',
                                               'engraving'),
    'DimensionallyTranscendentRenderer': ('GTOCore.id("block/casings/dimensionally_transcendent_casing")',
                                          'plasma_column'),
    'StellarForgeRenderer': ('GTCEu.id("block/casings/gcym/atomic_casing")', 'vortex'),
    'SolarStormAggregationReactorRenderer': (
        'GTOCore.id("block/casings/singularity_reinforced_stellar_shielding_casing")', 'solar_storm'),
    'KerrNewmanHomogenizerRenderer': ('GTOCore.id("block/casings/dimension_injection_casing")', 'black_hole'),
}

# Builder calls that only add to a machine or a structure: an error inside one leaves out the call, not the machine
DROPPABLE = {
    # Tooltips and language
    'tips', 'tip', 'tooltips', 'tooltipsText', 'tooltipsKey', 'tooltipsComponent', 'tooltipsSupplier',
    'addTooltipsFromClass', 'combinedTooltips', 'disabledCombined', 'ruleTooltips', 'moduleTooltips',
    'fromSourceTooltips', 'tooltipBuilder', 'attribute', 'genLang',
    # Looks
    'renderer', 'hasTESR', 'effect', 'recipeFluid', 'fusionRing', 'assemblyLineBeams', 'modelRenderer', 'sidedWorkableCasingRenderer', 'partAppearance', 'shape', 'blockProp',
    'itemProp', 'editableUI', 'additionalDisplay',
    # Behaviour GTOLib adds
    'mountedOn', 'onWorking', 'beforeWorking', 'recipeModifier', 'recipeModifiers', 'slots', 'upgradable', 'maxTier',
    'recoveryStacks', 'recoveryStaticItems',
    # Structure modules and part options
    'atPort', 'port', 'portBefore', 'portAfter', 'or', 'addTooltips', 'setPreviewCount',
}
# The calls a machine is left out for, by name, when they are missing: the head of a definition is its factory
MEMBER = re.compile(r'^\s*(?:@\w+(?:\([^)]*\))?\s*)*(?:(?:public|private|protected|static|final)\s+)*'
                    r'[\w.<>\[\], ?]+\s+(\w+)\s*(=|;)')
# Definition fields and the helpers that register definitions: GregTech Modern 8's builders return MachineEntry
FIELD_RETYPE = re.compile(r'\b((?:public |private )?static(?: final)?) (Multiblock)?MachineDefinition(\[\])? (\w+)'
                          r'(\s*=|\s*\()')
PAIR_RETYPE = re.compile(r'\bPair<MachineDefinition, MachineDefinition>')
CONDITIONAL_MATERIAL = re.compile(r'\bMaterial (\w+ = [^;]*\?\s*GTMaterials\.\w+ :[^;]*;)')
MATERIAL_COMPONENT = re.compile(r'(\brecord \w+\([^)]*?)\bMaterial (\w+)')
# A machine in a structure: GTOCore's MachineDefinition.get() is its block, GregTech Modern 8's MachineEntry.get() is
# its definition, which GregTech's machines predicate takes. A reference is a field of a machine class, possibly an
# element of a tiered array, or an unqualified GTOCore machine field.
MACHINE_CLASSES = ('GTOMachines', 'ExResearchMachines', 'GTMachines', 'GTMultiMachines', 'GTAEMachines',
                   'SpaceMultiblock', 'GeneratorMultiblock', 'MultiBlock[A-I]')
MACHINE_REF = (r'(?:(?:' + '|'.join(MACHINE_CLASSES) + r')\.)?[A-Z][A-Z0-9_]*(?:\[[^\[\]()]+\])?\.get\(\)')
MACHINE_BLOCK = re.compile(r'\bblocks\((' + MACHINE_REF + r'(?:\s*,\s*' + MACHINE_REF + r')*)\)')
MACHINE_REF_PARTS = re.compile(r'(?:(\w+)\.)?([A-Z][A-Z0-9_]*)(?:\[[^\[\]()]+\])?\.get\(\)')


def gto_machine_fields():
    """The names of GTOCore's machine definition fields."""
    names = set()
    for path in (GTO / 'common/data').rglob('*.java'):
        names |= set(re.findall(r'\b(?:Multiblock)?MachineDefinition(?:\[\])?\s+([A-Z][A-Z0-9_]*)\s*[=;]',
                                path.read_text(encoding='utf-8')))
    return names


GT_DATA = CORE.parent / 'mods/gregtech-modern/src/main/java/com/gregtechceu/gtceu/common/data'


def gt_machine_fields():
    """The names of GregTech Modern 8's machine entry fields, which GTOCore's structures name unqualified."""
    names = set()
    for path in [GT_DATA / 'GTMachines.java', *(GT_DATA / 'machines').glob('*.java')]:
        names |= set(re.findall(r'\bMachineEntry<(?:Multiblock)?MachineDefinition>(?:\[\])?\s+([A-Z][A-Z0-9_]*)\s*=',
                                path.read_text(encoding='utf-8')))
    return names


def machine_blocks(text, names):
    """blocks(...) of machines becomes machines(...); an unqualified name must be a GTOCore machine field."""
    def sub(m):
        for qualifier, name in MACHINE_REF_PARTS.findall(m[1]):
            if not qualifier and name not in names:
                return m[0]
        return f'machines({m[1]})'
    return MACHINE_BLOCK.sub(sub, text)


MACHINE_FIELDS = set()

HEADER = '''\
// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at {revision}:
// src/main/java/com/gtocore/common/data/{source}
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes:
// - Generated by scripts/core-port/port_machines.py. Moved from com.gtocore to dev.gtoceum.core. Imports point to
//   NeoForge 26.1, GregTech Modern 8 and GTOCEuM Core. The core's stand-ins replace GTOCore's GregTech fork's
//   structure API and renderers, and GTOLib's machine builders and generic machine classes.
// - Definitions hold GregTech Modern 8's MachineEntry.
'''
LEFT_OUT = '''\
// - Left out until what they use is ported: {what}. docs/core-port-machines.md lists them.
'''


class Ported:
    def __init__(self, source, text):
        self.source, self.text = source, text
        self.path = OUT / RENAMED_SOURCES.get(source, source)
        self.removed = []  # (reason, description, kind): kind is 'machine', 'call' or 'other'

    def cut(self, s, e, reason, kind, description):
        self.removed.append((reason, description, kind))
        line_start = self.text.rfind('\n', 0, s) + 1
        line_end = self.text.find('\n', e)
        line_end = len(self.text) if line_end < 0 else line_end
        if not self.text[line_start:s].strip() and not self.text[e:line_end].strip():
            s, e = line_start, min(line_end + 1, len(self.text))
        self.text = self.text[:s] + self.text[e:]


def target_class(source):
    return 'dev.gtoceum.core.common.data.' + RENAMED_SOURCES.get(source, source)[:-5].replace('/', '.')


# These controllers have handwritten definitions under api/space. Remove their source declarations
# before resolving imports so a newly ported helper cannot register a duplicate controller.
SPACE_CONTROLLERS = {
    'machines/ExResearchMachines.java': {'NICH_COMPUTING_COMPONENTS', 'NICH_COOLING_COMPONENTS',
                                        'GWCA_COMPUTING_COMPONENTS', 'GWCA_COOLING_COMPONENTS'},
    'machines/GeneratorMultiblock.java': {
        'DYSON_SPHERE_LAUNCH_SILO', 'DYSON_SPHERE_RECEIVING_STATION',
        *('PHOTOVOLTAIC_' + kind + '_' + tier for kind in ('POWER_STATION', 'SAIL_CONTROLLER')
          for tier in ('ENERGETIC', 'PULSATING', 'VIBRANT')),
    },
    'machines/MultiBlockG.java': {'SATELLITE_CONTROL_CENTER'},
    'machines/MultiBlockB.java': {'ROAD_OF_HEAVEN'},
    'machines/MultiBlockH.java': {'MEGA_RESOURCE_MINING', 'MEGA_ASSEMBLER', 'MEGA_ASSEMBLY_LINE'},
    'machines/MultiBlockC.java': {'PLANET_CORE_DRILLING'},
    'machines/MultiBlockD.java': {'SPACE_ELEVATOR', 'ASSEMBLER_MODULE', 'RESOURCE_COLLECTION_MODULE',
                                 'SPACE_PROBE_SURFACE_RECEPTION', 'ENGINEERED_DATA_MODULE'},
    'machines/SpaceMultiblock.java': {
        'LARGE_EXPANDABLE_SPACE_STATION_CORE_MODULE', 'SPACE_STATION_TRANSPARENT_DOCKING_MODULE',
        'SPACE_STATION_OBSERVATION_DECK_MODULE', 'SPACE_STATION_ENERGY_CONVERSION_MODULE',
        'SPACE_STATION', 'SPACE_STATION_EXTENSION_MODULE', 'SPACE_STATION_DOCKING_MODULE',
        'SPACE_STATION_ENVIRONMENTAL_MAINTENANCE_MODULE', 'SPACE_ELEVATOR_CONNECTOR_MODULE',
        'PLANETARY_GAS_COLLECTOR',
        'ORBITAL_SMELTING_FACILITY', 'ORBITAL_FINE_MATERIALS_FACTORY', 'ORBITAL_NANOPRECISION_PROCESSING_CHAMBER',
        'SPACE_DRONE_DOCK', 'SPACE_BIO_RESEARCH_MODULE', 'SPACE_3D_PRINTER',
    },
}


# The core's own heat source in place of GTOCore's CreativeHeatProviderMachine
CREATIVE_HEAT_SOURCE = '''\
    public static final MachineEntry<MachineDefinition> CREATIVE_HEAT_SOURCE = machine("creative_heat_source", "创造恒温热源", info -> new dev.gtoceum.core.common.machine.ThermalMachine(info, MAX, dev.gtoceum.core.common.machine.ThermalMachine.Kind.CREATIVE))
            .tier(MAX).allRotation().recipeType(GTRecipeTypes.DUMMY_RECIPES).noRecipeModifier()
            .ui((data, sync, settings, machine) -> ((dev.gtoceum.core.common.machine.ThermalMachine) machine).creativePanel(data, sync, settings))
            .tooltipBuilder(GTMachines.CREATIVE_TOOLTIPS)
            .overlayTieredHullRenderer("radiation_hatch")
            .allowCoverOnFront(false)
            .register();

'''


def without_machine_fields(text, fields):
    source = Source(text)
    spans = []
    for field in fields:
        match = re.search(r'\b' + field + r'\s*=', source.masked)
        if not match:
            raise ValueError(f'Upstream machine missing: {field}')
        span, is_field = member_span(source, match.start())
        if not is_field:
            raise ValueError(f'Not a controller declaration: {field}')
        spans.append(span)
    for start, end in sorted(spans, reverse=True):
        text = text[:start].rstrip(' \t') + text[end:]
    return text


# Each mapping replaces one public GTOCore builder call. Apply the bonus before Modern's
# normal overclock, or replace the overclock when the machine supplies its own algorithm.
PRODUCTION_MODIFIERS = {
    'CHEMICAL_PLANT': '.recipeModifier(ProductionModifiers.coilDiscount(0.25))',
    'POLYMERIZATION_REACTOR': '.recipeModifier(ProductionModifiers.coilDiscount(0.5))',
    'PHYSICAL_VAPOR_DEPOSITION': '.parallelizableOverclock().recipeModifier(ProductionModifiers.PHYSICAL_DEPOSITION)',
    'CHEMICAL_VAPOR_DEPOSITION': '.parallelizableOverclock().recipeModifier(ProductionModifiers.CHEMICAL_DEPOSITION)',
    'THERMO_PRESS': '.parallelizableOverclock().recipeModifier(ProductionModifiers.PRESS)',
    'PLASMA_CONDENSER': '.recipeModifier(ProductionModifiers.PLASMA).perfectOverclock()',
    'ENGRAVING_LASER_PLANT': '.recipeModifier(ProductionModifiers.LASER).perfectOverclock()',
    'LARGE_VOID_MINER': '.recipeModifier(ProductionModifiers.VOID_MINER)',
    'VACUUM_DRYING_FURNACE': '.overclock(ProductionModifiers.DRYER)',
    'SWARM_CORE': '.recipeModifier(ProductionModifiers.SWARM).perfectOverclock()',
    'INTELLIGENT_SCANNING_MANAGEMENT_PLATFORM': '.recipeModifier(ProductionModifiers.SCANNING)',
}


def recovery(text):
    text = text.replace('GTMachineModify::tinydustFromDustOutput', 'MufflerRecovery::tinyDust')
    for field, result in [('ISA_MILL', 'MufflerRecovery::first'),
                          ('VACUUM_DRYING_FURNACE', 'MufflerRecovery::drying'),
                          ('COLD_ICE_FREEZER', '(m, r) -> ChemicalHelper.get(TagPrefix.dust, GTMaterials.Ice)')]:
        start = re.search(r'\b' + field + r'\s*=\s*multiblock\(', text)
        if not start:
            continue
        end = text.index('.register();', start.end())
        opening = '.recoveryStacks('
        pos = text.index(opening, start.end(), end)
        arg = pr.argument(text[pos:], opening)
        text = text[:pos] + opening + result + text[pos + len(opening) + len(arg):]
    return text


def production_modifiers(text):
    for field, replacement in PRODUCTION_MODIFIERS.items():
        start = re.search(r'\b' + field + r'\s*=\s*multiblock\(', text)
        if not start:
            continue
        end = text.index('.register();', start.end())
        call = re.search(r'\.recipeModifiers?\(', text[start.end():end])
        if not call:
            raise ValueError(f'Expected recipe modifier for {field}')
        pos = start.end() + call.start()
        opening = call.group()
        arg = pr.argument(text[pos:], opening)
        text = text[:pos] + replacement + text[pos + len(opening) + len(arg) + 1:]
    return text


def mana_baseline(text):
    """Keep only the first wave of magic machines; the rest depend on unported controllers."""
    fields = set(re.findall(r'\bMachineDefinition(?:\[\])?\s+([A-Z][A-Z0-9_]*)\s*=', Source(text).masked))
    if not MANA_BASELINE <= fields:
        raise ValueError(f'Missing upstream mana definitions: {MANA_BASELINE - fields}')
    text = without_machine_fields(text, fields - MANA_BASELINE)
    # The trailing station section contains a registration helper and comments for unported machines.
    station = re.search(r'    /{10,}\n    // \*+ 魔法站点单方块', text)
    if not station:
        raise ValueError('Missing upstream mana station section')
    text = text[:station.start()].rstrip() + '\n}\n'
    text = text.replace('        ManaMultiBlock.init();\n', '')
    text = text.replace('registerTieredManaMachines(', 'registerTieredMachines(')
    text = text.replace('MANACN[tier]', 'GTOValues.VLVHCN[tier]').replace('MANAN[tier]', 'VN[tier]')
    text = re.sub(r'^import static com\.gtolib\.api\.GTOValues\.MANA(?:CN|N);\n', '', text, flags=re.M)
    text = text.replace('new ManaHatchPartMachine(holder, tier, IO.IN, 1)',
                        'new ManaHatchPartMachine(holder, tier, IO.IN, false)')
    text = text.replace('new ManaHatchPartMachine(holder, tier, IO.OUT, 1)',
                        'new ManaHatchPartMachine(holder, tier, IO.OUT, false)')
    text = text.replace('MagicEnergyMachine::new', '(info, tier) -> new ManaEnergyConverter(info, tier, false)')
    text = text.replace('ManaGeneratorMachine::new', '(info, tier) -> new ManaEnergyConverter(info, tier, true)')
    # Drop old conversion rates, overflow explosions and renderer references; supply the new contract instead.
    for field, overlay in {
            'MANA_INPUT_HATCH': 'energy_hatch.input_64a',
            'MANA_OUTPUT_HATCH': 'energy_hatch.output_64a',
            'MANA_GENERATOR': 'energy_hatch.output_64a',
            'PRIMITIVE_MAGIC_ENERGY': 'energy_hatch.input_64a',
    }.items():
        start = text.index(f' {field} =')
        end = text.index('.register(),', start)
        body = text[start:end].rstrip()
        body = re.sub(r'\n +\.(?:tips?|renderer|workableManaTieredHullRenderer)\(.*?(?=\n +\.|$)', '', body, flags=re.S)
        body = body.rstrip() + f'\n                    .overlayTieredHullRenderer("{overlay}")' + \
            f'\n                    .tooltips(Component.translatable("gtoceum_core.magic.{field.lower()}"))\n                    '
        text = text[:start] + body + text[end:]
    text = text.replace('.renderer(() -> new OverlayManaTieredMachineRenderer(tier, GTCEu.id("block/machine/part/hull")))',
                        '.overlayTieredHullRenderer("hull")')
    text = text.replace('.tips(Tips.lore(Component.translatable("gtceu.machine.hull.tooltip")))',
                        '.tooltips(Component.translatable("gtceu.machine.hull.tooltip"))')
    for name in ('ManaEnergyConverter', 'ManaHatchPartMachine'):
        text = pr.add_import(text, f'dev.gtoceum.core.common.machine.mana.{name}')
    return text


def large_machines(text):
    """Keep LARGE_MACHINES, with the overclock of GregTech Modern 8's own large machines."""
    fields = set(re.findall(r'\b(?:Multiblock)?MachineDefinition(?:\[\])?\s+([A-Z][A-Z0-9_]*)\s*=', Source(text).masked))
    if not LARGE_MACHINES <= fields:
        raise ValueError(f'Missing upstream large machines: {LARGE_MACHINES - fields}')
    # The catalogue lists GregTech's machines for GTOCore's own menus.
    text, count = re.subn(r'\n    private static final ReferenceOpenHashSet<MultiblockMachineDefinition> CATALOG_MACHINES.*?\n    \}\n',
                          '\n', text, flags=re.S)
    if count != 1:
        raise ValueError('Review the changed large machine catalogue')
    text = without_machine_fields(text, fields - LARGE_MACHINES - {'CATALOG_MACHINES'})
    text = text.replace('class GCYMMachines', 'class LargeMachines')
    text = text.replace('.recipeModifier(GTORecipeModifiers.UPGRADE_GCYM_OVERCLOCKING)', '.parallelizableOverclock()')
    return re.sub(r'\.recipeTypes\((GTORecipeTypes\.ROLLING_RECIPES)\)\s*\.recipeTypes\(', r'.recipeTypes(\1, ', text)


def structure_api(text):
    """The core's names for the structure API. Imports keep GTOCore's names here; port_imports resolves them."""
    for path, name in STRUCTURE_API.items():
        text = re.sub(rf'(?<![\w.]){path.rsplit(".", 1)[-1]}\b', name, text)
    return text.replace('.constraints(', '.symbols(')


def port(source, index, known):
    text = structure_api((GTO / 'common/data' / source).read_text(encoding='utf-8'))
    if source == 'machines/ManaMachine.java':
        text = mana_baseline(text)
    if source == 'machines/GCYMMachines.java':
        text = large_machines(text)
    if source == 'GTOMachines.java':
        # ArcadeMachines registers the first; CREATIVE_HEAT_SOURCE below replaces the second.
        text = without_machine_fields(text, ['VILLAGE_TRADING_STATION', 'CREATIVE_HEAT_SOURCE'])
    text = recovery(production_modifiers(text))
    if source in SPACE_CONTROLLERS:
        text = without_machine_fields(text, SPACE_CONTROLLERS[source])
    text = text.replace('package com.gtocore.', 'package dev.gtoceum.core.', 1)
    for package, target in WILDCARDS.items():
        text = text.replace(f'import {package}.*;', f'import {target}.*;')
    # GTOCore's tags that GregTech Modern 8 declares with the same IDs
    for tag in SAME_ID_TAGS:
        if re.search(rf'\bTags\.{tag}\b', text):
            text = re.sub(rf'\bTags\.{tag}\b', f'CustomTags.{tag}', text)
            text = pr.add_import(text, 'com.gregtechceu.gtceu.data.recipe.CustomTags')
    text = pr.port_imports(text, index, known)
    # GTOCore's GregTech fork has blockDirection in its Predicates; the core's stand-in is in GTOPredicates.
    if re.search(r'(?<![\w.])blockDirection\(', text) and not re.search(
            r'import static dev\.gtoceum\.core\.api\.pattern\.GTOPredicates\.(?:\*|blockDirection);', text):
        text = pr.add_import(text, 'dev.gtoceum.core.api.pattern.GTOPredicates.blockDirection', static=True)
    # The mixer uses ordinary electric processing with a perfect overclock. Its machine only keeps the colored pools.
    if source == 'machines/MultiBlockD.java':
        text = text.replace('.or(Predicates.abilities(', '.or(abilities(')
    if source == 'machines/MultiBlockI.java':
        text = text.replace('PigmentMixer::new', 'dev.gtoceum.core.common.machine.multiblock.electric.PigmentMixerMachine::new')
        text = text.replace('.recipeModifier(RecipeModifier.PERFECT_OVERCLOCKING)', '.perfectOverclock()')
    text = re.sub(r'\.renderer\(FluidRenderer\.create\(([^;]*?)\)\)\s*\.hasTESR\(true\)',
                  r'.workableCasingRenderer(\1).recipeFluid()', text)
    # The mixer's dyes are drawn; the algae farm's fluids are blocks of its structure.
    text = re.sub(r'(PIGMENT_MIXER = .*?)\.renderer\(MultiFluidRenderer\.create\(([^;]*?)\)\)\s*\.hasTESR\(true\)',
                  r'\1.workableCasingRenderer(\2).effect("pigments")', text, flags=re.S)
    text = re.sub(r'\.renderer\(MultiFluidRenderer\.create\(([^;]*?\))\)\)',
                  r'.workableCasingRenderer(\1)', text)
    for renderer, (casing, effect) in EFFECTS.items():
        text = text.replace(f'.renderer({renderer}::new)',
                            f'.workableCasingRenderer({casing}, GTCEu.id("block/multiblock/fusion_reactor"))'
                            f'.effect("{effect}")')
    text = re.sub(r'\.renderer\(\(\) -> new AssemblyLineRenderer\(([^;]*?\))\)\)\s*\.hasTESR\(true\)',
                  r'.workableCasingRenderer(\1).assemblyLineBeams()', text)
    text = re.sub(r'\.renderer\(\(\) -> new FusionReactorRenderer\(FusionCasings\.getCasingType\(tier\)\.getTexture\(\),\s*',
                  '.fusionRing().workableCasingRenderer(GTOCore.id("block/casings/fusion/" + '
                  '(tier == GTValues.UHV ? "fusion_casing_mk4" : "fusion_casing_mk5")), ', text)
    text = text.replace('GTCEu.id("block/multiblock/fusion_reactor")))\n                    .hasTESR(true)',
                        'GTCEu.id("block/multiblock/fusion_reactor"))')
    text = text.replace('.renderer(() -> new AdvancedFusionReactorRenderer(FusionCasings.getCasingType(LuV).getTexture(), '
                        'GTCEu.id("block/multiblock/fusion_reactor")))',
                        '.workableCasingRenderer(GTCEu.id("block/casings/fusion/fusion_casing"), '
                        'GTCEu.id("block/multiblock/fusion_reactor")).effect("fusion")')
    text = re.sub(r'\.renderer\(\(\) -> new ArrayMachineRenderer\(([^\n]+)\)\)',
                  r'.workableCasingRenderer(\1)', text)
    if source == 'machines/MultiBlockA.java':
        # CustomRecipeLogic already discards a cached roll after one cycle.
        start = text.index(' RECYCLER =')
        end = text.index('.register();', start)
        body = text[start:end]
        body = re.sub(r'CustomParallelMultiblockMachine\.createParallel\(m -> [^\n]+',
                      'dev.gtoceum.core.common.machine.multiblock.electric.RecyclerMachine::new)', body, count=1)
        body = re.sub(r'\n +\.onWorking\(m -> \{.*?\n +\}\)', '', body, count=1, flags=re.S)
        text = text[:start] + body + text[end:]
    if source == 'machines/MultiBlockD.java':
        text = text.replace('RegistriesUtils.getBlock("farmersdelight:rich_soil")',
                            'RegistriesUtils.optionalBlock("farmersdelight:rich_soil", net.minecraft.world.level.block.Blocks.FARMLAND)')
        text = text.replace('GTOPredicates.dtpfCoils()', 'heatingCoils().or(blocks(GTOBlocks.URUIUM_COIL_BLOCK.get()))')
        text = text.replace('.recipeTypes(GTORecipeTypes.DIMENSIONALLY_TRANSCENDENT_PLASMA_FORGE_RECIPES)\n'
                            '            .recipeTypes(GTORecipeTypes.STELLAR_FORGE_RECIPES)',
                            '.recipeTypes(GTORecipeTypes.DIMENSIONALLY_TRANSCENDENT_PLASMA_FORGE_RECIPES, '
                            'GTORecipeTypes.STELLAR_FORGE_RECIPES)')
        text = text.replace('AdvancedAssemblyLineMachine::new',
                            'com.gregtechceu.gtceu.common.machine.multiblock.electric.AssemblyLineMachine::new')
        text = text.replace('.recipeModifiers(GTORecipeModifiers.POWER_AMPLIFIER, AdvancedAssemblyLineMachine::orderedParallel, RecipeModifier::laserLossOverclocking)',
                            '.assemblyLine()')
        text = text.replace('abilities(GTOPartAbility.ITEMS_INPUT_BUS)', 'abilities(IMPORT_ITEMS)')
        text = text.replace('abilities(IMPORT_FLUIDS).excluding(DUAL_INPUT)', 'abilities(IMPORT_FLUIDS)')
        text = text.replace('abilities(EXPORT_ITEMS).addTooltips(Component.translatable("gtceu.multiblock.pattern.location_end"))',
                            'abilities(EXPORT_ITEMS)')
    if source == 'machines/MultiBlockI.java':
        # Standard item buses carry starter stock, lamps and output. ME buses work through the same abilities.
        text = text.replace('blocks(GTAEMachines.ALGAE_ACCESS_HATCH.get()).setExactLimit(1)',
                            'abilities(IMPORT_ITEMS).setMinGlobalLimited(1)).or(abilities(EXPORT_ITEMS).setMinGlobalLimited(1)')
    if source == 'machines/MultiBlockG.java':
        text = text.replace('blocks(ANCIENT_REACTOR_CORE.get())', 'blocks(dev.gtoceum.core.ae.CoreAE.ancientReactor())')
        text = text.replace('VoidTransporterMachine.create(2, 1920, VoidTransporterMachine.teleportToDimension(GTODimensions.THE_NETHER, new BlockPos(0, 63, 0)))',
                            'VoidTransporterMachine.create(2, 1920)')
    if source == 'machines/MultiBlockH.java':
        for block, material in (('gtceu:magnetic_neodymium_block', 'GTMaterials.NeodymiumMagnetic'),
                                ('gtceu:magnetic_samarium_block', 'GTMaterials.SamariumMagnetic'),
                                ('gtocore:energetic_netherite_block', 'GTOMaterials.EnergeticNetherite')):
            text = text.replace(f'RegistriesUtils.getBlock("{block}")',
                                'com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper.getBlock('
                                f'com.gregtechceu.gtceu.api.data.tag.TagPrefix.block, {material})')
        text = text.replace('NoRecipeLogicMultiblockMachine::new',
                            'com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine::new')
    if source == 'machines/MultiBlockI.java':
        text = text.replace('MultiBlockFileReader.piece(definition.getName())',
                            'MultiBlockFileReader.piece(definition.getId().getPath())')
    if source == 'machines/MultiBlockC.java':
        text = text.replace('PrimitiveDistillationTowerMachine::new)', 'PrimitiveDistillationTowerMachine::new).distillationLayers()')
        text = text.replace('blocks(GTOMachines.HEAT_HATCH.get())', 'machines(GTOMachines.HEAT_HATCH.get())')
        text = text.replace('.setPreviewCount(1)), abilities(HEAT_CONDUCTION))', '.setPreviewCount(1)))')
    if source == 'GTOMachines.java':
        text = text.replace('.workableTieredHullRenderer(GTMThings.id("block/machines/wireless_energy_monitor"))',
                            '.overlayTieredHullRenderer("item_bus.export")')
        text = text.replace('CraftingStationMachine::new)', 'CraftingStationMachine::new).tier(ULV)')
        text = text.replace('.renderer(RedstoneTimerRenderer::new)', '.tier(LV)')
        text = without_machine_fields(text, ['TRAVEL_ANCHOR'])
        text = pr.add_import(text, 'dev.gtoceum.core.ae.MeWirelessConnectMachine')
        text = pr.add_import(text, 'dev.gtoceum.core.common.machine.noenergy.PlatformDeploymentMachine')
        text = text.replace('MeWirelessConnectMachine::new)', 'MeWirelessConnectMachine::new).tier(EV).overlayTieredHullRenderer("item_bus.import")')
        text = text.replace('.renderer(MeWirelessConnectMachineRenderer::new)', '')
        text = text.replace('.workableManaTieredHullRenderer(2, GTCEu.id("block/multiblock/fusion_reactor"))',
                            '.tier(MV).overlayTieredHullRenderer("item_bus.export")')
        text = text.replace('.editableUI(SimpleNoEnergyMachine.EDITABLE_UI_CREATOR.apply(GTCEu.id("ray_beam_polarizer"), GTORecipeTypes.BEAM_POLARIZE_RECIPES))',
                            '.ui(GTSingleblockMachinePanels.GENERAL_MACHINE)')
        text = text.replace('ExhaustFanMachine::new)', 'ExhaustFanMachine::new).abilities(PartAbility.MUFFLER)')
        text = text.replace('h -> new ParallelHatchPartMachine(h, -1)', 'InfiniteParallelHatch::new')
        text = text.replace('.abilities(PartAbility.IMPORT_ITEMS, GTOPartAbility.ITEMS_INPUT_BUS)',
                            '.abilities(PartAbility.IMPORT_ITEMS)')
        text = text.replace('.renderer(() -> new WindMillTurbineRenderer(tier))',
                            '.overlayTieredHullRenderer("wind_mill_turbine").effect("wind_mill")')
        text = text.replace('.renderer(BallHatchRenderer::new)', '.effect("grind_balls")')
    for access in ('MACHINE_ACCESS_TERMINAL', 'MACHINE_ACCESS_LINK'):
        text = text.replace('blocks(GTOMachines.' + access + '.get())', 'machines(GTOMachines.' + access + ')')
    if source == 'machines/MultiBlockH.java':
        # The chamber distributes sources from a separate import bus to the processing hatches.
        text = text.replace('.or(blocks(GTOMachines.NEUTRON_IRRADIATION_HATCH.get()))',
                            '.or(machines(GTOMachines.NEUTRON_IRRADIATION_HATCH.get()).setMinGlobalLimited(1))\n'
                            '                                    .or(abilities(IMPORT_ITEMS).setMinGlobalLimited(1))')
        text = text.replace('blocks(GTOMachines.NEUTRON_SENSOR.get())', 'machines(GTOMachines.NEUTRON_SENSOR.get())')
    if source == 'machines/MultiBlockB.java':
        text, plants = re.subn(r'(multiblock\("water_purification_plant"(?:(?!multiblock\().)*?\.workableCasingRenderer\([^\n]*\))(;?\n)',
                               r'\1.effect("link_range")\2', text, count=1, flags=re.S)
        assert plants == 1, 'purification plant effect'
    if source == 'machines/MultiBlockA.java':
        text, forges = re.subn(r'(multiblock\("stellar_forge"[^\n]*\n\s*\.allRotation\(\))',
                               r'\1\n            .tips(Component.translatable("gtoceum_core.machine.stellar_forge.tooltip"))',
                               text, count=1)
        assert forges == 1, 'stellar forge warning'
        text = text.replace('.renderer(DigitalMinerRenderer::new)',
                            '.workableCasingRenderer(GTCEu.id("block/casings/solid/machine_casing_solid_steel"), '
                            'GTCEu.id("block/machines/miner")).effect("mining_area")')
        text = text.replace('abilities(GTOPartAbility.ITEMS_INPUT_BUS)', 'abilities(IMPORT_ITEMS)')
        text = re.sub(r'(multiblock\("void_miner".*?\.or\(abilities\(IMPORT_FLUIDS\)\.setExactLimit\(1\)\))',
                      r'\1\n                                    .or(abilities(IMPORT_ITEMS).setExactLimit(1))', text, flags=re.S)
        text = text.replace('RegistriesUtils.getBlock("ad_astra:steel_block")',
                            'ChemicalHelper.getBlock(TagPrefix.block, GTMaterials.Steel)')
        text = text.replace('TierCasingCrossRecipeMultiblockMachine.createParallel(MachineUtils::getHatchParallel,',
                            'TierCasingCrossRecipeMultiblockMachine.createParallel(m -> m.getHatchParallel(),')
    if source == 'machines/MultiBlockD.java':
        # The normal fusion ring uses the native controller, its own overclock and the two pack casing sets.
        text = text.replace('FusionCasings.getCasingState(LuV)', 'GTBlocks.FUSION_CASING.get()')
        text = text.replace('FusionCasings.getFrameState(LuV)', 'GTOPredicates.frame(GTMaterials.NaquadahAlloy)')
        text = text.replace('FusionCasings.getCompressedCoilState(LuV)', 'GTOBlocks.IMPROVED_SUPERCONDUCTOR_COIL.get()')
        text = text.replace('FusionCasings.getCasingState(tier)',
                            '(tier == GTValues.UHV ? GTOBlocks.FUSION_CASING_MK4 : GTOBlocks.FUSION_CASING_MK5).get()')
        text = text.replace('FusionCasings.getCoilState(tier)',
                            '(tier == GTValues.UHV ? GTOBlocks.ADVANCED_FUSION_COIL : GTOBlocks.FUSION_COIL_MK2).get()')
        text = text.replace('StructureCellPredicate casing =', 'var casing =')
        text = text.replace('import com.gregtechceu.gtceu.api.machine.multiblockpro.constraint.'
                            'StructureCellPredicate;\n', '')
        text = text.replace('.recipeModifiers(FusionReactorMachine::recipeModifier)',
                            '.overclock(FusionReactorMachine::recipeModifier)')
        text = text.replace('GTOPredicates.fissionComponent()',
                            'blocks(GTOBlocks.FISSION_FUEL_COMPONENT.get(), GTOBlocks.FISSION_COOLER_COMPONENT.get()).setPreviewCount(1)')
        text = text.replace('.or(Predicates.blocks(ManaMachine.MANA_AMPLIFIER_HATCH.get()).setMaxGlobalLimited(1)))', ')')
        text = text.replace('blocks(GTOMachines.CATALYST_HATCH.get())', 'machines(GTOMachines.CATALYST_HATCH)')
        text = text.replace('blocks(CATALYSIS_DATA_HOLDER.get())', 'machines(ExResearchMachines.CATALYSIS_DATA_HOLDER)')
        text = pr.add_import(text, 'dev.gtoceum.core.common.machine.multiblock.electric.processing.ProcessingPlantMachine')
    if source == 'machines/MultiBlockF.java':
        text = pr.add_import(text, 'dev.gtoceum.core.common.machine.multiblock.electric.processing.CompoundExtremeCoolingMachine')
    if source in ('machines/MultiBlockD.java', 'machines/MultiBlockH.java'):
        for sensor in ('NEUTRON_SENSOR', 'HEAT_SENSOR'):
            text = text.replace('blocks(GTOMachines.' + sensor + '.get())', 'machines(GTOMachines.' + sensor + '.get())')
    if source == 'machines/MultiBlockC.java':
        text = re.sub(r'(multiblock\("advanced_infinite_driller".*?\.wherePart\(\'C\', blocks\(GTOBlocks.HYPER_MECHANICAL_CASING.get\(\)\))',
                      r'\1\n                                    .or(abilities(IMPORT_ITEMS).setExactLimit(1))', text, flags=re.S)
        text = re.sub(r'(multiblock\("advanced_infinite_driller".*?abilities\(IMPORT_FLUIDS\).setMaxGlobalLimited\(2\))',
                      r'\1.setPreviewCount(1)', text, flags=re.S)
        text = re.sub(r"\.where\('G', abilities\(EXPORT_FLUIDS\)\.or\(blocks\(CustomMachines\.ME_EXPORT_BUFFER.*?LEGACY_FLUID_EXPORT_HATCH_ME\.get\(\)\)\)\)",
                      ".wherePart('G', abilities(EXPORT_FLUIDS))", text, flags=re.S)
        text = text.replace(".port('N', GTOMachineProtocols.MODULE_PORT)", "")
        text = text.replace(".where('S', controller(definition)))\n"
                            "                    .atPort(GTOMachineProtocols.MODULE_PORT, Slot.machines(GTOMachineProtocols.NANITES_MODULE))",
                            ".where('S', controller(definition))\n"
                            "                            .where('N', air().or(machines(ORE_EXTRACTION_MODULE.get(), BIOENGINEERING_MODULE.get(), POLYMER_TWISTING_MODULE.get(), MAGICA_MODULE.get()))))")
        # A core without Botania and Extra Botany still loads the module, with barriers for their blocks.
        start = text.index(' MAGICA_MODULE =')
        end = text.index('.register();', start)
        text = text[:start] + re.sub(r'RegistriesUtils\.getBlock\(("[^"]+")\)',
                                     r'RegistriesUtils.optionalBlock(\1, net.minecraft.world.level.block.Blocks.BARRIER)',
                                     text[start:end]) + text[end:]
    if source == 'machines/MultiBlockG.java':
        # GregTech 8's ME fluid hatches have no 1x, 4x or 9x ability. GTO's older variants are not in it.
        text, farms = re.subn(
            r"\.wherePart\('G', (blocks\(GTBlocks\.PLASTCRETE\.get\(\)\)(?:(?!\.where).)*?)\s*\.or\(blocks\(FLUID_IMPORT_HATCH_ME"
            r"\.get\(\), STOCKING_IMPORT_HATCH_ME\.get\(\),\s*LEGACY_FLUID_IMPORT_HATCH_ME\.get\(\), "
            r"LEGACY_STOCKING_IMPORT_HATCH_ME\.get\(\)\)\)((?:(?!\.where).)*?)\)(\s*\.where\('H')",
            r".wherePart('G', GTOPredicates.orMEFluidInput(\1\2))\3", text, flags=re.S)
        assert farms == 1, 'algae farm hatches'
        for suffix, hatch in (('', 'FACTORY'), ('PULL_', 'PULL')):
            field = 'MOLECULAR_ASSEMBLY_FACTORY_' + suffix + 'PATTERN_HATCH'
            text = re.sub(r'blocks\(GTAEMachines\.' + field + r'\.get\(\),\s*GTAEMachines\.LEGACY_' + field
                          + r'\.get\(\)\)', 'machines(dev.gtoceum.core.ae.CraftPatternHatch.' + hatch + ').setPreviewCount(1)', text)
        text = text.replace('blocks(GTAEMachines.ME_CRAFT_PATTERN_PART_MACHINE.get(), GTAEMachines.LEGACY_ME_CRAFT_PATTERN_PART_MACHINE.get())',
                            'machines(dev.gtoceum.core.ae.CraftPatternHatch.HATCH).setMinGlobalLimited(1, 1)')
        text = re.sub(r'(multiblock\("super_molecular_assembler".*?abilities\(INPUT_ENERGY\))\.setMaxGlobalLimited\(2\)',
                      r'\1.setMinGlobalLimited(1, 1).setMaxGlobalLimited(2)', text, flags=re.S)
        text = text.replace('blocks(GTOMachines.SPOOL_HATCH.get())', 'machines(GTOMachines.SPOOL_HATCH.get())')
        # The machine interface forwards to the controller. Only the optional amplifier is absent.
        text = text.replace('blocks(GTOMachines.MACHINE_ACCESS_INTERFACE.get())',
                            'machines(GTOMachines.MACHINE_ACCESS_INTERFACE.get())')
        text = re.sub(r'(?m)^ +\.or\(blocks\(ManaMachine\.MANA_AMPLIFIER_HATCH[^\n]+\n',
                      '', text)
        text = text.replace('VNF[tier] + " Processing Array"', 'VN[tier] + " Processing Array"')
        for block, fallback in [('farmersdelight:rich_soil', 'FARMLAND'),
                                ('ars_nouveau:smooth_sourcestone', 'BARRIER'),
                                ('botania:mana_glass', 'BARRIER')]:
            text = text.replace(f'RegistriesUtils.getBlock("{block}")',
                                f'RegistriesUtils.optionalBlock("{block}", net.minecraft.world.level.block.Blocks.{fallback})')
    if source == 'machines/GeneratorMultiblock.java':
        # The tooltip names fluids, which are not registered yet when the machines are defined.
        text = re.sub(r'\.tips\(GTOMachineTooltips\.thermalReactorTooltips\(\s*"\w+",\s*(\w+),.*?"\)\)(?=\n)',
                      r'.tooltipBuilder((stack, lines) -> lines.addAll(\1.tooltip()))', text, flags=re.S)
        for reactor in ('HYPER_REACTOR', 'ADVANCED_HYPER_REACTOR'):
            start = text.index(' ' + reactor + ' =')
            end = text.index('.register();', start)
            body = text[start:end]
            for ability in ('IMPORT_FLUIDS', 'OUTPUT_LASER'):
                body = body.replace(f'abilities({ability})', f'abilities({ability}).setPreviewCount(1)')
            text = text[:start] + body + text[end:]
        # Both controllers quote the entire EU/t and duration themselves, including the live rod and boost.
        for controller in ('BioOscillationGenerator', 'BioOscillationElectricStimulator'):
            text = text.replace(controller + '::new)', controller + '::new).noRecipeModifier()')
        text = text.replace(".port('#', GTOMachineProtocols.MODULE_PORT)", '')
        text = text.replace('            .mountedOn(GTOMachineProtocols.BIO_STIMULATOR)\n', '')
        text = text.replace(".where('f', blocks(GTBlocks.FUSION_GLASS.get())))\n"
                            "                    .atPort(GTOMachineProtocols.MODULE_PORT, Slot.machines(GTOMachineProtocols.BIO_STIMULATOR))",
                            ".where('f', blocks(GTBlocks.FUSION_GLASS.get()))\n"
                            "                            .where('#', air().or(machines(BIO_OSCILLATION_ELECTRIC_STIMULATOR.get()))))")
        for field in ['GTOMachines.CONNECTING_ROD_HATCH', 'GTOMachines.TISSUE_SENSOR', 'ExResearchMachines.ENERGY_DATA_HOLDER']:
            text = text.replace(f'blocks({field}.get())', f'machines({field}.get())')
        start = text.index(' BIO_OSCILLATION_ELECTRIC_STIMULATOR =')
        end = text.index('.register();', start)
        module = text[start:end].replace('            .generator()\n', '').replace('abilities(INPUT_ENERGY)', 'abilities(INPUT_ENERGY).setPreviewCount(1)')
        text = text[:start] + module + text[end:]
        start = text.index(' BIO_OSCILLATION_GENERATOR =')
        end = text.index('.register();', start)
        body = text[start:end].replace('machines(GTOMachines.CONNECTING_ROD_HATCH.get()).setMaxGlobalLimited(1)',
                                       'machines(GTOMachines.CONNECTING_ROD_HATCH.get()).setExactLimit(1)')
        for ability in ('IMPORT_ITEMS', 'IMPORT_FLUIDS', 'EXPORT_FLUIDS', 'OUTPUT_ENERGY'):
            body = body.replace(f'abilities({ability})', f'abilities({ability}).setPreviewCount(1)')
        text = text[:start] + body + text[end:]
        text = text.replace('blocks(GTOMachines.WIRELESS_ENERGY_INTERFACE_HATCH.get())',
                            'machines(GTOMachines.WIRELESS_ENERGY_INTERFACE_HATCH)')
        text = text.replace('.renderer(AnnihilateGeneratorRenderer::new)',
                            '.workableCasingRenderer(GTCEu.id("block/casings/hpca/high_power_casing"), '
                            'GTOCore.id("block/multiblock/general0")).effect("star")')
        text = text.replace('.recipeTypes(GTORecipeTypes.FUEL_CELL_ENERGY_ABSORPTION_RECIPES)\n'
                            '            .recipeTypes(GTORecipeTypes.FUEL_CELL_ENERGY_RELEASE_RECIPES)',
                            '.recipeTypes(GTORecipeTypes.FUEL_CELL_ENERGY_ABSORPTION_RECIPES, '
                            'GTORecipeTypes.FUEL_CELL_ENERGY_RELEASE_RECIPES)')
        # The controller handles mode-dependent scaling through IOwnRecipeModifier.
        text = re.sub(r'            \.recipeModifier\(\(m, u, r\) -> \{\s*if \(m instanceof FlowFuelCellGenerator .*?}\)\n',
                      '', text, flags=re.S)
    if source == 'machines/MultiBlockG.java':
        text = text.replace('.structure(MultiblockMEStorageMachine::structure)\n'
                            '            .blockBuilder(b -> b.properties(p -> p.explosionResistance(100)))',
                            '.structure(MultiblockMEStorageMachine::structure)')
        start = text.index(' WIRELESS_CHARGER =')
        end = text.index('.register();', start)
        text = text[:start] + text[start:end].replace('            .checkPriority(1000)\n', '') + text[end:]
        text = text.replace('WirelessChargerMachine::new)',
                            'dev.gtoceum.core.common.machine.multiblock.electric.AreaChargerMachine::new).noRecipeModifier()')
        text = text.replace('.ruleTooltips(GTORules.WIRELESS_CHARGER_AMOUNT)',
                            '.tips(Component.translatable("gtoceum_core.charger.tooltip"))')
        text = text.replace(".wherePart('a', blocks(GTBlocks.CASING_STEEL_SOLID.get()).or(abilities(INPUT_ENERGY)))",
                            ".wherePart('a', blocks(GTBlocks.CASING_STEEL_SOLID.get()).or(abilities(INPUT_ENERGY).setMinGlobalLimited(1, 1)))")
        text = text.replace("blocks(GTOMachines.VAULT_HATCH.get())", "machines(GTOMachines.VAULT_HATCH.get()).setExactLimit(1)")
        text = text.replace("abilities(GTOPartAbility.ITEMS_INPUT_BUS)", "abilities(IMPORT_ITEMS).setMinGlobalLimited(1, 1)")
        text = text.replace('.blockBuilder(b -> b.properties(p -> p.explosionResistance(100)))',
                            '.blockProp(p -> p.explosionResistance(100))')
        text = text.replace('AEKeyTypes.ITEMS', 'appeng.api.stacks.AEKeyType.items()')
        text = text.replace('AEKeyTypes.FLUIDS', 'appeng.api.stacks.AEKeyType.fluids()')
    if source == 'GTOMachines.java':
        text = text.replace('.modelRenderer(() -> GTCEu.id("block/machine/part/primitive_blast_furnace_hatch"))',
                            '.abilities(com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.PRIMITIVE_BLAST_FURNACE_HATCH)\n'
                            '            .workableCasingRenderer(GTCEu.id("block/casings/solid/machine_primitive_bricks"), '
                            'GtoceumCore.id("block/machines/heater/basic"))')
        for part, terminal in [('Terminal', 'true'), ('Link', 'false')]:
            text = text.replace(f'MachineAccess{part}PartMachine::new',
                                'info -> new dev.gtoceum.core.api.machine.multiblock.MachineAccessPort(info, ' + terminal + ')')
        # One heat network handles the six public heater, valve and coolant definitions.
        thermal = 'dev.gtoceum.core.common.machine.ThermalMachine'
        for field, tier, recipe, overlay in [
                ('HEATER', 'ULV', 'GTRecipeTypes.STEAM_BOILER_RECIPES', 'electric_furnace'),
                ('ELECTRIC_HEATER', 'LV', 'GTRecipeTypes.DUMMY_RECIPES', 'electric_furnace'),
                ('COOLER', 'ULV', 'GTORecipeTypes.F1A1B', 'fluid_solidifier'),
                ('ADVANCED_COOLER', 'MV', 'GTORecipeTypes.F1A1B', 'fluid_solidifier'),
                ('BOILER', 'ULV', 'GTORecipeTypes.F1A1B', 'fluid_heater'),
                ('HEAT_VALVE', 'LV', 'GTRecipeTypes.DUMMY_RECIPES', 'pump')]:
            text = re.sub(r'(MachineDefinition ' + field + r' = machine\("[^"]+", "[^"]+", ).*?\.register\(\);',
                          rf'\1info -> new {thermal}(info, GTValues.{tier}, {thermal}.Kind.{field}))'
                          f'\n            .tier(GTValues.{tier}).nonYAxisRotation().recipeType({recipe})'
                          f'\n            .noRecipeModifier().workableTieredHullRenderer(GTCEu.id("block/machines/{overlay}"))'
                          '\n            .register();', text, flags=re.S)
        text = text.replace('WirelessEnergyInterfacePartMachine::new',
                            'info -> new dev.gtoceum.core.common.wireless.energy.WirelessEnergyHatch('
                            'info, GTValues.MAX, IO.OUT, 1048576)')
        text = text.replace('GTORecipeTypes.DIGITAL_MINER_RECIPE', 'GTRecipeTypes.DUMMY_RECIPES')
        text = text.replace('.renderer(() -> new OverlayTieredMachineRenderer(IV, GTCEu.id("block/machine/part/data_access_hatch")))',
                            '.workableTieredHullRenderer(GTCEu.id("block/machine/part/data_access_hatch"))')
        text = text.replace('.noneRotation()\n                    .recipeModifier(BeamGeneratorMachine.BEAM_OVERCLOCK)',
                            '.allRotation()\n                    .recipeModifier(BeamGeneratorMachine.BEAM_OVERCLOCK)')
        text = text.replace('PartAbility.UTILITY, HEAT_CONDUCTION', 'HEAT_CONDUCTION')
        # The two orbital utility ports are matched by machine definition in SpaceInfrastructure.
        text = text.replace('SpaceShieldHatch::new)', 'SpaceShieldHatch::new).tier(GTValues.UEV)')
        text = text.replace('            .abilities(PartAbility.UTILITY)\n', '')
        text = text.replace('HeatHatchPartMachine(h, 850, 1, 1)', 'HeatHatchPartMachine(h, 850)')
        text = text.replace('HeatHatchPartMachine(h, 3600, 2, 4, false)', 'HeatHatchPartMachine(h, 3600)')
        # Modern's dual hatches advertise both input abilities.
        text = text.replace('PartAbility.IMPORT_ITEMS, PartAbility.DUAL_INPUT',
                            'PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS')
        text = re.sub(r'(machine\("data_export_machine".*?\.recipeType\()GTRecipeTypes.DUMMY_RECIPES\)',
                      r'\1DataExportMachine.RECIPES)', text, flags=re.S)
    # The controller validates the research holder's facing when it forms.
    text = text.replace('blockDirection(RESEARCH_HOLDER.get(), RelativeDirection.FRONT)', 'machines(RESEARCH_HOLDER)')
    if source == 'machines/ExResearchMachines.java':
        text = pr.add_import(text, 'dev.gtoceum.core.common.machine.multiblock.electric.SupercomputingCenterMachine')
        text = text.replace('            .checkPriority(10000)\n', '')
        text = text.replace('abilities(GTOPartAbility.COMPUTING_COMPONENT, HPCA_COMPONENT)', 'abilities(HPCA_COMPONENT)')
        text = text.replace("blocks(GTOMachines.THERMAL_CONDUCTOR_HATCH.get())",
                            "machines(GTOMachines.THERMAL_CONDUCTOR_HATCH)")
        text = text.replace("abilities(COMPUTATION_DATA_TRANSMISSION).setMaxGlobalLimited(1)",
                            "abilities(COMPUTATION_DATA_TRANSMISSION).setExactLimit(1)")
        for series, kind, tier in [('nich', 'empty', 'UV'), ('gwca', 'empty', 'UEV'), ('nich', 'bridge', 'UHV')]:
            name = f'{series}_{kind}_component'
            text = re.sub(r'registerHPCAPart\(\s*("' + name + r'", "[^"]+")\s*,.*?\.register\(\)',
                          r'machine(\1, dev.gtoceum.core.api.space.OrbitalComputing::' + kind +
                          ').tier(GTValues.' + tier + ').allRotation().abilities(PartAbility.HPCA_COMPONENT)'
                          '.notAllowSharedTooltips().register()', text, flags=re.S)
        text = text.replace("blocks(RESEARCH_HOLDER.get())", "machines(RESEARCH_HOLDER)")
        text = text.replace("blocks(INTELLIGENT_SCANNING_ME_PROXY.get())", "machines(INTELLIGENT_SCANNING_ME_PROXY)")
        text = text.replace('.recipeTypes(SCANNER_RECIPES)', '.recipeTypes(GTRecipeTypes.SCANNER_RECIPES)')
        text = text.replace('setExactLimit(1)),\n                                    abilities(HEAT_CONDUCTION))', 'setExactLimit(1)))')
        for zone in ('LOW_TEMP_INTERFACE', 'HIGH_TEMP_INTERFACE'):
            text = text.replace('GTOPredicates.recordPosition(' + zone, 'GTOPredicates.recordPosition(GTOPredicates.DataKeys.' + zone)
        # Modern already limits this plant to horizontal controller facings.
        text = text.replace('            .noTwist()\n', '')
        text = text.replace('abilities(PartAbility.INPUT_ENERGY).setMaxGlobalLimited(2))\n                                    .or(abilities(IMPORT_ITEMS))',
                            'abilities(PartAbility.INPUT_ENERGY).setMinGlobalLimited(1).setMaxGlobalLimited(2, 1))\n                                    .or(abilities(IMPORT_ITEMS))')
        text = text.replace('abilities(IMPORT_ITEMS))\n                                    .or(blocks(STORAGE_DATA_HOLDER',
                            'abilities(IMPORT_ITEMS).setMinGlobalLimited(1, 1))\n                                    .or(blocks(STORAGE_DATA_HOLDER')
        text = text.replace('com.gregtechceu.gtceu.common.machine.multiblock.part.DataAccessHatchMachine',
                            'dev.gtoceum.core.common.machine.multiblock.part.research.AdvancedDataAccessHatch')
        text = re.sub(r'new DataAccessHatchMachine\(holder, (UHV|UIV|OpV), false\)',
                      r'new AdvancedDataAccessHatch(holder, \1)', text)
        # The sampler has its own predicate. Advertising it as a dynamo consumes Modern's one output slot.
        text = text.replace('            .abilities(OUTPUT_ENERGY, OUTPUT_LASER)\n', '')
    if source == 'machines/GCYMMachines.java':
        text = pr.add_import(text, 'dev.gtoceum.core.api.machine.multiblock.GCYMMultiblockMachine')
    text = port_tooltips.inline(text, WORDING)
    if re.search(r'\bStatKind\.', text):
        text = pr.add_import(text, 'dev.gtoceum.core.api.tooltip.StatKind')
    text = re.sub(r'\n{3,}', '\n\n', text)
    text = re.sub(r'\bResourceLocation\b', 'Identifier', text)
    text = re.sub(r'new Identifier\(([^,()]+),', r'Identifier.fromNamespaceAndPath(\1,', text)
    text = re.sub(r'new Identifier\(', 'Identifier.parse(', text)
    text = re.sub(r'\bGTOCore\.', 'GtoceumCore.', text)
    # The cracker needs GTO's discount cap for extended coils. Modern supplies the oven modifier.
    ported = COIL_OVERCLOCK.sub(
        lambda m: f'.parallelizableOverclock().overclock({COIL_OVERCLOCKS[m[1]]})', text)
    if ported != text and 'import com.gregtechceu.gtceu.common.data.*;' not in ported:
        ported = pr.add_import(ported, 'com.gregtechceu.gtceu.common.data.GTRecipeModifiers')
    text = ported
    # GregTech Odyssey's fork's accurate parallel modifier: the core's, as GregTech Modern 8 has none
    if re.search(r'\bRecipeModifier\.accurateParallel\(', text):
        text = re.sub(r'\bRecipeModifier\.accurateParallel\(', 'IParallelMachine.accurateParallel(', text)
        text = pr.add_import(text, 'dev.gtoceum.core.api.machine.multiblock.IParallelMachine')
    # A machine's recipe type compared with one of the type fields: GregTech Modern 8's fields hold the type's entry
    text = re.sub(r'(\.getRecipeType\(\)\s*[!=]=\s*GTO?RecipeTypes\.[A-Z0-9_]+)\b(?!\.get\()', r'\1.get()', text)
    # A helper's recipe type parameter takes the type's entry, which registration resolves once types are registered;
    # the helpers compare it with GTORecipeTypes' entries
    retyped = re.sub(r'\bGTRecipeType(\s+\w+\s*[,)])', r'GTRecipeTypeEntry\1', text)
    if retyped != text:
        text = pr.add_import(retyped, 'com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry')
    # A helper's local or record that picks one of GregTech's materials holds the material's entry, because materials
    # register after the machines; GTOPredicates.frame reads it when the structure is built
    retyped = CONDITIONAL_MATERIAL.sub(r'Supplier<? extends Material> \1', text)
    retyped = MATERIAL_COMPONENT.sub(r'\1Supplier<? extends Material> \2', retyped)
    if retyped != text:
        text = pr.add_import(retyped, 'java.util.function.Supplier')
    text = text.replace('"gtocore:', '"gtoceum_core:').replace('"gtocore.', '"gtoceum_core.')
    text = FIELD_RETYPE.sub(lambda m: f'{m[1]} MachineEntry<{m[2] or ""}MachineDefinition>{m[3] or ""} {m[4]}{m[5]}',
                            text)
    text = PAIR_RETYPE.sub('Pair<MachineEntry<MachineDefinition>, MachineEntry<MachineDefinition>>', text)
    # A machine block in a structure: GregTech Modern 8's predicate takes the machine's entry
    text = machine_blocks(text, MACHINE_FIELDS)
    text = recursive_limits(text)
    # GTOCore's editable screen for a simple tiered machine: GregTech Modern 8's simple machine screen
    ui = EDITABLE_TIERED_UI.sub('.ui(GTSingleblockMachinePanels.GENERAL_MACHINE)', text)
    if ui != text:
        text = pr.add_import(ui, 'com.gregtechceu.gtceu.common.mui.GTSingleblockMachinePanels')
    if 'MachineEntry<' in text:
        text = pr.add_import(text, 'com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry')
        text = pr.add_import(text, 'com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition')
        text = pr.add_import(text, 'com.gregtechceu.gtceu.api.machine.MachineDefinition')
    if 'MufflerRecovery::' in text:
        text = pr.add_import(text, 'dev.gtoceum.core.api.machine.multiblock.MufflerRecovery')
    if 'ProductionModifiers.' in text:
        text = pr.add_import(text, 'dev.gtoceum.core.api.machine.multiblock.ProductionModifiers')
    if source == 'GTOMachines.java':
        spool = text.index('    public static final MachineEntry<MachineDefinition> SPOOL_HATCH =')
        text = text[:spool] + CREATIVE_HEAT_SOURCE + text[spool:]
    return text


COIL_OVERCLOCKS = {'CRACKER_OVERCLOCK': 'CoilMultiblockMachine.CRACKER_OVERCLOCK',
                   'PYROLYSE_OVEN_OVERCLOCK': 'GTRecipeModifiers::pyrolyseOvenOverclock'}
COIL_OVERCLOCK = re.compile(r'\.recipeModifiers\(GTORecipeModifiers\.PARALLEL, RecipeModifier\.('
                            + '|'.join(COIL_OVERCLOCKS) + r')\)')


EDITABLE_TIERED_UI = re.compile(r'\.editableUI\(SimpleTieredMachine\.EDITABLE_UI_CREATOR\.apply\('
                                r'[^()]*(?:\([^()]*\)[^()]*)*\)\)')


LIMIT_AFTER_CALL = re.compile(r'\)\s*\.(?:setExactLimit|setMinGlobalLimited|setMaxGlobalLimited|setMinLayerLimited|'
                              r'setMaxLayerLimited)\(')


def port_tooltip_class(source, index, known):
    text = (GTO / 'common/data' / source).read_text(encoding='utf-8')
    text = port_tooltips.translation(source, text, WORDING)
    text = pr.port_imports(text, index, known)
    text = text.replace('package com.gtocore.', 'package dev.gtoceum.core.')
    return text.replace('"gtocore.', '"gtoceum_core.')


def recursive_limits(text):
    """A limit set on an `.or(...)` union applies to each of its predicates in the GregTech that GTOCore was written
    for, and to the union as a whole in GregTech Modern 8, unless the union is marked recursive."""
    for m in reversed(list(LIMIT_AFTER_CALL.finditer(text))):
        depth, i = 0, m.start()
        while i >= 0:
            depth += {')': 1, '(': -1}.get(text[i], 0)
            if depth == 0:
                break
            i -= 1
        if i >= 3 and text[i - 3:i] == '.or':
            text = text[:m.start() + 1] + '.recursive()' + text[m.start() + 1:]
    return text


def describe(text):
    m = MEMBER.match(text)
    if m:
        return m.group(1)
    head = re.sub(r'\s+', ' ', text).strip()
    return head[:100]


def member_span(source, pos):
    """The class member (or top-level statement) holding pos, and whether it is a field."""
    chain = source.chain(pos)
    if not chain:
        return None, False
    span = chain[1][0] if len(chain) > 1 else chain[0][0]
    text = source.masked[span[0]:span[1]]
    is_field = bool(MEMBER.match(text)) and MEMBER.match(text).group(2) == '=' and '(' not in \
        text[:MEMBER.match(text).end(1)]
    return span, is_field


def droppable_call(source, span, pos):
    """The `.name(...)` call to leave out for an error at pos inside span, as (start, end, name), or None: the
    innermost call around pos when it only adds to the machine, or else the innermost enclosing call that does (an
    `.or(...)` option holding a missing block, say)."""
    masked = source.masked
    calls = []
    for m in re.finditer(r'\.\s*(\w+)\s*\(', masked[span[0]:span[1]]):
        dot = span[0] + m.start()
        close = source.close.get(span[0] + m.end() - 1)
        if close is not None and dot <= pos <= close:
            calls.append((close + 1 - dot, dot, close + 1, m.group(1)))
    for _, dot, end, name in sorted(calls):
        # The tower registers when GregTech forms it. The ME storage tower and the wireless charger are ported
        # without a priority too. The ME energy substation keeps its access hatch out and stays left out: core's
        # ME-managed power replaces it.
        tower_priority = name == 'checkPriority' and any(marker in masked[span[0]:dot] for marker in
                ('WirelessEnergySubstationMachine::structure', 'WirelessDimensionRepeaterMachine::new',
                 'MEStorageMachine::new', 'WirelessChargerMachine::new'))
        if name in DROPPABLE or name.endswith('Tooltips') or tower_priority:
            start = dot
            while start > span[0] and masked[start - 1].isspace():
                start -= 1
            return start, end, name
    return None


ENTRY_TO_DEFINITION = re.compile(r'incompatible types: (?:MachineEntry<MultiblockMachineDefinition> cannot be '
                                 r'converted to (?:Multiblock)?MachineDefinition|GTRecipeTypeEntry cannot be '
                                 r'converted to GTRecipeType)')


def fix(text, offset, message):
    if ENTRY_TO_DEFINITION.search(message):
        m = re.compile(r'[\w.]+').match(text, offset)
        if m:
            return m.end(), m.end(), '.get()'
    return pr.fix(text, offset, message)


def compile_and_remove(ported):
    by_path = {p.path.resolve(): p for p in ported}
    for round_number in range(1, 200):
        errors = pr.compile_errors(ported)
        print(f'round {round_number}: {len(errors)} errors', flush=True)
        if not errors:
            return
        edits = collections.defaultdict(dict)  # path -> {(start, end): (replacement, reason, kind, description)}
        for path, line, column, message in errors:
            if path not in by_path:
                raise RuntimeError(f'Error outside the ported files: {path}:{line}: {message}')
            p = by_path[path]
            source = Source(p.text)
            line_starts = [0] + [m.end() for m in re.finditer('\n', p.text)]
            offset = line_starts[line - 1] + column
            if (edit := fix(p.text, offset, message)) and edit[2] != p.text[edit[0]:edit[1]]:
                edits[path][(edit[0], edit[1])] = (edit[2], None, None, None)
                continue
            span, is_field = member_span(source, offset)
            if span is None:
                raise RuntimeError(f'No statement at {path}:{line}: {message}')
            why = pr.reason(message)
            if p.source in port_tooltips.SOURCES:
                start, end = source.innermost(offset)
                edits[path][(start, end)] = ('', why, 'tip', describe(p.text[start:end]))
                continue
            if is_field and (call := droppable_call(source, span, offset)):
                s, e, name = call
                edits[path][(s, e)] = ('', why, 'call', f'{describe(p.text[span[0]:span[1]])}: .{name}(...)')
                continue
            if is_field:
                edits[path][span] = ('', why, 'machine', describe(p.text[span[0]:span[1]]))
                continue
            # A method or initializer: in a helper's returned builder, the call that only adds to the machine; else the
            # innermost statement, as for recipes
            chain = source.chain(offset)
            inner = chain[-1][0]
            if re.match(r'\s*return\b', source.masked[inner[0]:inner[1]]) and \
                    (call := droppable_call(source, inner, offset)):
                s, e, name = call
                edits[path][(s, e)] = ('', why, 'call', f'{describe(p.text[span[0]:span[1]])}: .{name}(...)')
                continue
            edits[path][inner] = ('', why, 'other', describe(p.text[inner[0]:inner[1]]))
        for path, found in edits.items():
            p = by_path[path]
            spans = pr.outer_ranges(list(found))
            for s, e in sorted(spans, reverse=True):
                replacement, why, kind, description = found[(s, e)]
                if why is None:
                    p.text = p.text[:s] + replacement + p.text[e:]
                else:
                    p.cut(s, e, why, kind, description)
    raise RuntimeError('Too many rounds')


def prune_tooltips(tooltips, ported):
    """Keeps the tooltips that a ported definition or one of the core's own classes uses."""
    generated = {p.path for p in [*tooltips, *ported]}
    own = [text for path in CORE_JAVA.rglob('*.java') if path not in generated
           and 'data.translation.' in (text := path.read_text(encoding='utf-8'))]
    references = '\n'.join([p.text for p in ported] + own)
    texts = port_tooltips.prune({pathlib.PurePosixPath(p.source).stem: p.text for p in tooltips}, references)
    for p in tooltips:
        p.text = texts[pathlib.PurePosixPath(p.source).stem]


def finish(p):
    # Conditions whose statements were all left out
    p.text = re.sub(r'\n[ \t]*if \([^{};]*\) \{\s*\}[ \t]*(?=\n)', '', p.text)
    # The rest of the lines whose only call was left out
    p.text = re.sub(r'\n[ \t]+(?=\n)', '', p.text)
    p.text = re.sub(r'\n{3,}', '\n\n', p.text)
    counts = collections.Counter(kind for _, _, kind in p.removed)
    if p.source in port_tooltips.SOURCES:
        p.text = port_tooltips.HEADER.format(revision=pr.REVISION, source=p.source,
                                             namespace=port_tooltips.NAMESPACE) + p.text
        write_changed(p.path, p.text)
        return
    header = HEADER.format(revision=pr.REVISION, source=p.source)
    if p.removed:
        names = {'machine': 'machine', 'call': 'builder call', 'other': 'other statement'}
        parts = [f'{counts[k]} {names[k]}{"s" if counts[k] != 1 else ""}' for k in names if counts[k]]
        what = parts[0] if len(parts) == 1 else ', '.join(parts[:-1]) + ' and ' + parts[-1]
        lines = textwrap.wrap(LEFT_OUT.format(what=what).strip()[3:], 117, break_on_hyphens=False)
        header += '// ' + lines[0] + '\n' + ''.join(f'//   {line}\n' for line in lines[1:])
    p.text = header + p.text
    write_changed(p.path, p.text)


def report(ported):
    lines = ['# GTOCore machines left out', '',
             'Generated by `scripts/core-port/port_machines.py`. Its ported machine definitions leave out the '
             'machines and builder calls below, until what they use is ported. Rerunning the script after a port '
             'brings back what now compiles.', '']
    for kind, title in [('machine', 'Machines'), ('call', 'Builder calls'), ('tip', 'Tooltip lines'),
                        ('other', 'Other statements')]:
        items = [(p.source, why, d) for p in ported for why, d, k in p.removed if k == kind]
        lines += [f'## {title} ({len(items)})', '']
        by_reason = collections.defaultdict(list)
        for source, why, d in items:
            by_reason[why].append((source, d))
        for why, entries in sorted(by_reason.items(), key=lambda kv: (-len(kv[1]), kv[0])):
            files = collections.defaultdict(list)
            for source, d in entries:
                files[source].append(d)
            lines.append(f'- {why} ({len(entries)}): ' + '; '.join(
                f'`{s}`: ' + ', '.join(f'`{d}`' for d in ds) for s, ds in sorted(files.items())))
        lines.append('')
    write_changed(REPORT, '\n'.join(lines))


def main():
    global MACHINE_FIELDS, WORDING
    changes = translations.tooltip_changes(translations.load()[1])
    WORDING = port_tooltips.Wording(CORE.parent / 'localization' / port_tooltips.NAMESPACE, changes)
    port_platforms.generate(pr.GTO_ROOT, CORE)
    for name in ('main', 'module'):
        relative = pathlib.Path('pattern/bio_oscillation_generator') / (name + '.mbs')
        target = CORE / 'src/main/resources/gtoceum_core' / relative
        raw = (pr.GTO_ROOT / 'src/main/resources' / relative).read_bytes()
        if not target.exists() or target.read_bytes() != raw:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(raw)
    MACHINE_FIELDS = gto_machine_fields() | gt_machine_fields()
    pr.CLASSPATH = pr.classpath()
    pr.GTOLIB.update(STAND_INS)
    index = pr.class_index(pr.CLASSPATH)
    for source in SOURCES + port_tooltips.SOURCES:
        fqn = target_class(source)
        index[fqn.rsplit('.', 1)[1]].add(fqn)
    known = {fqn for names in index.values() for fqn in names}
    ported = [Ported(source, port(source, index, known)) for source in SOURCES]
    tooltips = [Ported(source, port_tooltip_class(source, index, known)) for source in port_tooltips.SOURCES]
    prune_tooltips(tooltips, ported)
    compile_and_remove(ported + tooltips)
    prune_tooltips(tooltips, ported)
    ported += tooltips
    used = set(re.findall(r'"(' + port_tooltips.NAMESPACE + r'\.[a-z0-9_.]+)"', '\n'.join(p.text for p in ported)))
    WORDING.write(used)
    for p in ported:
        p.path.parent.mkdir(parents=True, exist_ok=True)
        finish(p)
    report(ported)
    counts = collections.Counter(k for p in ported for _, _, k in p.removed)
    kept = sum(len(re.findall(r'MachineEntry<MultiblockMachineDefinition> \w+ =', p.text)) for p in ported)
    print(f'{len(ported)} files; {kept} multiblocks kept; left out: {dict(counts)}')


if __name__ == '__main__':
    main()
