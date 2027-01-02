# SPDX-License-Identifier: MIT
"""Converts the texts written for GTOCEuM, localization/<license>/<language>/**/*.yaml, into language files.

The two folders keep licenses and languages apart. mods/<mod ID>.yaml below them has the texts that GTOCEuM adds to a mod
in mods/. How the other texts are split into files makes no difference. The texts of a quest or task are at
quests.<chapter file>.<last six digits of its ID>. Its story and its tips can have a part in each license folder, and
GTOCore's part comes first. The other keys are translation keys.

This module writes the language files of core, together with the names that names.py has saved from GTOCore, those of the
quests, the changed lines of GTOCore's machine tooltips, and the texts of the mods. A mod's own build merges those with
the texts that it has already. style.py gives all of them the same format.
"""
import json
import re
from collections import defaultdict

from building import building_forms
from port import style
from workspace import MODS, PACK, ROOT, SCRIPTS, write_changed

lazy from ruamel.yaml import YAML, YAMLError  # Only dev.py's uv environment has the package.

LOCALIZATION = ROOT / 'localization'
CORE = 'gtoceum_core'
MERGE = SCRIPTS / 'port/localization.gradle'  # Each mod in mods/ gets a copy.
QUESTS = PACK / 'config/ftbquests/quests'
LANGUAGES = ('en_us', 'zh_cn')
TOOLTIPS = 'gtoceum_tooltips'
PLANET_NAMES = 'planet_names'
PARAGRAPHS = ('.quest_desc', '.story')  # The ends of the keys whose texts are lists
STORY = '§7§o'  # Gray and slanted, as FTB Quests shows a subtitle
# Folder -> the license in the first line of its files
LICENSES = {'mit': 'MIT', 'gto': 'PolyForm-Noncommercial-1.0.0 AND CC-BY-NC-SA-4.0'}
WRITTEN_NUMBER = re.compile(r'\d,\d{3}(?!\d)|\d ?(?:thousand|[mb]illion|trillion|quadrillion|[万亿])')
ROUNDED_NUMBER = re.compile(
    r'(?i)\b(?:about|around|roughly|nearly|almost|approximately) (?:an? |one |two |three |half )*(?:\d|second|minute|hour)|'
    r'(?:(?<!节)约有?|将近|接近) ?[\d一二两三四五六七八九十半]|\d[^，。；]{0,3}(?:左右|上下)|\d ?[×x] ?10\^|\de\+?\d')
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
        if any(isinstance(t, list) != key.endswith(PARAGRAPHS) for t in both):
            raise ValueError(f'{key}: a quest_desc or a story, and nothing else, is a list of paragraphs')
        if isinstance(text, list):
            if len(text) != len(chinese[key]):
                raise ValueError(f'{key} has {len(text)} paragraphs in English and {len(chinese[key])} in Chinese')
            # YAML reads "- Note: text" as a key with a text.
            if not all(isinstance(paragraph, str) and paragraph for paragraph in text + chinese[key]):
                raise ValueError(f'{key} has an empty paragraph, or one with ": " that needs quotes')
        for part in (part for t in both for part in (t if isinstance(t, list) else [t])):
            if written := WRITTEN_NUMBER.search(part):
                raise ValueError(f'{key}: write the number with "{written[0]}" as plain digits. port-lang formats it.')
            if rounded := ROUNDED_NUMBER.search(part):
                raise ValueError(f'{key}: write the exact value from the code instead of "{rounded[0]}"')
        if not all(both):
            raise ValueError(f'{key} has no text')


def load():
    """{language: {name: template}} and {mod ID: {language: {key: text}}} of all the files. The quests are with core."""
    def empty():
        return {language: {} for language in LANGUAGES}

    templates, mods, origins = empty(), defaultdict(empty), {}
    pages = {'gto': empty(), 'mit': empty()}  # The paragraphs of the quests, in the order in which they are joined
    for folder, language, mod, path in sources():
        data = read(path, LICENSES[folder])
        templates[language] |= data.pop('_templates', {})
        for key, text in flatten(data):
            part = folder if key.endswith(PARAGRAPHS) else None
            texts = (pages[part] if part else mods[mod])[language]
            other, same = origins.setdefault((language, key, part), (path, text))
            # Two mods can need the same name, such as that of a vanilla world.
            if key in texts or same != text:
                raise ValueError(f'{key} is in both {other} and {path}')
            texts[key] = text
    for texts in (*mods.values(), *pages.values()):
        check_texts(texts)
    for part in pages.values():
        for language, texts in part.items():
            for key, paragraphs in texts.items():
                mods[CORE][language][key] = mods[CORE][language].get(key, []) + paragraphs
    return templates, dict(mods)


def dump(texts):
    return json.dumps(texts, ensure_ascii=False, indent=2) + '\n'


def styled(language, texts):
    """The content of a language file with these texts."""
    return dump({key: style.styled(language, key, text) for key, text in texts.items()})


def merged(mod, language):
    """All texts of a mod in mods/, as its build merges them."""
    folder = ROOT / next(entry.path for entry in MODS if entry.id == mod)
    paths = [*sorted(folder.glob(f'src/*/resources/assets/{mod}/lang/{language}.json')),
             folder / f'src/localization/{mod}/{language}.json']
    texts = {}
    for path in paths:
        if path.is_file():
            texts |= json.loads(path.read_text(encoding='utf-8'))
    return {key: style.styled(language, key, text) if isinstance(text, str) else text for key, text in texts.items()}


def core_texts(texts):
    """The texts of one language for core's own language file."""
    return {key: text for key, text in texts.items()
            if not key.startswith(('quests.', TOOLTIPS + '.', PLANET_NAMES + '.'))}


def planet_files(texts):
    """In the pack only, override each provider of a planet name in its own namespace.

    Minecraft reads a stack per namespace. A key in just gtoceum_core can lose to a lower-priority
    pack in another namespace, even when the exact same translation key is used there.
    """
    files = {}
    for language, entries in texts.items():
        by_namespace = defaultdict(dict)
        providers = {}
        for key, text in entries.items():
            if key.startswith(PLANET_NAMES + '.'):
                namespace, _, name = key.removeprefix(PLANET_NAMES + '.').partition('.')
                if not re.fullmatch('[a-z0-9_-]+', namespace) or not name:
                    raise ValueError(f'Invalid planet name provider or key: {key}')
                # All copies of one key must agree regardless of namespace load order.
                if providers.setdefault(name, entries.get(name, text)) != text:
                    raise ValueError(f'Conflicting planet names for {name} in {language}')
                by_namespace[namespace][name] = text
        for namespace, names in by_namespace.items():
            path = LOCALIZATION / PLANET_NAMES / namespace / 'lang' / f'{language}.json'
            files[path] = styled(language, dict(sorted(names.items())))
    return files


def building_names(template):
    """Expand only the forms enabled per family. Names can change without changing saved block IDs."""
    result = {}
    names, forms = template['building_names'], template['building_forms']
    for name, form, path, _ in building_forms():
        key = f'block.{CORE}.{path}'
        if key in result:
            raise ValueError(f'Duplicate building block {path}')
        result[key] = forms[form].format(name=names[name])
    return result


def core_files(templates, texts):
    """{path: content} of core's language files: the names from GTOCore, and the texts from the YAML, which win."""
    files = {}
    for language, entries in texts.items():
        names, own, template = json.loads(names_file(language).read_text()), core_texts(entries), templates[language]
        if 'building_names' in template:
            names |= building_names(template)
        if missing := [key for key, name in names.items() if not name and key not in own]:
            raise ValueError(f'GTOCore has no name for {missing}. Write them in localization/mit/.')
        for key in (key for key in names if 'wireless_' in key and names[key]):
            # GTOCEuM calls the wireless power of GTOCore its grid.
            for old, new in template['wireless_replacements'].items():
                names[key] = names[key].replace(old, new)
        files[LOCALIZATION / CORE / f'{language}.json'] = styled(language, dict(sorted((names | own).items())))
    return files


def mod_files(mods):
    """{path: content} for the mods whose submodules are checked out: their texts, the format of all their texts, and the
    script that adds both in their builds."""
    files = {}
    for mod in MODS:
        folder = ROOT / mod.path
        if not (folder / '.git').exists():
            continue
        files[folder / 'gradle/localization.gradle'] = MERGE.read_text()
        files[folder / 'gradle/localization.json'] = style.dump()
        for language, texts in mods.get(mod.id, {}).items():
            files[folder / 'src/localization' / mod.id / f'{language}.json'] = styled(language, dict(sorted(texts.items())))
    return files


def tooltip_changes(texts):
    """{key: (English, Chinese)} of GTOCore's tooltip lines that GTOCEuM words differently."""
    english, chinese = (texts[language] for language in LANGUAGES)
    return {key: (text, chinese[key]) for key, text in english.items() if key.startswith(TOOLTIPS + '.')}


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


def quest_texts(language, texts):
    """The formatted texts of the quests. A story becomes the first lines of its quest's description."""
    entries = {key: style.styled(language, key, text) for key, text in texts.items()
               if key.startswith('quests.') and not key.endswith('.story')}
    for key, story in texts.items():
        if key.startswith('quests.') and key.endswith('.story'):
            key = key.removesuffix('story') + 'quest_desc'
            tips = entries.get(key, [])
            entries[key] = [STORY + line for line in style.styled(language, key, story)] + [''] * bool(tips) + tips
    return entries


def quest_files(texts):
    """{path: content} of the quest language files, in the order of the chapter files."""
    chapters = {path.stem: json.loads(path.read_text())
                for path in (QUESTS / 'chapters').glob('*.json5')}
    group_file = QUESTS / 'chapter_groups.json5'
    groups = [group['id'] for group in json.loads(group_file.read_text())['chapter_groups']] if group_file.exists() else []
    check_ids(chapters, groups)
    files = {}
    for language, entries in texts.items():
        entries = quest_texts(language, entries)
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
                for task in quest.get('tasks', []):
                    if (key := f"{task['id'][-6:]}.title") in left:
                        data[f"task.{task['id']}.title"] = left.pop(key)
            if left:
                raise ValueError(f'Chapter {name} has no such quests, tasks or texts: {sorted(left)}. '
                                 "The key of a quest or task is the last six digits of its ID.")
            files[QUESTS / 'lang' / language / f'{name}.json5'] = dump(data)
        if unknown := {key.split('.')[1] for key in entries} - chapters.keys() - {'chapter_groups'}:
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
        data |= {key: text for key, text in entries.items() if key in data}
        files[path] = styled(language, data)
    return files


def unported_tooltips(texts):
    """The tooltip lines in the YAML that the ported machines do not show."""
    ported = json.loads((LOCALIZATION / TOOLTIPS / 'en_us.json').read_text())
    return [key for key in texts['en_us'] if key.startswith(TOOLTIPS + '.') and key not in ported]


def converted():
    """{path: content} of all converted files, and the tooltip lines that need port-machines."""
    templates, mods = load()
    texts = mods[CORE]
    return (core_files(templates, texts) | planet_files(texts) | quest_files(texts) | tooltip_files(texts) | mod_files(mods),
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
