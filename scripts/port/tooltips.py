# SPDX-License-Identifier: MIT
"""Moves the wording of GTOCore's machine tooltips out of its Java sources, for the machine converter.

GTOCore writes each tooltip line in Chinese and English inside the Java call. The port keeps a translation key there
and writes both texts to localization/gtoceum_tooltips/{en_us,zh_cn}.json, so the wording has files of its own.
localization/README.md gives the licenses. localization/gto/{en_us,zh_cn}/tooltips.yaml have the lines that GTOCEuM
words differently.

The tooltips are brief. GTOCore's stories and the details are in the machine catalog of the quest book (catalogs.py)
instead, so BRIEF and LEFT_OUT say which lines stay.
"""
import functools
import json
import re

from port import style, translations
from port.java import Source, add_import, split_args, tidy_imports
from workspace import write_changed

NAMESPACE = 'gtoceum_tooltips'
CLASSES = ['GTOMachineTooltips', 'GTOMachineTooltipsA', 'ComponentSlang']
SOURCES = [f'translation/{name}.java' for name in CLASSES]
STAND_INS = {f'com.gregtechceu.gtceu.api.tooltip.{name}': f'dev.gtoceum.core.api.tooltip.{name}'
             for name in ('ElectricText', 'StatKind', 'TipRole', 'TipSpec', 'Tips')} | {
    'com.gtocore.api.data.Algae': 'dev.gtoceum.core.api.data.Algae',
    'com.gtocore.api.lang.GTOTips': 'dev.gtoceum.core.api.tooltip.GTOTips',
    'com.gtocore.api.lang.Tx': 'dev.gtoceum.core.api.tooltip.Tx'}

# Tooltips whose machines the core writes by hand with texts of its own, or does not have
MINE_TOOLTIPS = {'VoidMinerTooltips', 'LargeVoidMinerTooltips', 'PlanetCoreDrillingTooltips'}
EXCLUDED = MINE_TOOLTIPS | set('''
CatalystHatchTooltips AdvancedMembraneHatchTooltips
SlotMachineTooltips WideSlotMachineTooltips JustGet10MachineTooltips Game2048MachineTooltips TetrisTooltips
SlideyTooltips SokobanTooltips Game24MachineTooltips NumberPuzzleTooltips KlotskiTooltips SudokuTooltips
MinesweeperCoreTooltips VillageTradingStationTooltips PanGalaxyGregTechTradingStationTooltips slotBonusTips percentText
virtualCoinMinerTooltips ManaCondenserTooltips thermalReactorTooltips
AEManaInterfaceTooltips AreaDestructionToolsTooltips HyperCubeMachineTooltips AdvancedHyperCubeMachineTooltips
MECPUTooltips MEStorageTooltips CarvingCenterTooltips ManaHeaterTooltips ManaAmplifierHatchTooltips
AutoConnectMETooltips deprecatedMachineTooltips deprecatedStructureTooltips
'''.split())

# Tooltip -> the numbers of GTOCore's lines that stay, in front of them the kind of line if the shorter text in the YAML
# is no longer of GTOCore's kind. A tooltip that is not here keeps all its lines.
BRIEF = {name: {number: role for role, _, number in (line.rpartition(':') for line in lines.split())}
         for name, lines in (entry.split(': ') for entry in '''
absolute_baryonic_perfection_purification_unit: 1 3 7 8 14
advanced_infinite_driller: 3 7 feature:10 14
algae_farm: 2 4 5
beam_generator: 1 2
bio_oscillation_electric_stimulator: 1 4 5
bio_oscillation_generator: 1 5 6 8 12
biochemical_extraction: 2 3
blaze_blast_furnace: 1
block_conversion_room: 1 3 4
catalyst_data_holder: 1
chemical_vapor_deposition: 1 3
clarifier_purification_unit: 1 4 5
cold_ice_freezer: 1
compound_extreme_cooling_unit: 1
computational_data_holder: 1
crystal_exciter: 1
data_center: 1 3 6 7 9
data_form_testing_plant_machine: 4 5 8 9 18
data_holder_universal: 2 3
digital_miner: 2 3 5
disassembly: 2 3 4
drawer_storage: 1 2 6 8
drawing_tower: bonus:1 bonus:2
drilling_control_center: 2
drone_control_center: 1 2 4 5
dyson_sphere_receiving_station: 1 2 4 6
electroplating_bath: 1 3 13
energy_data_holder: 1
excitation_crystal: 1
extreme_temperature_fluctuation_purification_unit: 1 3 4 8
eye_of_harmony: 1 4 13 17 22
fast_neutron_breeder: 2 4 5 8 10
fission_reactor: 1 2 3 4 7
flocculation_purification_unit: 1 4 5
fuel_cell_generator: 1 3 13 18
high_energy_laser_purification_unit: 1 2 4 7
industrial_flotation_cell: 2
industrial_platform_deployment_tools: 3 control:4
integrated_ore_processor: 1 control:3 11
intelligent_scanning_management_platform: 1 2 14
intelligent_scanning_me_proxy: 1 2
kuangbiao_giant_nuclear_fusion_reactor: 2 3 5
large_algae_farm: 3 4 8 16 25
large_block_conversion_room: 1 3 5 6
large_steam_circuit_assembler: 1 2 4 5 7
large_steam_cracker: 1 5
large_steam_solar_boiler: 2 3 4 6
laser_computation_testing_platform_machine: 5 6 8
lava_furnace: 2
leap_forward_one_blast_furnace: 3 5 6 7
magnetic_fluid_generator: 1 2 5 6 7
me_wireless_connection_machine: 3 4 control:6 control:7
mega_turbine: requirement:1 4 5 6 7 8
molecular_assembly_factory: 1 3 5 7
nanites_integrated_processing_center: 1 2
neutron_activator: 2 3 6 7
neutron_irradiation_chamber: 1 4 5
neutron_irradiation_part_machine: 1 2 4
neutron_vortex: 1 2 4
ozonation_purification_unit: 2 3 4
ph_neutralization_purification_unit: 2 3 4 7
photovoltaic_plant: 1 2 4
photovoltaic_sail: 1 2 requirement:3 5 7
physical_vapor_deposition: 1 3
plasma_condenser: 1
primitive_distillation_tower: 2 3 5 7
processing_plant: 1 2 5
radiation_hatch: 1 3 4
redstone_timer: 2 6
residual_decontaminant_degasser_purification_unit: 2 15 16
satellite_control_center: 1 3
sensor: 2 3
slaughterhouse: 1 5 6 7 10 14
solar_storm_aggregation_reactor: 1 2
space_elevator_engineering_data_module: 1 2 4
space_probe_surface_reception: 1 3 7
space_shield_hatch: 3 4
stellar_forge: 2 3 5
super_molecular_assembler: 2 3 4 5
supercomputing: 2 3 6 9 feature:22 31
thermal_power_pump: 2
thermodynamic_analysis_platform_machine: 5 6 8 11
tree_growth_simulator: 1 2 3
vault: 2 3 4
vault_hatch: 1 requirement:2
void_fluid_drilling_rig: 1 2 5
water_purification_plant: 2 feature:9 12
wireless_dimension_repeater: 1 control:2
wireless_energy_substation: 1 2 4 5
'''.strip().splitlines())}
# Lines inside machine definitions, and lines whose texts are in GTOCore's language files
LEFT_OUT = set('''
gtoceum_tooltips.common.a_torrent_of_plasma_rushes_forward gtoceum_tooltips.common.enjoy_it_to_the_fullest
gtoceum_tooltips.common.formula_2_round_down_temperature_900 gtoceum_tooltips.common.formula_max_1_4_tier_4
gtoceum_tooltips.common.formula_number_of_nano_swarms_2
gtoceum_tooltips.common.laser_welder_engraver_parallel_control_hatch
gtoceum_tooltips.common.more_aggressive_overclocking_strategies_more_powerful
gtoceum_tooltips.common.mysterious_power_from_gto gtoceum_tooltips.common.precision_laser_engraver_1
gtoceum_tooltips.common.when_this_hatch_is_not_installed
gtocore.biooscillation.button.set.electrical.stimulation.desc
gtocore.lang.energy_data_holder.2
gtocore.lang.space_elevator_engineering_data_module.2
gtocore.machine.processing_plant.parallel_per_tier_formula
gtocore.machine.programmablec_hatch.extra_tooltip.2
'''.split())

# GTOCore's difficulty settings and formula classes, as the port's machines have them
VALUES = {
    'SteamCrackingPerformance.fullEfficiencyBatches()': '40',
    'SteamCrackingPerformance.efficiencyPercent(batches)': '95',
}
# A number that a text gets, where GTOCore passes it as text or without GTOTips, which writes it as 1,024
NUMBERS = {
    'Capacity(String capacity)': 'Capacity(long capacity)',
    'Tx.white(Tx.lit(capacity))': 'Tx.white(ElectricText.energy(capacity))',
    'ComponentSlang.Capacity(String.valueOf(euCapacity))': 'ComponentSlang.Capacity(euCapacity)',
    'Component.translatable("gtceu.machine.fusion_reactor.capacity", eut)':
        't.tr("gtceu.machine.fusion_reactor.capacity", eut)',
}

CHANGES = [
    'Moved from com.gtocore to dev.gtoceum.core.',
    f'The texts are translation keys here. localization/{NAMESPACE}/ has the wording, localization/gto/ the lines '
    'GTOCEuM changed and localization/README.md the licenses.',
    'Only brief tips are left. The stories and details are in the machine catalog of the quest book. Tooltips no ported '
    'machine uses are left out.',
]

LINE_KEY = re.compile(rf'"({NAMESPACE}\.(\w+)\.(\w+)|gtocore\.[\w.]+)"')
LITERAL = re.compile(r'"(?:[^"\\]|\\.)*"')
# A percent sign that is not already part of a format
BARE_PERCENT = re.compile(r'%(?![%s]|\d+\$)(?<!%%)')


def separators(source, separator, start, end):
    """The positions of an operator or a comma outside brackets and strings."""
    while start < end:
        if source.masked[start] in '([{':
            start = source.close[start]
        elif source.masked[start] == separator:
            yield start
        start += 1


def top_level(expression, separator):
    """Splits a Java expression at an operator outside brackets and strings."""
    ends = [*separators(Source(expression), separator, 0, len(expression)), len(expression)]
    return [expression[start:end].strip() for start, end in zip([0, *(end + 1 for end in ends)], ends)]


def template(expression):
    """(format, arguments) of a string expression: literals, concatenations and "...".formatted(...)."""
    text, arguments, joined = '', [], False
    for part in top_level(expression, '+'):
        if LITERAL.fullmatch(part):
            text += json.loads(part.replace(r'\'', "'"))
        elif m := re.match(r'("(?:[^"\\]|\\.)*")\s*\.formatted\(', part):
            text += json.loads(m[1])
            arguments += split_args(part[m.end():-1])
        else:
            joined = True
            text += '\0'
            arguments.append(part)
    if joined:
        if '%s' in text:
            raise ValueError(f'Mixed format and concatenation: {expression}')
        text = BARE_PERCENT.sub('%%', text).replace('\0', '%s')
    return text, arguments


class Wording:
    def __init__(self, folder, changes):
        self.folder = folder
        self.changes = changes  # key -> (en, zh)
        self.texts = {}  # key -> (en, zh)
        self.keys = {}  # (scope, en, zh) -> key
        self.counts = {}

    def add(self, scope, en, zh):
        """The key of a text."""
        if (scope, en, zh) not in self.keys:
            if scope == 'common':
                name = '_'.join(re.findall(r'[a-z0-9]+', re.sub('§.', '', en).lower())[:6]) or 'text'
                key, n = f'{NAMESPACE}.common.{name}', 2
                while key in self.texts:
                    key, n = f'{NAMESPACE}.common.{name}_{n}', n + 1
            else:
                self.counts[scope] = self.counts.get(scope, 0) + 1
                key = f'{NAMESPACE}.{scope}.{self.counts[scope]}'
            self.keys[scope, en, zh] = key
            self.texts[key] = self.changes.get(key) or tuple(
                re.sub(r'\bEMI\b', 'JEI', text, flags=re.ASCII | re.IGNORECASE) for text in (en, zh))
        return self.keys[scope, en, zh]

    def convert(self, text, scope_of):
        """Replaces the (Chinese, English) pairs in tr, global and tip calls with keys."""
        source, edits = Source(text), set()
        for m in re.finditer(r'(\bt\.tr|\btips\.tr|\bGTOTips\.global|(?<![\w.])global|\.tip|'
                             r'\bsteamCrackerTooltip)\s*\(', source.masked):
            self.convert_call(text, source, m, scope_of, edits)
        return edited(text, edits)

    def convert_call(self, text, source, call, scope_of, edits):
        name, opening, close = call[1], call.end(), source.close[call.end() - 1]
        arguments = split_args(text[opening:close])
        skip = {'.tip': 1, 'steamCrackerTooltip': 2}.get(name, 0)
        if len(arguments) < skip + 2 or '"' not in arguments[skip]:
            return  # a declaration, or a call that already has a key
        zh, zh_arguments = template(arguments[skip])
        en, en_arguments = template(arguments[skip + 1])
        if zh_arguments != en_arguments:
            raise ValueError(f'The two languages name different values: {arguments}')
        scoped = name in ('t.tr', 'tips.tr', 'steamCrackerTooltip')
        key = self.add(scope_of(call.start()) if scoped else 'common', en, zh)
        edits.add((opening, close, ', '.join(arguments[:skip] + [f'"{key}"'] + en_arguments + arguments[skip + 2:])))

    def write(self, used):
        """Writes the texts whose keys the ported files use."""
        lines = {f'{NAMESPACE}.{name}.{number}' for name, numbers in BRIEF.items() for number in numbers}
        lines |= {key for key in LEFT_OUT if key.startswith(NAMESPACE)}
        if missing := lines - self.texts.keys():
            raise ValueError(f'GTOCore no longer has these lines of BRIEF and LEFT_OUT: {sorted(missing)}')
        if stale := self.changes.keys() - used:
            raise ValueError(f'The YAML words lines that no tooltip shows: {sorted(stale)}')
        for index, locale in enumerate(('en_us', 'zh_cn')):
            data = {key: style.styled(locale, key, self.texts[key][index]) for key in sorted(used, key=natural)}
            write_changed(self.folder / f'{locale}.json', json.dumps(data, indent=2, ensure_ascii=False) + '\n')


def edited(text, edits):
    """The text with each (start, end, new text) edit made."""
    for start, end, new in sorted(edits, reverse=True):
        text = text[:start] + new + text[end:]
    return text


def natural(key):
    return [int(part) if part.isdigit() else part for part in re.split(r'(\d+)', key)]


@functools.cache
def gt_keys():
    return translations.merged('gtceu', 'en_us').keys()


def recipe_type_names(text):
    """GTOCore names every recipe type gtceu.<name>; GregTech Modern 8 has recipe_type.<namespace>.<name>."""
    def name(m):
        key = f'recipe_type.gtceu.{m[1]}'
        return f'Component.translatable("{key if key in gt_keys() else f"recipe_type.gtoceum_core.{m[1]}"}")'
    return re.sub(r'Component\.translatable\("gtceu\.(\w+)"\)', name, text)


def without_excluded(text):
    for start, end in reversed(members(text)):
        if (name := member_name(text[start:end])) in EXCLUDED:
            # The former miners have a single-line title that would otherwise label the next controller.
            if name in MINE_TOOLTIPS and (title := re.search(r'(?m)^    // [^\n]+\n    \Z', text[:start])):
                start = title.start()
            text = text[:start].rstrip() + '\n' + text[end:]
    return text


def brief(text):
    """Leaves out the lines of GTOCore's tooltips that are not in BRIEF, and the titles of most sections, which so few
    lines do not need."""
    source, edits = Source(text), set()
    for lambda_ in re.finditer(r'\bof\(t -> (\{)', source.masked):
        opening, lines, titled = lambda_.start(1), [], False
        statements = source.statements(opening + 1, source.close[opening])
        for start, end in statements:
            line = text[start:end]
            keys = LINE_KEY.findall(line)
            roles = [None if key in LEFT_OUT else BRIEF.get(name, {number: ''}).get(number) for key, name, number in keys]
            if re.match(r't\.(?:heading|group|stats|details)\(', line):
                # The titles that stay are in BRIEF or say which module the lines are about.
                ends, titled = titled, None not in roles and (bool(keys) or 'AfterModuleInstallation' in line)
                if titled or ends:
                    lines.append(line if titled else 't.group();')
            elif None not in roles and line != 't.keepOrder();':
                lines.append(re.sub(r'^t\.\w+', f't.{max(roles)}', line) if any(roles) else line)
        if lines[-1:] == ['t.group();']:
            lines.pop()
        indent = re.search(r'\n[ \t]*$', text[:statements[0][0]])[0]
        edits.add((opening + 1, source.close[opening], ''.join(indent + line for line in lines) + indent[:-4]))
    return tidy_imports(edited(text, edits))


def translation(text, wording):
    """Ports one of GTOCore's tooltip classes."""
    text = without_excluded(text)
    text = re.sub(r'\n[ \t]*@RegisterLanguage\((?:[^()"]|"(?:[^"\\]|\\.)*")*\)', '', text)
    text = re.sub(r'\n[ \t]*private static final String TR_\w+ = [^;]*;', '', text)
    text = text.replace('@DataGeneratorScanned\n', '')
    text = re.sub(r'\n    static \{.*?\n    \}\n', '\n', text, flags=re.S)
    text = re.sub(r'GTCEu\.isDataGen\(\) \? Component\.empty\(\) : ', '', text)
    text = text.replace('FluidHelper.getBucket()', '1000')
    for old, new in VALUES.items():
        text = text.replace(old, new)
    text = recipe_type_names(text)
    prefixes = [(m.start(), m[1]) for m in re.finditer(r'\bof\("([a-z0-9_]+)"', text)]

    def scope_of(pos):
        return next((name for start, name in reversed(prefixes) if start < pos), 'general')

    text = wording.convert(text, scope_of)
    # GTOCore states an hour's lubricant. The engines take a thousandth of it every 72 ticks.
    text = text.replace('use_smb_lubricant_per_hour", cnt)', 'use_smb_lubricant_per_hour", cnt / 1000)')
    for old, new in NUMBERS.items():
        text = text.replace(old, new)
    text = text.replace('Tx.lit(", ")', 'Component.translatable("gtceu.universal.list_separator")')
    # The line for each nano swarm is in the catalog.
    text = re.sub(r'\n[ \t]*MATERIAL_MAP\.forEach\([^;]*;', '', text)
    text = re.sub(r'\bof\("[a-z0-9_]+", ', 'of(', text)
    text = re.sub(r'\bof\(prefix, ', 'of(', text)
    # GTOCore builds a key from the texts here; the port passes the key.
    text = re.sub(r'(void steamCrackerTooltip\(GTOTips tips, TipRole role, )String cn, String en, (.*?\) \{)'
                  r'.*?\n    \}', r'\1String key, \2\n        tips.dynamic(role, () -> '
                  r'tips.tr(key, arguments.get()));\n    }', text, flags=re.S)
    return brief(text)


def without_tips(text):
    """Leaves out the stories, the lines in LEFT_OUT and the lines on a machine's origin from machine definitions."""
    text = re.sub(r'\n[ \t]*\.fromSourceTooltips\("[^"]*"\)', '', text)
    source, edits = Source(text), set()
    for call in re.finditer(r'\s*\.(tips?)\(', source.masked):
        start, end = call.end(), source.close[call.end() - 1]
        commas = [*separators(source, ',', start, end)] if call[1] == 'tips' else []
        arguments = [text[slice(*span)] for span in zip([start, *commas], [*commas, end])]
        kept = [argument for argument in arguments if 'GTOMachineStories.' not in argument
                and LEFT_OUT.isdisjoint(re.findall(r'"([^"]+)"', argument))]
        if not kept:
            edits.add((call.start(), end + 1, ''))
        elif kept != arguments:
            edits.add((start, end, re.sub(r'^,\s*', '', ''.join(kept))))
    return edited(text, edits)


def inline(text, wording):
    """Ports the tooltip calls inside machine definitions."""
    text = recipe_type_names(wording.convert(text, None))
    text = without_tips(re.sub(r'\.attribute\(\s*GTOAttributes\.ORDER_\w+,\s*', '.tips(', text))
    text = text.replace('Tips.detail(', 'Tips.feature(')
    ported = re.sub(r'\bGTOAttributes\.([A-Z_]+)\b', r'StatKind.\1', text)
    ported = re.sub(r'Tips\.energy\((StatKind\.\w+, [^\n]*), \w+\)\)(?=\n)', r'Tips.stat(\1))', ported)
    # GregTech's texts have the unit, and the name of the voltage as a second value.
    call, value = r'(Component\.translatable\("gtceu\.[\w.]+", )', r'((?:[^(),]|\([^()]*\))+)'
    fixed = re.sub(rf'{call}ElectricText\.(?:power|amps)\({value}\)\)', r'\1FormattingUtil.formatNumbers(\2))', ported)
    fixed = re.sub(rf'{call}ElectricText\.voltage\({value}, {value}\)\)',
                   r'\1FormattingUtil.formatNumbers(\2), GTValues.VNF[\3])', fixed)
    if fixed != ported:
        for name in ('com.gregtechceu.gtceu.api.GTValues', 'com.gregtechceu.gtceu.utils.FormattingUtil'):
            fixed = add_import(fixed, name)
    return fixed


def members(text):
    """The spans of the members of a file's only top-level class."""
    source = Source(text)
    opening = source.masked.index('{', source.masked.index(' class '))
    return source.statements(opening + 1, source.close[opening])


def member_name(text):
    m = re.match(r'(?:(?:public|private|static|final)\s+)+[\w<>, ?.]+?\s(\w+)\s*[=(]', text)
    return m and m[1]


def prune(texts, references):
    """Leaves out the members of the tooltip classes that nothing uses. texts maps class name to source text."""
    while True:
        everything = '\n'.join([references, *texts.values()])
        words = {}
        for word in re.findall(r'\w+', Source(everything).masked):
            words[word] = words.get(word, 0) + 1
        changed = False
        for name, text in texts.items():
            for start, end in reversed(members(text)):
                member = member_name(text[start:end])
                if not member or words.get(member, 0) > 1 or member == name:
                    continue
                text = text[:start].rstrip() + '\n' + text[end:]
                changed = True
            texts[name] = text
        if not changed:
            # A comment before an empty line was about a tooltip that is gone.
            comment = re.compile(r'(?m)^    (?://[^\n]*|/\*\*[^\n]*\*/)\n(?=\n)')
            return {name: comment.sub('', text) for name, text in texts.items()}
