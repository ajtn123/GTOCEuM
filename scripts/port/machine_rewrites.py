# SPDX-License-Identifier: MIT
"""Rewrites GTOCore's machine definitions for core, NeoForge and GregTech Modern 8. machines.py compiles the result.

`convert` leaves out the machines that core defines by hand, and points imports, renderers, structures and types to
their counterparts. The functions under `adapted` adapt single files in between, while they have GTOCore's names.
"""
import re
from functools import cache

from port import tooltips
from port.chemistry import bind_fluids, bind_hatches, bind_plants
from port.common import GREGTECH_JAVA, GTO_JAVA, Rewrites
from port.java import Source, add_import, argument, replace, sub
from port.javac import class_names

DEFINITIONS = GTO_JAVA / 'common/data'
BLOCKS = 'net.minecraft.world.level.block.Blocks'

# Definitions ---------------------------------------------------------------------------------------------------------

FIELD = re.compile(r'\s*(?:@\w+(?:\([^)]*\))?\s*)*(?:(?:public|private|protected|static|final)\s+)*'
                   r'[\w.<>\[\], ?]+\s+(\w+)\s*(=|;)')


def member(source, position):
    """The span of the class member that holds the position, and whether it is a field with a value."""
    chain = source.chain(position)
    if not chain:
        return None, False
    span = chain[1][0] if len(chain) > 1 else chain[0][0]
    field = FIELD.match(source.masked, *span)
    return span, bool(field) and field[2] == '=' and '(' not in source.masked[span[0]:field.end(1)]


def without(text, fields):
    source, spans = Source(text), []
    for field in fields:
        match = re.search(rf'\b{field}\s*=', source.masked)
        span, is_field = member(source, match.start()) if match else (None, False)
        if not is_field:
            raise ValueError(f'GTOCore no longer has the machine {field}')
        spans.append(span)
    for start, end in sorted(spans, reverse=True):
        text = text[:start].rstrip(' \t') + text[end:]
    return text


def definition(text, field, edit):
    """Applies edit to the definition of a field, up to its `.register()`."""
    start = text.index(f' {field} =')
    end = text.index('.register()', start)
    return text[:start] + edit(text[start:end]) + text[end:]


# Some machines have the voltage bonus to their temperature, but GTOCore's tooltips do not say so.
HEAT_TIP = ('.tips(Tips.bonus(Component.translatable("gtceu.machine.electric_blast_furnace.tooltip.2")))\n'
            '            ')


def in_definition(text, field, replacements):
    return definition(text, field, lambda body: replace(body, replacements))


def swap_call(text, name, new):
    """Replaces the first call to a builder method, with its arguments."""
    match = re.search(rf'\.{name}\(', text)
    if not match:
        raise ValueError(f'GTOCore changed this definition: expected .{name}(')
    end = match.end() + len(argument(text[match.start():], match[0])) + 1
    return text[:match.start()] + new + text[end:]


def modifiers(text, **fields):
    """Gives machines the bonuses of ProductionModifiers in place of their recipe modifiers. A bonus applies before
    GregTech Modern's normal overclock, or replaces it when the machine has an algorithm of its own."""
    for field, modifier in fields.items():
        text = definition(text, field, lambda body: swap_call(body, 'recipeModifiers?', modifier))
    return add_import(text, 'dev.gtoceum.core.api.machine.multiblock.ProductionModifiers')


def recovery(text, field, items):
    text = definition(text, field, lambda body: swap_call(body, 'recoveryStacks', f'.recoveryStacks({items})'))
    return add_import(text, 'dev.gtoceum.core.api.machine.multiblock.MufflerRecovery')


def optional_blocks(text, fallback, *names):
    """Structure blocks of mods that core also runs without."""
    return replace(text, {f'RegistriesUtils.getBlock("{name}")':
                          f'RegistriesUtils.optionalBlock("{name}", {BLOCKS}.{fallback})' for name in names})


# Which machines ------------------------------------------------------------------------------------------------------

# Machines that core defines by hand: in ArcadeMachines, in api/space, and TRAVEL_ANCHOR with the travel items.
# They go before the imports are resolved, so that a new helper cannot register a second one.
HAND_WRITTEN = {
    'GTOMachines.java': ['VILLAGE_TRADING_STATION', 'CREATIVE_HEAT_SOURCE', 'TRAVEL_ANCHOR'],
    'machines/ExResearchMachines.java': ['NICH_COMPUTING_COMPONENTS', 'NICH_COOLING_COMPONENTS',
                                         'GWCA_COMPUTING_COMPONENTS', 'GWCA_COOLING_COMPONENTS'],
    'machines/GeneratorMultiblock.java': [
        'DYSON_SPHERE_LAUNCH_SILO', 'DYSON_SPHERE_RECEIVING_STATION',
        *(f'PHOTOVOLTAIC_{kind}_{tier}' for kind in ('POWER_STATION', 'SAIL_CONTROLLER')
          for tier in ('ENERGETIC', 'PULSATING', 'VIBRANT'))],
    'machines/MultiBlockB.java': ['ROAD_OF_HEAVEN'],
    'machines/MultiBlockC.java': ['PLANET_CORE_DRILLING'],
    'machines/MultiBlockD.java': ['SPACE_ELEVATOR', 'ASSEMBLER_MODULE', 'RESOURCE_COLLECTION_MODULE',
                                  'SPACE_PROBE_SURFACE_RECEPTION', 'ENGINEERED_DATA_MODULE'],
    'machines/MultiBlockG.java': ['SATELLITE_CONTROL_CENTER'],
    'machines/MultiBlockH.java': ['MEGA_RESOURCE_MINING', 'MEGA_ASSEMBLER', 'MEGA_ASSEMBLY_LINE'],
    'machines/SpaceMultiblock.java': [
        'LARGE_EXPANDABLE_SPACE_STATION_CORE_MODULE', 'SPACE_STATION_TRANSPARENT_DOCKING_MODULE',
        'SPACE_STATION_OBSERVATION_DECK_MODULE', 'SPACE_STATION_ENERGY_CONVERSION_MODULE', 'SPACE_STATION',
        'SPACE_STATION_EXTENSION_MODULE', 'SPACE_STATION_DOCKING_MODULE',
        'SPACE_STATION_ENVIRONMENTAL_MAINTENANCE_MODULE', 'SPACE_ELEVATOR_CONNECTOR_MODULE',
        'PLANETARY_GAS_COLLECTOR', 'ORBITAL_SMELTING_FACILITY', 'ORBITAL_FINE_MATERIALS_FACTORY',
        'ORBITAL_NANOPRECISION_PROCESSING_CHAMBER', 'SPACE_DRONE_DOCK', 'SPACE_BIO_RESEARCH_MODULE',
        'SPACE_3D_PRINTER'],
}
# Machines that the pack does without
RETIRED = {
    # Water comes through ordinary fluid input hatches.
    'GTOMachines.java': ['INFINITE_WATER_HATCH'],
    # They lead to GTOCore's void and flat worlds, which the pack leaves out, to the Nether and to its Ancient World.
    # GTOCore stops Nether portals. The pack does not, and has an issued cell for the Pelara Mirror.
    'machines/MultiBlockG.java': ['VOID_TRANSPORTER', 'NETHER_REACTOR_CORE', 'ANCIENT_REACTOR_CORE'],
}
# The only machines ported from these files
KEPT = {
    # The first mana machines. MagicMultiblocks and MagicPorts have most others.
    'machines/ManaMachine.java': {'MANA_HULL', 'MANA_INPUT_HATCH', 'MANA_OUTPUT_HATCH', 'MANA_GENERATOR',
                                  'PRIMITIVE_MAGIC_ENERGY'},
    # The machines whose recipe types GregTech Modern 8 has no large machine for. Its Large Material Press covers the
    # Large Bender and the Large Forming Press, and its own controllers replace the mega variants.
    'machines/GCYMMachines.java': {'LARGE_ROCK_CRUSHER', 'LARGE_ROLLING', 'LARGE_ARC_GENERATOR', 'LARGE_LAMINATOR',
                                   'LARGE_LASER_WELDER'},
}


def select(source, text):
    if kept := KEPT.get(source):
        fields = set(re.findall(r'\b(?:Multiblock)?MachineDefinition(?:\[\])?\s+([A-Z][A-Z0-9_]*)\s*=',
                                Source(text).masked))
        if missing := kept - fields:
            raise ValueError(f'GTOCore no longer has these machines: {missing}')
        text = without(text, fields - kept)
    return without(text, [*RETIRED.get(source, ()), *HAND_WRITTEN.get(source, ())])


@cache
def machine_fields():
    """The names of GTOCore's and GregTech Modern 8's machine fields, which structures name without a class."""
    data = GREGTECH_JAVA / 'common/data'
    texts = {r'(?:Multiblock)?MachineDefinition(?:\[\])?': DEFINITIONS.rglob('*.java'),
             r'MachineEntry<(?:Multiblock)?MachineDefinition>(?:\[\])?':
                 [data / 'GTMachines.java', *(data / 'machines').glob('*.java')]}
    return {name for kind, paths in texts.items() for path in paths
            for name in re.findall(rf'\b{kind}\s+([A-Z][A-Z0-9_]*)\s*[=;]', path.read_text())}


# Imports and structures ----------------------------------------------------------------------------------------------

# The structure API of GTOCore's GregTech fork, and what core has in api/pattern for it
STRUCTURE_API = {
    'StructureDefinition': 'Structure', 'composition.StructureParameterKey': 'ParamKey',
    'composition.StructureSlot': 'Slot', 'constraint.StructureConstraints': 'Symbols',
    'shape.StructurePortKey': 'PortKey', 'shape.StructureShape': 'Piece'}
WILDCARDS = {
    'com.gtolib.api.machine.multiblock': 'dev.gtoceum.core.api.machine.multiblock',
    'com.gregtechceu.gtceu.api.machine.multiblockpro': 'dev.gtoceum.core.api.pattern',
    'com.gregtechceu.gtceu.client.renderer.machine': 'dev.gtoceum.core.api.registry.model'}


def structure_api(text):
    """Core's names for the structure API, except in imports, which port_imports resolves."""
    for path, name in STRUCTURE_API.items():
        text = re.sub(rf'(?<![\w.]){path.rpartition(".")[2]}\b', name, text)
    return text.replace('.constraints(', '.symbols(')


def imports(text, classes):
    text = replace(text, {'package com.gtocore.': 'package dev.gtoceum.core.'})
    for package, target in WILDCARDS.items():
        text = text.replace(f'import {package}.*;', f'import {target}.*;')
    # GregTech Modern 8 declares this tag of GTOCore's with the same ID.
    if 'Tags.LENSES' in text:
        text = add_import(re.sub(r'\bTags\.LENSES\b', 'CustomTags.LENSES', text),
                          'com.gregtechceu.gtceu.data.recipe.CustomTags')
    text = classes.port_imports(text)
    # GTOCore's GregTech fork has this predicate in its Predicates.
    predicates = 'dev.gtoceum.core.api.pattern.GTOPredicates'
    if re.search(r'(?<![\w.])blockDirection\(', text) and f'import static {predicates}.*;' not in text:
        text = add_import(text, f'{predicates}.blockDirection', static=True)
    return text


# Renderers -----------------------------------------------------------------------------------------------------------

RENDERERS = {
    r'FluidRenderer\.create\(([^;]*?)\)\)\s*\.hasTESR\(true\)': r'.workableCasingRenderer(\1).recipeFluid()',
    # The algae farm's fluids are blocks of its structure.
    r'MultiFluidRenderer\.create\(([^;]*?\))\)\)': r'.workableCasingRenderer(\1)',
    r'\(\) -> new AssemblyLineRenderer\(([^;]*?\))\)\)\s*\.hasTESR\(true\)':
        r'.workableCasingRenderer(\1).assemblyLineBeams()',
    r'\(\) -> new FusionReactorRenderer\(FusionCasings\.getCasingType\(tier\)\.getTexture\(\),\s*([^;]*?\))\)\)'
    r'\s*\.hasTESR\(true\)':
        r'.fusionRing().workableCasingRenderer(GTOCore.id("block/casings/fusion/" + '
        r'(tier == GTValues.UHV ? "fusion_casing_mk4" : "fusion_casing_mk5")), \1)',
    r'\(\) -> new AdvancedFusionReactorRenderer\(FusionCasings\.getCasingType\(LuV\)\.getTexture\(\), '
    r'([^\n]*?\))\)\)': r'.workableCasingRenderer(GTCEu.id("block/casings/fusion/fusion_casing"), \1).effect("fusion")',
    r'\(\) -> new ArrayMachineRenderer\(([^\n]+)\)\)': r'.workableCasingRenderer(\1)',
}
# GTOCore's renderers that draw an effect: the casing they draw the controller with, and the effect's name in
# client.effect.EffectKind. Core has no art for two of their overlays, so all use the fusion reactor's.
EFFECTS = {
    'GodforgeRenderer':
        ('GTOCore.id("block/transcendentally_amplified_magnetic_confinement_casing")', 'god_forge'),
    'EyeOfHarmonyRenderer': ('GTCEu.id("block/casings/hpca/high_power_casing")', 'eye_of_harmony'),
    'AdvancedHyperRenderer': ('GTOCore.id("block/casings/enhance_hyper_mechanical_casing")', 'blue_star'),
    'DimensionalFocusEngravingArrayRenderer':
        ('GTCEu.id("block/casings/gcym/laser_safe_engraving_casing")', 'engraving'),
    'DimensionallyTranscendentRenderer':
        ('GTOCore.id("block/casings/dimensionally_transcendent_casing")', 'plasma_column'),
    'StellarForgeRenderer': ('GTCEu.id("block/casings/gcym/atomic_casing")', 'vortex'),
    'SolarStormAggregationReactorRenderer':
        ('GTOCore.id("block/casings/singularity_reinforced_stellar_shielding_casing")', 'solar_storm'),
    'KerrNewmanHomogenizerRenderer': ('GTOCore.id("block/casings/dimension_injection_casing")', 'black_hole'),
}


def renderers(text):
    for pattern, new in RENDERERS.items():
        text = re.sub(rf'\.renderer\({pattern}', new, text)
    for name, (casing, effect) in EFFECTS.items():
        text = text.replace(f'.renderer({name}::new)', f'.workableCasingRenderer({casing}, '
                            f'GTCEu.id("block/multiblock/fusion_reactor")).effect("{effect}")')
    return text


# Single files --------------------------------------------------------------------------------------------------------

adapted = Rewrites()


def modules(text, symbol, protocol, *machines):
    """Core has no ports in structures. A module takes the place of air at the symbol of its port."""
    text = replace(text, {f".port('{symbol}', GTOMachineProtocols.MODULE_PORT)": ''})
    slot = rf'GTOMachineProtocols\.MODULE_PORT, Slot\.machines\(GTOMachineProtocols\.{protocol}\)'
    names = ', '.join(f'{machine}.get()' for machine in machines)
    return sub(rf'\)\n +\.atPort\({slot}\)',
               f"\n                            .where('{symbol}', air().or(machines({names}))))", text, count=1)


@adapted('machines/ManaMachine.java')
def mana_machine(text):
    # The section on stations has a helper and comments for machines that are not ported.
    station = re.search(r'    /{10,}\n    // \*+ 魔法站点单方块', text)
    if not station:
        raise ValueError('Review the changed mana station section')
    text = replace(text[:station.start()].rstrip() + '\n}\n', {
        '        ManaMultiBlock.init();\n': '', 'registerTieredManaMachines(': 'registerTieredMachines(',
        'MANACN[tier]': 'GTOValues.VLVHCN[tier]', 'MANAN[tier]': 'VN[tier]',
        'new ManaHatchPartMachine(holder, tier, IO.IN, 1)': 'new ManaHatchPartMachine(holder, tier, IO.IN, false)',
        'new ManaHatchPartMachine(holder, tier, IO.OUT, 1)': 'new ManaHatchPartMachine(holder, tier, IO.OUT, false)',
        'MagicEnergyMachine::new': '(info, tier) -> new ManaEnergyConverter(info, tier, false)',
        'ManaGeneratorMachine::new': '(info, tier) -> new ManaEnergyConverter(info, tier, true)',
        '.renderer(() -> new OverlayManaTieredMachineRenderer(tier, GTCEu.id("block/machine/part/hull")))':
            '.overlayTieredHullRenderer("hull")',
        '.tips(Tips.lore(Component.translatable("gtceu.machine.hull.tooltip")))':
            '.tooltips(Component.translatable("gtceu.machine.hull.tooltip"))'})
    text = sub(r'(?m)^import static \S+\.GTOValues\.MANA(?:CN|N);\n', '', text)
    # Core's machines have no conversion rates or overflow explosions, so they have tooltips of their own.
    for field, overlay in {'MANA_INPUT_HATCH': 'input_64a', 'MANA_OUTPUT_HATCH': 'output_64a',
                           'MANA_GENERATOR': 'output_64a', 'PRIMITIVE_MAGIC_ENERGY': 'input_64a'}.items():
        call = r'(?s)\n +\.(?:tips?|renderer|workableManaTieredHullRenderer)\(.*?(?=\n +\.|$)'
        text = definition(text, field, lambda body: '\n                    '.join([
            sub(call, '', body.rstrip()).rstrip(), f'.overlayTieredHullRenderer("energy_hatch.{overlay}")',
            f'.tooltips(Component.translatable("gtoceum_core.magic.{field.lower()}"))', '']))
    for name in ('ManaEnergyConverter', 'ManaHatchPartMachine'):
        text = add_import(text, f'dev.gtoceum.core.common.machine.mana.{name}')
    return text


@adapted('machines/GCYMMachines.java')
def large_machines(text):
    """The machines get the overclock of GregTech Modern 8's own large machines."""
    # A list of all the large machines for GTOCore's menus
    text = sub(r'(?s)\n    private static final \S+ CATALOG_MACHINES.*?\n    \}\n', '\n', text, count=1)
    text = replace(text, {'class GCYMMachines': 'class LargeMachines',
                          '.recipeModifier(GTORecipeModifiers.UPGRADE_GCYM_OVERCLOCKING)':
                              '.parallelizableOverclock()'})
    text = sub(r'\.recipeTypes\((GTORecipeTypes\.ROLLING_RECIPES)\)\s*\.recipeTypes\(', r'.recipeTypes(\1, ', text)
    return add_import(text, 'dev.gtoceum.core.api.machine.multiblock.GCYMMultiblockMachine')


def chamber_plant(text):
    text = add_import(text, 'dev.gtoceum.core.common.chemistry.ChemicalPlantMachine')
    return in_definition(text, 'CHEMICAL_PLANT', {
        'CoilMultiblockMachine.createCoilMachine(false, false)': 'ChemicalPlantMachine::new',
        '.parallelizableTooltips()': '.parallelizableTooltips()\n            '
                                     '.tips(Component.translatable("gtoceum_core.chamber.install"))'})


def chamber_complex(text):
    """Keep both recipe types, laser ports and coil scaling on the expandable controller."""
    return in_definition(text, 'CHEMICAL_COMPLEX', {
        'CoilCrossRecipeMultiblockMachine::createCoilParallel': 'ChemicalPlantMachine::complex',
        '.multipleRecipesTooltips()': '.tips(Component.translatable("gtoceum_core.chamber.expand"))'})


def vacuum_dryer(text):
    """Move both coil limits to the fitted dryer without losing the original overclock or muffler."""
    def bind(body):
        factory = re.search(r'CoilCustomParallelMultiblockMachine\.createParallelCoil\(m -> \{.*?'
                            r'\}, false, false\)', body, re.S)
        if not factory or 'DEHYDRATOR_RECIPES' not in factory[0] or '900.0D' not in factory[0]:
            raise ValueError('Review vacuum drying coil limits')
        body = body.replace(factory[0], 'VacuumDryerMachine::new')
        return replace(body, {'.specialParallelizableTooltips()':
                              '.tips(Component.translatable("gtoceum_core.dryer.install"))'})

    text = add_import(text, 'dev.gtoceum.core.common.chemistry.VacuumDryerMachine')
    return definition(text, 'VACUUM_DRYING_FURNACE', bind)


@adapted('machines/MultiBlockA.java')
def multiblock_a(text):
    text = vacuum_dryer(chamber_complex(chamber_plant(text)))
    text = in_definition(text, 'RARE_EARTH_CENTRIFUGAL', {
        'ElectricMultiblockMachine::new': 'RareEarthCentrifugeMachine::new',
        '.parallelizableTooltips()': '.parallelizableTooltips()\n'
                                   '            .tips(Component.translatable("gtoceum_core.cascade.banks"))'})
    text = add_import(text, 'dev.gtoceum.core.common.chemistry.RareEarthCentrifugeMachine')
    text = modifiers(
        text, CHEMICAL_PLANT='.recipeModifier(ProductionModifiers.coilDiscount(0.25))',
        PLASMA_CONDENSER='.recipeModifier(ProductionModifiers.PLASMA).perfectOverclock()',
        ENGRAVING_LASER_PLANT='.recipeModifier(ProductionModifiers.LASER).perfectOverclock()',
        VACUUM_DRYING_FURNACE='.overclock(ProductionModifiers.DRYER)')
    text = recovery(text, 'VACUUM_DRYING_FURNACE', 'MufflerRecovery::drying')

    def recycler(body):
        # CustomRecipeLogic already discards a cached roll after one cycle.
        body = sub(r'CustomParallelMultiblockMachine\.createParallel\(m -> [^\n]+',
                   'dev.gtoceum.core.common.machine.multiblock.electric.RecyclerMachine::new)', body, count=1)
        return sub(r'(?s)\n +\.onWorking\(m -> \{.*?\n +\}\)', '', body, count=1)

    text = definition(text, 'RECYCLER', recycler)
    text = in_definition(text, 'STELLAR_FORGE', {
        '.allRotation()': '.allRotation()\n            '
                          '.tips(Component.translatable("gtoceum_core.machine.stellar_forge.tooltip"))'})
    # MineController schedules physical work at linked sites. Neither controller runs a recipe map.
    text = add_import(text, 'dev.gtoceum.core.api.mining.MineController')
    for field, factory in [('VOID_MINER', 'outpost'), ('LARGE_VOID_MINER', 'regional')]:
        text = definition(text, field, lambda body: sub(
            r'(?s)(?:VoidMinerMachine|ElectricMultiblockMachine)::new\)\n +\.nonYAxisRotation\(\).*?(?=\n +\.block\()',
            f'MineController::{factory})\n            .nonYAxisRotation()\n'
            '            .recipeTypes(GTORecipeTypes.DUMMY_RECIPES)\n            .noRecipeModifier()', body, 1))
    fluids = '.or(abilities(IMPORT_FLUIDS).setExactLimit(1))'
    items = '.or(abilities(IMPORT_ITEMS).setExactLimit(1))'
    text = in_definition(text, 'VOID_MINER', {fluids: f'{fluids}\n                                    {items}'})
    text = in_definition(text, 'LARGE_VOID_MINER', {
        '.or(autoAbilities(definition.getRecipeTypes()))': '\n                                    '.join([
            '.or(abilities(INPUT_ENERGY).setMaxGlobalLimited(2).setMinGlobalLimited(1))',
            fluids, items, '.or(abilities(EXPORT_ITEMS).setMinGlobalLimited(1))'])})
    return replace(text, {
        '.renderer(DigitalMinerRenderer::new)':
            '.workableCasingRenderer(GTCEu.id("block/casings/solid/machine_casing_solid_steel"), '
            'GTCEu.id("block/machines/miner")).effect("mining_area")',
        'abilities(GTOPartAbility.ITEMS_INPUT_BUS)': 'abilities(IMPORT_ITEMS)',
        'RegistriesUtils.getBlock("ad_astra:steel_block")':
            'ChemicalHelper.getBlock(TagPrefix.block, GTMaterials.Steel)',
        'TierCasingCrossRecipeMultiblockMachine.createParallel(MachineUtils::getHatchParallel,':
            'TierCasingCrossRecipeMultiblockMachine.createParallel(m -> m.getHatchParallel(),'})


@adapted('machines/MultiBlockB.java')
def multiblock_b(text):
    text = add_import(text, 'dev.gtoceum.core.common.chemistry.FuelRefineryMachine')
    text = in_definition(text, 'FUEL_REFINING_COMPLEX', {
        'CoilCrossRecipeMultiblockMachine.createCheckedTemperatureParallel(true)': 'FuelRefineryMachine::new',
        '.coilParallelTooltips()': '.tips(Component.translatable("gtoceum_core.refinery.install"))'})
    return definition(text, 'WATER_PURIFICATION_PLANT', lambda body: sub(
        r'(\.workableCasingRenderer\([^\n]*\))\n', r'\1.effect("link_range")\n', body, count=1))


@adapted('machines/MultiBlockC.java')
def multiblock_c(text):
    text = modifiers(
        text, PHYSICAL_VAPOR_DEPOSITION='.parallelizableOverclock()'
                                        '.recipeModifier(ProductionModifiers.PHYSICAL_DEPOSITION)',
        CHEMICAL_VAPOR_DEPOSITION='.parallelizableOverclock()'
                                  '.recipeModifier(ProductionModifiers.CHEMICAL_DEPOSITION)')

    def driller(body):
        casing = ".wherePart('C', blocks(GTOBlocks.HYPER_MECHANICAL_CASING.get())"
        fluids = 'abilities(IMPORT_FLUIDS).setMaxGlobalLimited(2)'
        return replace(body, {casing: f'{casing}\n                                    '
                                      '.or(abilities(IMPORT_ITEMS).setExactLimit(1))',
                              fluids: f'{fluids}.setPreviewCount(1)'})

    text = definition(text, 'ADVANCED_INFINITE_DRILLER', driller)
    text = sub(r"(?s)\.where\('G', abilities\(EXPORT_FLUIDS\)\.or\(blocks\(CustomMachines\.ME_EXPORT_BUFFER.*?"
               r'LEGACY_FLUID_EXPORT_HATCH_ME\.get\(\)\)\)\)', ".wherePart('G', abilities(EXPORT_FLUIDS))", text)
    text = modules(text, 'N', 'NANITES_MODULE', 'ORE_EXTRACTION_MODULE', 'BIOENGINEERING_MODULE',
                   'POLYMER_TWISTING_MODULE', 'MAGICA_MODULE')
    # Core without Botania and Extra Botany still loads the module, with barriers for their blocks.
    text = definition(text, 'MAGICA_MODULE', lambda body: sub(
        r'RegistriesUtils\.getBlock\(("[^"]+")\)', rf'RegistriesUtils.optionalBlock(\1, {BLOCKS}.BARRIER)', body))
    return replace(text, {
        'PrimitiveDistillationTowerMachine::new)': 'PrimitiveDistillationTowerMachine::new).distillationLayers()',
        '.setPreviewCount(1)), abilities(HEAT_CONDUCTION))': '.setPreviewCount(1)))'})


@adapted('machines/MultiBlockD.java')
def multiblock_d(text):
    text = recovery(text, 'ISA_MILL', 'MufflerRecovery::first')
    text = in_definition(text, 'BLAZE_BLAST_FURNACE', {'.recipeTypes(': HEAT_TIP + '.recipeTypes('})
    # GTOCore's plant forms with a cleaning hatch and then ignores it. Here it does not form, so the player sees why.
    text = in_definition(text, 'PROCESSING_PLANT', {
        'abilities(MAINTENANCE)': 'ProcessingPlantMachine.maintenance()'})
    text = recovery(text, 'COLD_ICE_FREEZER', '(m, r) -> ChemicalHelper.get(TagPrefix.dust, GTMaterials.Ice)')
    text = replace(optional_blocks(text, 'FARMLAND', 'farmersdelight:rich_soil'), {
        '.or(Predicates.abilities(': '.or(abilities(',
        'GTOPredicates.dtpfCoils()': 'heatingCoils().or(blocks(GTOBlocks.URUIUM_COIL_BLOCK.get()))',
        '.recipeTypes(GTORecipeTypes.DIMENSIONALLY_TRANSCENDENT_PLASMA_FORGE_RECIPES)\n            .recipeTypes(':
            '.recipeTypes(GTORecipeTypes.DIMENSIONALLY_TRANSCENDENT_PLASMA_FORGE_RECIPES, ',
        '.recipeModifiers(GTORecipeModifiers.POWER_AMPLIFIER, AdvancedAssemblyLineMachine::orderedParallel, '
        'RecipeModifier::laserLossOverclocking)': '.assemblyLine()',
        'AdvancedAssemblyLineMachine::new':
            'com.gregtechceu.gtceu.common.machine.multiblock.electric.AssemblyLineMachine::new',
        'abilities(GTOPartAbility.ITEMS_INPUT_BUS)': 'abilities(IMPORT_ITEMS)',
        'abilities(IMPORT_FLUIDS).excluding(DUAL_INPUT)': 'abilities(IMPORT_FLUIDS)',
        'abilities(EXPORT_ITEMS).addTooltips(Component.translatable("gtceu.multiblock.pattern.location_end"))':
            'abilities(EXPORT_ITEMS)',
        # The normal fusion ring uses the native controller, its own overclock and the two casing sets of the pack.
        'FusionCasings.getCasingState(LuV)': 'GTBlocks.FUSION_CASING.get()',
        'FusionCasings.getFrameState(LuV)': 'GTOPredicates.frame(GTMaterials.NaquadahAlloy)',
        'FusionCasings.getCompressedCoilState(LuV)': 'GTOBlocks.IMPROVED_SUPERCONDUCTOR_COIL.get()',
        'FusionCasings.getCasingState(tier)':
            '(tier == GTValues.UHV ? GTOBlocks.FUSION_CASING_MK4 : GTOBlocks.FUSION_CASING_MK5).get()',
        'FusionCasings.getCoilState(tier)':
            '(tier == GTValues.UHV ? GTOBlocks.ADVANCED_FUSION_COIL : GTOBlocks.FUSION_COIL_MK2).get()',
        'StructureCellPredicate casing =': 'var casing =',
        '.recipeModifiers(FusionReactorMachine::recipeModifier)': '.overclock(FusionReactorMachine::recipeModifier)',
        # The text names the exact capacity, not millions of EU.
        'calculateEnergyStorageFactor(LuV, 16) / 1000000L': 'calculateEnergyStorageFactor(LuV, 16)',
        '" -> "': '" → "',
        '"256x -> 384x"': '"256x → 384x"',
        'GTOPredicates.fissionComponent()': 'blocks(GTOBlocks.FISSION_FUEL_COMPONENT.get(), '
                                            'GTOBlocks.FISSION_COOLER_COMPONENT.get()).setPreviewCount(1)',
        '.or(Predicates.blocks(ManaMachine.MANA_AMPLIFIER_HATCH.get()).setMaxGlobalLimited(1)))': ')'})
    return add_import(text, 'dev.gtoceum.core.common.machine.multiblock.electric.processing.ProcessingPlantMachine')


@adapted('machines/MultiBlockF.java')
def multiblock_f(text):
    text = modifiers(text, SWARM_CORE='.recipeModifier(ProductionModifiers.SWARM).perfectOverclock()')
    return add_import(text, 'dev.gtoceum.core.common.machine.multiblock.electric.processing.'
                            'CompoundExtremeCoolingMachine')


@adapted('machines/MultiBlockG.java')
def multiblock_g(text):
    text = add_import(text, 'dev.gtoceum.core.common.chemistry.CrystallizationMachine')
    text = in_definition(text, 'CRYSTALLIZATION_CHAMBER', {
        'CoilMultiblockMachine.createCoilMachine(false, true)': 'CrystallizationMachine::new',
        '.overclock()': '.tips(Component.translatable("gtoceum_core.crystal.install"))\n            .overclock()'})
    text = modifiers(text, POLYMERIZATION_REACTOR='.recipeModifier(ProductionModifiers.coilDiscount(0.5))')
    text = optional_blocks(text, 'FARMLAND', 'farmersdelight:rich_soil')
    text = optional_blocks(text, 'BARRIER', 'ars_nouveau:smooth_sourcestone', 'botania:mana_glass')
    # GregTech 8's ME fluid hatches have no 1x, 4x or 9x ability. GTO's older variants are not in it.
    hatches = (r'\s*\.or\(blocks\(FLUID_IMPORT_HATCH_ME\.get\(\), STOCKING_IMPORT_HATCH_ME\.get\(\),\s*'
               r'LEGACY_FLUID_IMPORT_HATCH_ME\.get\(\), LEGACY_STOCKING_IMPORT_HATCH_ME\.get\(\)\)\)')
    text = definition(text, 'ALGAE_FARM', lambda body: sub(
        rf"(?s)\.wherePart\('G', ((?:(?!\.where).)*?){hatches}((?:(?!\.where).)*?)\)(\s*\.where\('H')",
        r".wherePart('G', GTOPredicates.orMEFluidInput(\1\2))\3", body, count=1))
    for suffix, hatch in {'': 'FACTORY', 'PULL_': 'PULL'}.items():
        field = f'MOLECULAR_ASSEMBLY_FACTORY_{suffix}PATTERN_HATCH'
        text = sub(rf'blocks\(GTAEMachines\.{field}\.get\(\),\s*GTAEMachines\.LEGACY_{field}\.get\(\)\)',
                   f'machines(dev.gtoceum.core.ae.CraftPatternHatch.{hatch}).setPreviewCount(1)', text)
    pattern = 'ME_CRAFT_PATTERN_PART_MACHINE.get()'
    energy = 'abilities(INPUT_ENERGY).setMaxGlobalLimited(2)'
    text = in_definition(text, 'SUPER_MOLECULAR_ASSEMBLER', {
        f'blocks(GTAEMachines.{pattern}, GTAEMachines.LEGACY_{pattern})':
            'machines(dev.gtoceum.core.ae.CraftPatternHatch.HATCH).setMinGlobalLimited(1, 1)',
        energy: energy.replace('.set', '.setMinGlobalLimited(1, 1).set')})
    # The machine interface forwards to the controller. Only the optional amplifier is absent.
    text = sub(r'(?m)^ +\.or\(blocks\(ManaMachine\.MANA_AMPLIFIER_HATCH[^\n]+\n', '', text)
    text = in_definition(text, 'WIRELESS_CHARGER', {
        '            .checkPriority(1000)\n': '',
        'WirelessChargerMachine::new)':
            'dev.gtoceum.core.common.machine.multiblock.electric.AreaChargerMachine::new).noRecipeModifier()',
        '.ruleTooltips(GTORules.WIRELESS_CHARGER_AMOUNT)':
            '.tips(Component.translatable("gtoceum_core.charger.tooltip"))',
        'abilities(INPUT_ENERGY)': 'abilities(INPUT_ENERGY).setMinGlobalLimited(1, 1)'})
    return replace(text, {
        # The block that made up most of the reactor core
        'blocks(ANCIENT_REACTOR_CORE.get())':
            'blocks(ChemicalHelper.getBlock(TagPrefix.block, GTOMaterials.PulsatingAlloy))',
        'VNF[tier] + " Processing Array"': 'VN[tier] + " Processing Array"',
        '.structure(MultiblockMEStorageMachine::structure)\n'
        '            .blockBuilder(b -> b.properties(p -> p.explosionResistance(100)))':
            '.structure(MultiblockMEStorageMachine::structure)',
        'blocks(GTOMachines.VAULT_HATCH.get())': 'machines(GTOMachines.VAULT_HATCH.get()).setExactLimit(1)',
        'abilities(GTOPartAbility.ITEMS_INPUT_BUS)': 'abilities(IMPORT_ITEMS).setMinGlobalLimited(1, 1)',
        '.blockBuilder(b -> b.properties(p -> p.explosionResistance(100)))':
            '.blockProp(p -> p.explosionResistance(100))',
        'AEKeyTypes.ITEMS': 'appeng.api.stacks.AEKeyType.items()',
        'AEKeyTypes.FLUIDS': 'appeng.api.stacks.AEKeyType.fluids()'})


@adapted('machines/MultiBlockH.java')
def multiblock_h(text):
    text = modifiers(text, THERMO_PRESS='.parallelizableOverclock().recipeModifier(ProductionModifiers.PRESS)')
    # Its tooltip promises this bonus, but its definition does not name it.
    text = in_definition(text, 'GIANT_SINTERING_ARRAY', {
        '.laserTooltips()': '.laserTooltips()\n            .recipeModifier(ProductionModifiers.SINTERING)'})
    # From 57600 K on, its own formula starts again at one parallel.
    text = in_definition(text, 'FIBER_EXTRUDER', {
        'm -> 1L << (long) (m.getTemperature() / 900.0D)': 'CoilMultiblockMachine::getCoilParallel',
        '.coilParallelTooltips()': HEAT_TIP + '.coilParallelTooltips()'})
    metals = {'gtceu:magnetic_neodymium_block': 'GTMaterials.NeodymiumMagnetic',
              'gtceu:magnetic_samarium_block': 'GTMaterials.SamariumMagnetic',
              'gtocore:energetic_netherite_block': 'GTOMaterials.EnergeticNetherite'}
    text = replace(text, {f'RegistriesUtils.getBlock("{block}")': 'com.gregtechceu.gtceu.api.data.chemical.'
                          f'ChemicalHelper.getBlock(com.gregtechceu.gtceu.api.data.tag.TagPrefix.block, {metal})'
                          for block, metal in metals.items()})
    return replace(text, {
        'NoRecipeLogicMultiblockMachine::new':
            'com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine::new',
        # The chamber distributes sources from a separate import bus to the processing hatches.
        '.or(blocks(GTOMachines.NEUTRON_IRRADIATION_HATCH.get()))':
            '.or(machines(GTOMachines.NEUTRON_IRRADIATION_HATCH.get()).setMinGlobalLimited(1))\n'
            '                                    .or(abilities(IMPORT_ITEMS).setMinGlobalLimited(1))'})


@adapted('machines/MultiBlockI.java')
def multiblock_i(text):
    # The mixer uses ordinary electric processing with a perfect overclock. Its machine only keeps the colored pools,
    # whose dyes the effect draws.
    text = in_definition(text, 'PIGMENT_MIXER', {
        'PigmentMixer::new': 'dev.gtoceum.core.common.machine.multiblock.electric.PigmentMixerMachine::new',
        '.recipeModifier(RecipeModifier.PERFECT_OVERCLOCKING)': '.perfectOverclock()'})
    text = definition(text, 'PIGMENT_MIXER', lambda body: sub(
        r'(\.workableCasingRenderer\([^;]*?\)\))\s*\.hasTESR\(true\)', r'\1.effect("pigments")', body, count=1))
    return replace(text, {
        # Standard item buses carry starter stock, lamps and output. ME buses work through the same abilities.
        'blocks(GTAEMachines.ALGAE_ACCESS_HATCH.get()).setExactLimit(1)':
            'abilities(IMPORT_ITEMS).setMinGlobalLimited(1)).or(abilities(EXPORT_ITEMS).setMinGlobalLimited(1)',
        'MultiBlockFileReader.piece(definition.getName())':
            'MultiBlockFileReader.piece(definition.getId().getPath())'})


@adapted('machines/GeneratorMultiblock.java')
def generators(text):
    # The tooltip names fluids, which are not registered yet when the machines are defined.
    text = sub(r'(?s)\.tips\(GTOMachineTooltips\.thermalReactorTooltips\(\s*"\w+",\s*(\w+),.*?"\)\)(?=\n)',
               r'.tooltipBuilder((stack, lines) -> lines.addAll(\1.tooltip()))', text)
    text = modules(text, '#', 'BIO_STIMULATOR', 'BIO_OSCILLATION_ELECTRIC_STIMULATOR')

    def previews(*abilities):
        return {f'abilities({ability})': f'abilities({ability}).setPreviewCount(1)' for ability in abilities}

    for reactor in ('HYPER_REACTOR', 'ADVANCED_HYPER_REACTOR'):
        text = in_definition(text, reactor, previews('IMPORT_FLUIDS', 'OUTPUT_LASER'))
    # Both controllers quote the entire EU/t and duration themselves, including the live rod and boost.
    text = in_definition(text, 'BIO_OSCILLATION_ELECTRIC_STIMULATOR', {
        'BioOscillationElectricStimulator::new)': 'BioOscillationElectricStimulator::new).noRecipeModifier()',
        '            .generator()\n': '', '            .mountedOn(GTOMachineProtocols.BIO_STIMULATOR)\n': '',
        **previews('INPUT_ENERGY')})
    text = in_definition(text, 'BIO_OSCILLATION_GENERATOR', {
        'BioOscillationGenerator::new)': 'BioOscillationGenerator::new).noRecipeModifier()',
        'blocks(GTOMachines.CONNECTING_ROD_HATCH.get()).setMaxGlobalLimited(1)':
            'machines(GTOMachines.CONNECTING_ROD_HATCH.get()).setExactLimit(1)',
        **previews('IMPORT_ITEMS', 'IMPORT_FLUIDS', 'EXPORT_FLUIDS', 'OUTPUT_ENERGY')})
    text = in_definition(text, 'GENERATOR_ARRAY', {
        '.append(", ")': '.append(Component.translatable("gtceu.universal.list_separator"))'})
    # The controller handles mode-dependent scaling through IOwnRecipeModifier.
    scaling = r'(?s) +\.recipeModifier\(\(m, u, r\) -> \{\s*if \(m instanceof FlowFuelCellGenerator .*?}\)\n'
    text = sub(scaling, '', text, count=1)
    return replace(text, {
        '.renderer(AnnihilateGeneratorRenderer::new)':
            '.workableCasingRenderer(GTCEu.id("block/casings/hpca/high_power_casing"), '
            'GTOCore.id("block/multiblock/general0")).effect("star")',
        '.recipeTypes(GTORecipeTypes.FUEL_CELL_ENERGY_ABSORPTION_RECIPES)\n            .recipeTypes(':
            '.recipeTypes(GTORecipeTypes.FUEL_CELL_ENERGY_ABSORPTION_RECIPES, '})


@adapted('machines/ExResearchMachines.java')
def research_machines(text):
    text = modifiers(text, INTELLIGENT_SCANNING_MANAGEMENT_PLATFORM='.recipeModifier(ProductionModifiers.SCANNING)')
    for name, kind, tier in [('nich_empty', 'empty', 'UV'), ('gwca_empty', 'empty', 'UEV'),
                             ('nich_bridge', 'bridge', 'UHV')]:
        text = sub(rf'(?s)registerHPCAPart\(\s*("{name}_component", "[^"]+")\s*,.*?\.register\(\)',
                   rf'machine(\1, dev.gtoceum.core.api.space.OrbitalComputing::{kind}).tier(GTValues.{tier})'
                   '.allRotation().abilities(PartAbility.HPCA_COMPONENT).notAllowSharedTooltips().register()', text)
    text = sub(r'new DataAccessHatchMachine\(holder, (UHV|UIV|OpV), false\)',
               r'new AdvancedDataAccessHatch(holder, \1)', text)
    items = 'abilities(IMPORT_ITEMS))\n                                    .or(blocks(STORAGE_DATA_HOLDER'
    energy = ('abilities(PartAbility.INPUT_ENERGY).setMaxGlobalLimited(2))\n'
              '                                    .or(abilities(IMPORT_ITEMS))')
    text = replace(text, {
        '            .checkPriority(10000)\n': '',
        # The controller validates the research holder's facing when it forms.
        'blockDirection(RESEARCH_HOLDER.get(), RelativeDirection.FRONT)': 'machines(RESEARCH_HOLDER)',
        'abilities(GTOPartAbility.COMPUTING_COMPONENT, HPCA_COMPONENT)': 'abilities(HPCA_COMPONENT)',
        'abilities(COMPUTATION_DATA_TRANSMISSION).setMaxGlobalLimited(1)':
            'abilities(COMPUTATION_DATA_TRANSMISSION).setExactLimit(1)',
        '.recipeTypes(SCANNER_RECIPES)': '.recipeTypes(GTRecipeTypes.SCANNER_RECIPES)',
        'setExactLimit(1)),\n                                    abilities(HEAT_CONDUCTION))': 'setExactLimit(1)))',
        'recordPosition(LOW_TEMP_INTERFACE': 'recordPosition(GTOPredicates.DataKeys.LOW_TEMP_INTERFACE',
        'recordPosition(HIGH_TEMP_INTERFACE': 'recordPosition(GTOPredicates.DataKeys.HIGH_TEMP_INTERFACE',
        # Modern already limits this plant to horizontal controller facings.
        '            .noTwist()\n': '',
        energy: energy.replace('.setMax', '.setMinGlobalLimited(1).setMax').replace('(2)', '(2, 1)'),
        items: items.replace('))', ').setMinGlobalLimited(1, 1))', 1),
        # The sampler has its own predicate. Advertising it as a dynamo consumes Modern's one output slot.
        '            .abilities(OUTPUT_ENERGY, OUTPUT_LASER)\n': ''})
    for name in ('electric.SupercomputingCenterMachine', 'part.research.AdvancedDataAccessHatch'):
        text = add_import(text, f'dev.gtoceum.core.common.machine.multiblock.{name}')
    return text


# One heat network handles the heaters, valves and coolants: kind, tier, recipe type and overlay
THERMAL = 'dev.gtoceum.core.common.machine.ThermalMachine'
THERMAL_MACHINES = {
    'HEATER': ('ULV', 'GTRecipeTypes.STEAM_BOILER_RECIPES', 'electric_furnace'),
    'ELECTRIC_HEATER': ('LV', 'GTRecipeTypes.DUMMY_RECIPES', 'electric_furnace'),
    'COOLER': ('ULV', 'GTORecipeTypes.F1A1B', 'fluid_solidifier'),
    'ADVANCED_COOLER': ('MV', 'GTORecipeTypes.F1A1B', 'fluid_solidifier'),
    'BOILER': ('ULV', 'GTORecipeTypes.F1A1B', 'fluid_heater'),
    'HEAT_VALVE': ('LV', 'GTRecipeTypes.DUMMY_RECIPES', 'pump'),
}
# In place of GTOCore's CreativeHeatProviderMachine
CREATIVE_HEAT_SOURCE = f'''\
    public static final MachineDefinition CREATIVE_HEAT_SOURCE = machine("creative_heat_source", "创造恒温热源", \
info -> new {THERMAL}(info, MAX, {THERMAL}.Kind.CREATIVE))
            .tier(MAX).allRotation().recipeType(GTRecipeTypes.DUMMY_RECIPES).noRecipeModifier()
            .ui((data, sync, settings, machine) -> (({THERMAL}) machine).creativePanel(data, sync, settings))
            .tooltipBuilder(GTMachines.CREATIVE_TOOLTIPS)
            .overlayTieredHullRenderer("radiation_hatch")
            .allowCoverOnFront(false)
            .register();

'''


@adapted('GTOMachines.java')
def single_machines(text):
    for field, (tier, recipes, overlay) in THERMAL_MACHINES.items():
        text = sub(rf'(?s)(MachineDefinition {field} = machine\("[^"]+", "[^"]+", ).*?(?=\.register\(\);)',
                   rf'''\1info -> new {THERMAL}(info, GTValues.{tier}, {THERMAL}.Kind.{field}))
            .tier(GTValues.{tier}).nonYAxisRotation().recipeType({recipes})
            .noRecipeModifier().workableTieredHullRenderer(GTCEu.id("block/machines/{overlay}"))
            ''', text)
    for part, terminal in {'Terminal': 'true', 'Link': 'false'}.items():
        text = replace(text, {f'MachineAccess{part}PartMachine::new': 'info -> new dev.gtoceum.core.api.machine.'
                                                                     f'multiblock.MachineAccessPort(info, {terminal})'})
    text = in_definition(text, 'DATA_EXPORT_MACHINE', {
        '.recipeType(GTRecipeTypes.DUMMY_RECIPES)': '.recipeType(DataExportMachine.RECIPES)'})
    # The texts have the colors. The fluids have no names yet when the machines are defined.
    text = sub(r'(HatchPartMachine\.CONVERSION_RATE, )'
               r'Component\.literal\(("[\d.]+")\)\.withStyle\(ChatFormatting\.\w+\)', r'\1\2', text)
    text = sub(r'(HatchPartMachine\.ACCEPTED_FLUID)\)'
               r'\.append\((GTOMaterials\.\w+\.getFluid\(1\))\.getDisplayName\(\)\)',
               r'\1, Tips.dynamic(() -> \2.getHoverName()))', text)
    text = replace(text, {
        '.workableTieredHullRenderer(GTMThings.id("block/machines/wireless_energy_monitor"))':
            '.overlayTieredHullRenderer("item_bus.export")',
        'CraftingStationMachine::new)': 'CraftingStationMachine::new).tier(ULV)',
        # A fraction, as a percentage such as 33.33% would be rounded
        'FormattingUtil.formatNumber2Places(100D / (tier - 6))': 'tier - 6',
        '.renderer(RedstoneTimerRenderer::new)': '.tier(LV)',
        'MeWirelessConnectMachine::new)':
            'MeWirelessConnectMachine::new).tier(EV).overlayTieredHullRenderer("item_bus.import")',
        '.renderer(MeWirelessConnectMachineRenderer::new)': '',
        '.workableManaTieredHullRenderer(2, GTCEu.id("block/multiblock/fusion_reactor"))':
            '.tier(MV).overlayTieredHullRenderer("item_bus.export")',
        '.editableUI(SimpleNoEnergyMachine.EDITABLE_UI_CREATOR.apply(GTCEu.id("ray_beam_polarizer"), '
        'GTORecipeTypes.BEAM_POLARIZE_RECIPES))': '.ui(GTSingleblockMachinePanels.GENERAL_MACHINE)',
        'ExhaustFanMachine::new)': 'ExhaustFanMachine::new).abilities(PartAbility.MUFFLER)',
        'h -> new ParallelHatchPartMachine(h, -1)': 'InfiniteParallelHatch::new',
        '.abilities(PartAbility.IMPORT_ITEMS, GTOPartAbility.ITEMS_INPUT_BUS)': '.abilities(PartAbility.IMPORT_ITEMS)',
        '.renderer(() -> new WindMillTurbineRenderer(tier))':
            '.overlayTieredHullRenderer("wind_mill_turbine").effect("wind_mill")',
        '.renderer(BallHatchRenderer::new)': '.effect("grind_balls")',
        '.modelRenderer(() -> GTCEu.id("block/machine/part/primitive_blast_furnace_hatch"))':
            '.abilities(com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.PRIMITIVE_BLAST_FURNACE_HATCH)\n'
            '            .workableCasingRenderer(GTCEu.id("block/casings/solid/machine_primitive_bricks"), '
            'GTOCore.id("block/machines/heater/basic"))',
        'WirelessEnergyInterfacePartMachine::new':
            'info -> new dev.gtoceum.core.common.wireless.energy.WirelessEnergyHatch('
            'info, GTValues.MAX, IO.OUT, 1048576)',
        'GTORecipeTypes.DIGITAL_MINER_RECIPE': 'GTRecipeTypes.DUMMY_RECIPES',
        '.renderer(() -> new OverlayTieredMachineRenderer(IV, GTCEu.id("block/machine/part/data_access_hatch")))':
            '.workableTieredHullRenderer(GTCEu.id("block/machine/part/data_access_hatch"))',
        '.noneRotation()\n                    .recipeModifier(BeamGeneratorMachine.BEAM_OVERCLOCK)':
            '.allRotation()\n                    .recipeModifier(BeamGeneratorMachine.BEAM_OVERCLOCK)',
        'PartAbility.UTILITY, HEAT_CONDUCTION': 'HEAT_CONDUCTION',
        # The two orbital utility ports are matched by machine definition in SpaceInfrastructure.
        'SpaceShieldHatch::new)': 'SpaceShieldHatch::new).tier(GTValues.UEV)',
        '            .abilities(PartAbility.UTILITY)\n': '',
        'HeatHatchPartMachine(h, 850, 1, 1)': 'HeatHatchPartMachine(h, 850)',
        'HeatHatchPartMachine(h, 3600, 2, 4, false)': 'HeatHatchPartMachine(h, 3600)',
        # Modern's dual hatches advertise both input abilities.
        'PartAbility.IMPORT_ITEMS, PartAbility.DUAL_INPUT': 'PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS',
        '    public static final MachineDefinition SPOOL_HATCH =':
            f'{CREATIVE_HEAT_SOURCE}    public static final MachineDefinition SPOOL_HATCH =',
        # Exact numbers in tooltips, written as 1,024
        '(V[tier] << 3) / 10': 'Math.round(V[tier] * 0.8)',
        'DualHatchPartMachine.getTankCapacity(DualHatchPartMachine.INITIAL_TANK_CAPACITY, tier))':
            'FormattingUtil.formatNumbers(\n                                    '
            'DualHatchPartMachine.getTankCapacity(DualHatchPartMachine.INITIAL_TANK_CAPACITY, tier)))',
        '"gtceu.machine.miner.per_block", Math.pow(2, 1 - tier))':
            '"gtceu.machine.miner.per_block", FormattingUtil.formatNumbers(Math.pow(2, 1 - tier)))'})
    text = add_import(text, 'com.gregtechceu.gtceu.utils.FormattingUtil')
    text = add_import(text, 'dev.gtoceum.core.ae.MeWirelessConnectMachine')
    return add_import(text, 'dev.gtoceum.core.common.machine.noenergy.PlatformDeploymentMachine')


# Calls and types in all files ----------------------------------------------------------------------------------------

# GTOCore's calls: (pattern, replacement, imported class)
CALLS = [
    # While inferring a block lambda javac 25 tries the deprecated controller(MultiPredicate) overload.
    (r'\.structure\(definition -> \{', '.structure((MultiblockMachineDefinition definition) -> {',
     'com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition'),
    (r'\bGTMachineModify::tinydustFromDustOutput\b', 'MufflerRecovery::tinyDust',
     'dev.gtoceum.core.api.machine.multiblock.MufflerRecovery'),
    # The cracker needs GTO's discount cap for extended coils. Modern supplies the oven's modifier.
    (r'\.recipeModifiers\(GTORecipeModifiers\.PARALLEL, RecipeModifier\.CRACKER_OVERCLOCK\)',
     '.parallelizableOverclock().overclock(CoilMultiblockMachine.CRACKER_OVERCLOCK)', None),
    (r'\.recipeModifiers\(GTORecipeModifiers\.PARALLEL, RecipeModifier\.PYROLYSE_OVEN_OVERCLOCK\)',
     '.parallelizableOverclock().overclock(GTRecipeModifiers::pyrolyseOvenOverclock)',
     'com.gregtechceu.gtceu.common.data.GTRecipeModifiers'),
    # GregTech Modern 8 has no accurate parallel modifier.
    (r'\bRecipeModifier\.accurateParallel\(', 'IParallelMachine.accurateParallel(',
     'dev.gtoceum.core.api.machine.multiblock.IParallelMachine'),
    # GregTech Modern 8's screen for a simple tiered machine
    (r'\.editableUI\(SimpleTieredMachine\.EDITABLE_UI_CREATOR\.apply\([^()]*(?:\([^()]*\)[^()]*)*\)\)',
     '.ui(GTSingleblockMachinePanels.GENERAL_MACHINE)',
     'com.gregtechceu.gtceu.common.mui.GTSingleblockMachinePanels'),
]
# Registry entries in place of what they hold: definitions, materials and recipe types register after this class loads
TYPES = [
    (r'\b((?:public |private )?static(?: final)?) ((?:Multiblock)?MachineDefinition)(\[\])? (\w+\s*[=(])',
     r'\1 MachineEntry<\2>\3 \4', 'com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry'),
    (r'\bPair<MachineDefinition, MachineDefinition>',
     'Pair<MachineEntry<MachineDefinition>, MachineEntry<MachineDefinition>>', None),
    # A helper's recipe type is compared with GTORecipeTypes' entries.
    (r'\bGTRecipeType(\s+\w+\s*[,)])', r'GTRecipeTypeEntry\1',
     'com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry'),
    (r'(\.getRecipeType\(\)\s*[!=]=\s*GTO?RecipeTypes\.[A-Z0-9_]+)\b(?!\.get\()', r'\1.get()', None),
    # A helper's local or record that picks one of GregTech's materials: GTOPredicates.frame reads it when the
    # structure is built.
    (r'\bMaterial (\w+ = [^;]*\?\s*GTMaterials\.\w+ :[^;]*;)', r'Supplier<? extends Material> \1',
     'java.util.function.Supplier'),
    (r'(\brecord \w+\([^)]*?)\bMaterial (\w+)', r'\1Supplier<? extends Material> \2', 'java.util.function.Supplier'),
]
# A machine in a structure: GTOCore's MachineDefinition.get() is its block, GregTech Modern 8's MachineEntry.get() its
# definition, which GregTech's machines predicate takes. A reference is a field of a machine class, possibly an element
# of a tiered array, or a machine field without its class.
MACHINE_CLASSES = ('GTOMachines|ExResearchMachines|GTMachines|GTMultiMachines|GTAEMachines|SpaceMultiblock|'
                   'GeneratorMultiblock|MultiBlock[A-I]')
MACHINE = rf'(?:(?:{MACHINE_CLASSES})\.)?[A-Z][A-Z0-9_]*(?:\[[^\[\]()]+\])?\.get\(\)'
LIMIT_AFTER_CALL = re.compile(r'\)\s*\.(?:setExactLimit|setMinGlobalLimited|setMaxGlobalLimited|setMinLayerLimited|'
                              r'setMaxLayerLimited)\(')


def rename(text, table):
    for pattern, new, imported in table:
        text, count = re.subn(pattern, new, text)
        if count and imported:
            text = add_import(text, imported)
    return text


def machine_predicates(text):
    def machines(match):
        names = re.findall(r'(?:(\w+)\.)?([A-Z][A-Z0-9_]*)(?:\[[^\[\]()]+\])?\.get\(\)', match[1])
        known = all(owner or name in machine_fields() for owner, name in names)
        return f'machines({match[1]})' if known else match[0]

    return re.sub(rf'\bblocks\(({MACHINE}(?:\s*,\s*{MACHINE})*)\)', machines, text)


def recursive_limits(text):
    """A limit after `.or(...)` holds for each predicate of the union in GTOCore's GregTech. GregTech Modern 8 takes it
    for the union as a whole unless that is marked recursive."""
    for match in reversed(list(LIMIT_AFTER_CALL.finditer(text))):
        depth, start = 0, match.start()
        while start >= 0:
            depth += {')': 1, '(': -1}.get(text[start], 0)
            if depth == 0:
                break
            start -= 1
        if text.endswith('.or', 0, max(start, 0)):
            text = text[:match.start() + 1] + '.recursive()' + text[match.start() + 1:]
    return text


def convert(source, classes, wording):
    """The text of a definition file for core, before the compiler has seen it."""
    text = structure_api((DEFINITIONS / source).read_text())
    text = renderers(imports(select(source, text), classes))
    text = tooltips.inline(adapted.apply(source, text), wording)
    if 'StatKind.' in text:
        text = add_import(text, 'dev.gtoceum.core.api.tooltip.StatKind')
    text = class_names(re.sub(r'\n{3,}', '\n\n', text)).replace('"gtocore.', '"gtoceum_core.')
    text = text.replace('"GregTech: New Horizon"', '"GregTech: New Horizons"')
    text = recursive_limits(machine_predicates(rename(text, CALLS + TYPES)))
    if 'MachineEntry<' in text:
        for name in ('MultiblockMachineDefinition', 'MachineDefinition'):
            text = add_import(text, f'com.gregtechceu.gtceu.api.machine.{name}')
    return bind_plants(bind_hatches(bind_fluids(text)))
