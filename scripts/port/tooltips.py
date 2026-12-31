# SPDX-License-Identifier: MIT
"""Moves the wording of GTOCore's machine tooltips out of its Java sources, for the machine converter.

GTOCore writes each tooltip line in Chinese and English inside the Java call. The port keeps a translation key there
and writes both texts to localization/gtoceum_tooltips/{en_us,zh_cn}.json, so the wording has files of its own.
localization/README.md gives the licenses. localization/gto/{en_us,zh_cn}/tooltips.yaml have the lines that GTOCEuM
words differently or leaves out because its machines work differently.
"""
import functools
import json
import re

from port import style, translations
from port.java import Source, add_import, split_args
from workspace import write_changed

NAMESPACE = 'gtoceum_tooltips'
CLASSES = ['GTOMachineTooltips', 'GTOMachineTooltipsA', 'GTOMachineStories', 'ComponentSlang']
SOURCES = [f'translation/{name}.java' for name in CLASSES]
STAND_INS = {f'com.gregtechceu.gtceu.api.tooltip.{name}': f'dev.gtoceum.core.api.tooltip.{name}'
             for name in ('ElectricText', 'StatKind', 'TipRole', 'TipSlot', 'TipSpec', 'Tips')} | {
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

# GTOCore's difficulty settings and formula classes, as the port's machines have them
VALUES = {
    'SteamCrackingPerformance.minTemperature()': '450',
    'SteamCrackingPerformance.PARALLEL_TEMPERATURE_STEP': '450',
    'SteamCrackingPerformance.maxTemperature()': '1200',
    'SteamCrackingPerformance.parallelLimit(1200)': 'LargeSteamCracker.limit(1200)',
    'SteamCrackingPerformance.fullEfficiencyBatches()': '40',
    'SteamCrackingPerformance.efficiencyPercent(batches)': '95',
    'GTORules.SCAN_DURATION.get() / 20': '15',
    'GTORules.ENERGY_DATA_WARMUP.get() / 20': '45',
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
    'Tooltips no ported machine uses are left out.',
]

LITERAL = re.compile(r'"(?:[^"\\]|\\.)*"')
# A percent sign that is not already part of a format
BARE_PERCENT = re.compile(r'%(?![%s]|\d+\$)(?<!%%)')


def top_level(expression, separator):
    """Splits a Java expression at an operator outside brackets and strings."""
    source, parts, start, i = Source(expression), [], 0, 0
    while i < len(expression):
        if source.masked[i] in '([{':
            i = source.close[i]
        elif source.masked[i] == separator:
            parts.append(expression[start:i].strip())
            start = i + 1
        i += 1
    return parts + [expression[start:].strip()]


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
        self.changes = changes  # key -> (en, zh), or None to leave the line out
        self.texts = {}  # key -> (en, zh)
        self.keys = {}  # (scope, en, zh) -> key
        self.counts = {}
        self.applied = set()

    def add(self, scope, en, zh):
        """The key of a text, or None when GTOCEuM leaves it out."""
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
            if key in self.changes:
                self.applied.add(key)
                self.texts[key] = self.changes[key]
            else:
                self.texts[key] = tuple(re.sub(r'\bEMI\b', 'JEI', text, flags=re.ASCII | re.IGNORECASE) for text in (en, zh))
        key = self.keys[scope, en, zh]
        return key if self.texts[key] else None

    def convert(self, text, scope_of):
        """Replaces the (Chinese, English) pairs in tr, global and tip calls with keys."""
        source = Source(text)
        edits, dropped = [], []
        for m in re.finditer(r'(\bt\.tr|\btips\.tr|\bGTOTips\.global|(?<![\w.])global|\.tip|'
                             r'\bsteamCrackerTooltip)\s*\(', source.masked):
            self.convert_call(text, source, m, scope_of, edits, dropped)
        for start, end in dropped:
            edits = [e for e in edits if not start <= e[0] < end] + [(start, end, '')]
        for start, end, new in sorted(set(edits), reverse=True):
            text = text[:start] + new + text[end:]
        return text

    def convert_call(self, text, source, call, scope_of, edits, dropped):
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
        if key is None:
            dropped.append((call.start(), close + 1) if name == '.tip' else source.innermost(call.start()))
            return
        edits.append((opening, close, ', '.join(arguments[:skip] + [f'"{key}"'] + en_arguments + arguments[skip + 2:])))

    def write(self, used):
        """Writes the texts whose keys the ported files use."""
        if stale := self.changes.keys() - self.applied:
            raise ValueError(f'The YAML names lines GTOCore no longer has: {sorted(stale)}')
        for index, locale in enumerate(('en_us', 'zh_cn')):
            data = {key: style.styled(locale, key, self.texts[key][index]) for key in sorted(used, key=natural)}
            write_changed(self.folder / f'{locale}.json', json.dumps(data, indent=2, ensure_ascii=False) + '\n')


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


def translation(source, text, wording):
    """Ports one of GTOCore's tooltip classes."""
    story = 'story.' if 'Stories' in source else ''
    text = without_excluded(text)
    text = re.sub(r'\n[ \t]*@RegisterLanguage\((?:[^()"]|"(?:[^"\\]|\\.)*")*\)', '', text)
    text = re.sub(r'\n[ \t]*private static final String TR_\w+ = [^;]*;', '', text)
    text = text.replace('@DataGeneratorScanned\n', '')
    text = re.sub(r'\n    static \{.*?\n    \}\n', '\n', text, flags=re.S)
    text = re.sub(r'GTCEu\.isDataGen\(\) \? Component\.empty\(\) : ', '', text)
    text = text.replace('FluidHelper.getBucket()', '1000')
    for old, new in VALUES.items():
        text = text.replace(old, new)
    text = re.sub(r'import com\.gtocore\.\S+\.SteamCrackingPerformance;',
                  'import dev.gtoceum.core.common.machine.multiblock.steam.LargeSteamCracker;', text)
    text = recipe_type_names(text)
    prefixes = [(m.start(), m[1]) for m in re.finditer(r'\bof\("([a-z0-9_]+)"', text)]

    def scope_of(pos):
        return story + next((name for start, name in reversed(prefixes) if start < pos), 'general')

    text = wording.convert(text, scope_of)
    # GTOCore states an hour's lubricant. The engines take a thousandth of it every 72 ticks.
    text = text.replace('use_smb_lubricant_per_hour", cnt)', 'use_smb_lubricant_per_hour", cnt / 1000)')
    for old, new in NUMBERS.items():
        text = text.replace(old, new)
    text = text.replace('Tx.lit(", ")', 'Component.translatable("gtceu.universal.list_separator")')
    # GTOCore writes "Iron[ZPM]: -1.0%" piece by piece.
    text = re.sub(r'Tx\.join\(\s*(Component\.translatable\("material\." \+ material\)),\s*'
                  r'Tx\.lit\("\[" \+ (MATERIAL_TIER_MAP\.get\(material\)) \+ "\]: -" \+ reduction \+ "%"\)\)',
                  r't.tr("gtoceum_core.tip.nanites", \1, \2, reduction)', text)
    text = re.sub(r'\bof\("[a-z0-9_]+", ', 'of(', text)
    text = re.sub(r'\bof\(prefix, ', 'of(', text)
    # GTOCore builds a key from the texts here; the port passes the key.
    text = re.sub(r'(void steamCrackerTooltip\(GTOTips tips, TipRole role, )String cn, String en, (.*?\) \{)'
                  r'.*?\n    \}', r'\1String key, \2\n        tips.dynamic(role, () -> '
                  r'tips.tr(key, arguments.get()));\n    }', text, flags=re.S)
    return text


def inline(text, wording):
    """Ports the tooltip calls inside machine definitions."""
    text = recipe_type_names(wording.convert(text, None))
    text = re.sub(r'\.attribute\(\s*GTOAttributes\.ORDER_\w+,\s*', '.tips(', text)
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
            return texts
