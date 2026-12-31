# SPDX-License-Identifier: MIT
"""Converts the texts written for GTOCEuM, localization/<license>/<language>/**/*.yaml, into language files.

The two folders keep licenses and languages apart. mods/<mod ID>.yaml below them has the texts that GTOCEuM adds to a mod
in mods/. How the other texts are split into files makes no difference. A quest's texts are at
quests.<chapter file>.<last six digits of the quest ID>. The other keys are translation keys.

This module writes the language files of core, together with the names that names.py has saved from GTOCore, those of the
quests, the changed lines of GTOCore's machine tooltips, and the texts of the mods. A mod's own build merges those with
the texts that it has already.
"""
import json
import re
from collections import defaultdict
from decimal import Decimal

from workspace import MODS, PACK, ROOT, SCRIPTS, write_changed

lazy from ruamel.yaml import YAML, YAMLError  # Only dev.py's uv environment has the package.

LOCALIZATION = ROOT / 'localization'
CORE = 'gtoceum_core'
MERGE = SCRIPTS / 'port/localization.gradle'  # Each mod in mods/ that has texts here gets a copy.
QUESTS = PACK / 'config/ftbquests/quests'
LANGUAGES = ('en_us', 'zh_cn')
TOOLTIPS = 'gtoceum_tooltips'
# Folder -> the license in the first line of its files
LICENSES = {'mit': 'MIT', 'gto': 'PolyForm-Noncommercial-1.0.0 AND CC-BY-NC-SA-4.0'}
NAME = re.compile(r'(?:block|item)\.\w+\.([\w/]+)')  # The key of a block's or item's name
# GregTech's colors of the voltage tiers
TIERS = {'ULV': '§8', 'LV': '§7', 'MV': '§b', 'HV': '§6', 'EV': '§5', 'IV': '§9', 'LuV': '§d', 'ZPM': '§c', 'UV': '§3',
         'UHV': '§4', 'UEV': '§a', 'UIV': '§2', 'UXV': '§e', 'OpV': '§9§l', 'MAX': '§c§l'}
TIER = re.compile(rf'(?i)(?<![a-z0-9_§])(?<!§.)({"|".join(sorted(TIERS, key=len, reverse=True))})(?![a-z0-9_])')
AMPS = re.compile(r'(?<![A-Za-z0-9§])(\d+)A(?![A-Za-z0-9_])')
# A number after color codes, but not one inside a name such as MK1000, and the space between it and a Chinese word
NUMBER = re.compile(r'(?a)((?:[§&].)+|(?<![\w.#]))(\d{4,}(?:\.\d+)?)( (?=[\u3400-\u9fff]))?')
WRITTEN_NUMBER = re.compile(r'\d,\d{3}(?!\d)|\d ?(?:thousand|[mb]illion|trillion|quadrillion|[万亿])')
# The words for powers of ten
SCALES = {'en_us': {15: 'quadrillion', 12: 'trillion', 9: 'billion', 6: 'million'},
          'zh_cn': {16: '亿亿', 12: '万亿', 8: '亿', 4: '万'}}
# An unquoted text with " #" in it
CUT_TEXT = re.compile(r'''^\s*(?:- |[^\s#"'][^"']*?: )(?![\s"'|>]).* #''')


def names_file(language):
    """The names that core takes from GTOCore. names.py writes them."""
    return LOCALIZATION / 'gto' / language / 'names.json'


def sources():
    """(license folder, language, ID of the mod that gets the texts, path) of each YAML file."""
    mods = {mod.id for mod in MODS}
    for path in sorted(LOCALIZATION.rglob('*.y*ml')):
        folders = path.relative_to(LOCALIZATION).parts[:-1]
        if path.suffix != '.yaml' or len(folders) < 2 or folders[0] not in LICENSES or folders[1] not in LANGUAGES:
            raise ValueError(f'{path}: texts belong in localization/<license>/<language>/, in .yaml files')
        license, language, *rest = folders
        if rest[:1] != ['mods']:
            yield license, language, CORE, path
        elif license == 'gto':
            raise ValueError(f"{path}: the licenses of the mods in mods/ do not allow GTOCore's texts")
        elif len(rest) > 1 or path.stem not in mods:
            raise ValueError(f'{path}: name the file after the ID of a mod in mods/, one of {sorted(mods)}')
        else:
            yield license, language, path.stem, path


def check_source(path, source, license):
    """Finds what a YAML parser accepts without an error."""
    if not source.startswith(header := f'# SPDX-License-Identifier: {license}\n'):
        raise ValueError(f'{path}: the first line must be "{header.strip()}"')
    for number, line in enumerate(source.splitlines(), 1):
        if CUT_TEXT.match(line):
            raise ValueError(f'{path}:{number}: quote this text, because YAML ends it at " #"')


def read(path, license):
    """The nested keys of a file. The parser takes every key and text as written, so 24, 1.5 and No need no quotes."""
    source = path.read_text()
    check_source(path, source, license)
    try:
        return YAML(typ='base', pure=True).load(source) or {}
    except YAMLError as error:
        raise ValueError(f'{path}: {error}') from error


def flatten(branch, prefix=''):
    """(key, text) pairs with the nested keys joined by dots. _value is the text of a key that also has child keys."""
    for part, value in branch.items():
        if not all(part.split('.')) or part == '_value' and (not prefix or not isinstance(value, str)):
            raise ValueError(f'Invalid key {part!r} under {prefix!r}')
        key = prefix if part == '_value' else f'{prefix}.{part}' if prefix else part
        if isinstance(value, dict):
            yield from flatten(value, key)
        else:
            yield key, value


def check_texts(texts):
    """Both languages need the same keys, and the same number of paragraphs in each quest."""
    english, chinese = (texts[language] for language in LANGUAGES)
    if different := english.keys() ^ chinese.keys():
        raise ValueError(f'These keys are in one language only: {sorted(different)}')
    for key, text in english.items():
        both = text, chinese[key]
        if any(isinstance(t, list) != key.endswith('.quest_desc') for t in both):
            raise ValueError(f'{key}: a quest_desc, and nothing else, is a list of paragraphs')
        if isinstance(text, list):
            if len(text) != len(chinese[key]):
                raise ValueError(f'{key} has {len(text)} paragraphs in English and {len(chinese[key])} in Chinese')
            # YAML reads "- Note: text" as a key with a text.
            if not all(isinstance(paragraph, str) and paragraph for paragraph in text + chinese[key]):
                raise ValueError(f'{key} has an empty paragraph, or one with ": " that needs quotes')
        for part in (part for t in both for part in (t if isinstance(t, list) else [t])):
            if written := WRITTEN_NUMBER.search(part):
                raise ValueError(f'{key}: write the number with "{written[0]}" as plain digits. port-lang formats it.')
        # A key without a text leaves out a tooltip line of GTOCore.
        if not isinstance(text, list) and not all(both) and (any(both) or not key.startswith(TOOLTIPS + '.')):
            raise ValueError(f'{key} has no text')


def numbered(key, text, language):
    """The text with its numbers as readers write them: 1,024 for 1024. From a million on, a number with up to three
    digits before its zeros has a word, 2.1 billion or 21 亿 for 2100000000. The names of blocks and items stay."""
    def write(match):
        codes, digits, space = match.groups(default='')
        number = Decimal(digits)
        if number < 10**6 or len(digits.rstrip('0')) > 3:
            return f'{codes}{number:,}{space}'
        power, word = next((power, word) for power, word in SCALES[language].items() if number >= 10**power)
        return f'{codes}{number.scaleb(-power).normalize():f} {word}'
    if isinstance(text, list):
        return [NUMBER.sub(write, paragraph) for paragraph in text]
    return text if NAME.fullmatch(key) else NUMBER.sub(write, text)


def load():
    """{language: {name: template}} and {mod ID: {language: {key: text}}} of all the files. The quests are with core."""
    templates = {language: {} for language in LANGUAGES}
    mods, origins = defaultdict(lambda: {language: {} for language in LANGUAGES}), {}
    for folder, language, mod, path in sources():
        data = read(path, LICENSES[folder])
        templates[language] |= data.pop('_templates', {})
        for key, text in flatten(data):
            if other := origins.get((language, key)):
                raise ValueError(f'{key} is in both {other} and {path}')
            mods[mod][language][key], origins[language, key] = text, path
    for texts in mods.values():
        check_texts(texts)
    return templates, {mod: {language: {key: numbered(key, text, language) for key, text in entries.items()}
                             for language, entries in texts.items()} for mod, texts in mods.items()}


def colored(key, text):
    """The name of a block or item with GregTech's colors: a voltage tier that its ID also has, and amperes. This also
    corrects the case of the tier. Other names may have IV as a numeral."""
    if not (name := NAME.fullmatch(key)):
        return text
    words, tiers = set(re.split('[_/]', name[1])), {tier.lower(): tier for tier in TIERS}

    def color(match):
        tier = match[1].lower()
        return f'{TIERS[tiers[tier]]}{tiers[tier]}§r' if tier in words else match[0]
    return AMPS.sub(r'\1§eA§r', TIER.sub(color, text))


def merged(mod, language):
    """All texts of a mod in mods/, as its build merges them."""
    folder = ROOT / next(entry.path for entry in MODS if entry.id == mod)
    paths = [*sorted(folder.glob(f'src/*/resources/assets/{mod}/lang/{language}.json')),
             folder / f'src/localization/{mod}/{language}.json']
    return {key: text for path in paths if path.is_file()
            for key, text in json.loads(path.read_text(encoding='utf-8')).items()}


def dump(texts):
    return json.dumps(texts, ensure_ascii=False, indent=2) + '\n'


def core_texts(texts):
    """The texts of one language for core's own language file."""
    return {key: text for key, text in texts.items() if not key.startswith(('quests.', TOOLTIPS + '.'))}


def core_files(templates, texts):
    """{path: content} of core's language files: the names from GTOCore, and the texts from the YAML, which win."""
    files = {}
    for language, entries in texts.items():
        names, own, template = json.loads(names_file(language).read_text()), core_texts(entries), templates[language]
        if '{name}' not in template['research_requirement']:
            raise ValueError('research_requirement needs {name}')
        if missing := [key for key, name in names.items() if not name and key not in own]:
            raise ValueError(f'GTOCore has no name for {missing}. Write them in localization/mit/.')
        for key in (key for key in names if 'wireless_' in key and names[key]):
            # GTOCEuM calls the wireless power of GTOCore its grid.
            for old, new in template['wireless_replacements'].items():
                names[key] = names[key].replace(old, new)
        technology = f'{CORE}.technology.'
        names |= {key.replace(technology, f'{CORE}.research.', 1): template['research_requirement'].format(name=name)
                  for key, name in names.items() if key.startswith(technology)}
        files[LOCALIZATION / CORE / f'{language}.json'] = dump(
            {key: colored(key, text) for key, text in sorted((names | own).items())})
    return files


def mod_files(mods):
    """{path: content} of the texts for the mods whose submodules are checked out, and of the script that merges them."""
    files = {}
    for mod in MODS:
        folder = ROOT / mod.path
        if mod.id not in mods or not (folder / '.git').exists():
            continue
        files[folder / 'gradle/localization.gradle'] = MERGE.read_text()
        for language, texts in mods[mod.id].items():
            files[folder / 'src/localization' / mod.id / f'{language}.json'] = dump(
                {key: colored(key, text) for key, text in sorted(texts.items())})
    return files


def tooltip_changes(texts):
    """{key: (English, Chinese)} of GTOCore's tooltip lines that GTOCEuM words differently, or None for one left out."""
    english, chinese = (texts[language] for language in LANGUAGES)
    return {key: (text, chinese[key]) if text else None
            for key, text in english.items() if key.startswith(TOOLTIPS + '.')}


def check_ids(chapters, groups=()):
    """An ID is ten zeros and six hex digits: line, chapter, type and a number of three digits.

    The line is a letter, because YAML tools take a key such as 1E1001 for a number. FTB Quests replaces an ID in use
    twice with a random one and says nothing. The quest then has no text.
    """
    used = set()
    for group in groups:
        if not re.fullmatch('0{10}[A-F]00000', group):
            raise ValueError(f'Invalid chapter group ID {group}, expected e.g. 0000000000E00000')
        if group in used:
            raise ValueError(f'Chapter group ID {group} is in use twice')
        used.add(group)
    for name, chapter in chapters.items():
        own = chapter['id'][:12]
        if group := chapter.get('group'):
            if group not in groups or group[:11] != own[:11]:
                raise ValueError(f'Chapter {name} has an unknown or mismatched group {group}')
        ids = [(chapter['id'], '0{10}[A-F][0-9A-F]0000', '0000000000A10000')]
        for quest in chapter['quests']:
            for type, parts in enumerate(([quest], quest.get('tasks', []), quest.get('rewards', [])), 1):
                ids += [(part['id'], f'{own}{type}[0-9A-F]{{3}}', f'{own}{type}001') for part in parts]
        for id, pattern, example in ids:
            if not re.fullmatch(pattern, id):
                raise ValueError(f'Chapter {name}: the ID {id} must look like {example}')
            if id in used:
                raise ValueError(f'Chapter {name}: the ID {id} is in use twice')
            used.add(id)


def quest_files(texts):
    """{path: content} of the quest language files, in the order of the chapter files."""
    chapters = {path.stem: json.loads(path.read_text())
                for path in (QUESTS / 'chapters').glob('*.json5')}
    group_file = QUESTS / 'chapter_groups.json5'
    groups = [group['id'] for group in json.loads(group_file.read_text())['chapter_groups']] if group_file.exists() else []
    check_ids(chapters, groups)
    files = {}
    for language, entries in texts.items():
        titles = {key: value for key, value in entries.items() if key.startswith('quests.chapter_groups.')}
        if groups:
            data = {}
            for group in groups:
                key = f'quests.chapter_groups.{group[-6:]}.title'
                if key not in titles:
                    raise ValueError(f'Missing chapter group title {key} in {language}')
                data[f'chapter_group.{group}.title'] = titles.pop(key)
            files[QUESTS / 'lang' / language / 'chapter_group.json5'] = dump(data)
        if titles:
            raise ValueError(f'Unknown chapter group texts: {sorted(titles)}')
        for name, chapter in sorted(chapters.items()):
            prefix = f'quests.{name}.'
            left = {key.removeprefix(prefix): text for key, text in entries.items() if key.startswith(prefix)}
            if 'title' not in left:
                raise ValueError(f'Chapter {name} has no title under quests.{name}')
            data = {f"chapter.{chapter['id']}.title": left.pop('title')}
            for quest in chapter['quests']:
                for field in ('title', 'quest_subtitle', 'quest_desc'):
                    if (key := f"{quest['id'][-6:]}.{field}") in left:
                        data[f"quest.{quest['id']}.{field}"] = left.pop(key)
            if left:
                raise ValueError(f'Chapter {name} has no such quests or texts: {sorted(left)}. '
                                 "A quest's key is the last six digits of its ID.")
            files[QUESTS / 'lang' / language / f'{name}.json5'] = dump(data)
        if unknown := {key.split('.')[1] for key in entries if key.startswith('quests.')} - chapters.keys() - {'chapter_groups'}:
            raise ValueError(f'No chapter file for {sorted(unknown)}')
    if unknown := set((QUESTS / 'lang').rglob('*.json5')) - files.keys():
        raise ValueError(f'No chapter owns {sorted(map(str, unknown))}')
    return files


def tooltip_files(texts):
    """{path: content} of the machine tooltips' files with the changed lines. machines.py writes the others."""
    files = {}
    for language, entries in texts.items():
        path = LOCALIZATION / TOOLTIPS / f'{language}.json'
        data = json.loads(path.read_text())
        data |= {key: text for key, text in entries.items() if text and key in data}
        files[path] = dump(data)
    return files


def unported_tooltips(texts):
    """The tooltip lines that the YAML adds or leaves out and the ported machines do not yet."""
    ported = json.loads((LOCALIZATION / TOOLTIPS / 'en_us.json').read_text())
    return [key for key, text in texts['en_us'].items()
            if key.startswith(TOOLTIPS + '.') and bool(text) != (key in ported)]


def converted():
    """{path: content} of all converted files, and the tooltip lines that need port-machines."""
    templates, mods = load()
    texts = mods[CORE]
    return (core_files(templates, texts) | quest_files(texts) | tooltip_files(texts) | mod_files(mods),
            unported_tooltips(texts))


def check():
    """Raises an error if a converted file does not match the YAML."""
    files, lines = converted()
    if stale := [str(path) for path, content in files.items() if not path.is_file() or path.read_text() != content]:
        raise ValueError('\n'.join(['Run .\\dev.ps1 port-lang. These do not match the YAML texts:', *stale]))
    if lines:
        raise ValueError(f'Run .\\dev.ps1 port-machines for these tooltip lines: {lines}')


def port():
    files, lines = converted()
    for path, content in files.items():
        write_changed(path, content)
    print(f'{len(files)} files with the texts of core, the quests, the machine tooltips and the mods')
    if lines:
        print(f'Run .\\dev.ps1 port-machines for these tooltip lines: {lines}')
