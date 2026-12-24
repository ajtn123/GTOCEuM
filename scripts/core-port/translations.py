# /// script
# requires-python = ">=3.11"
# dependencies = ["ruamel.yaml==0.18.16"]
# ///
"""Converts the texts written for GTOCEuM, localization/<license>/<language>/**/*.yaml, into language files.

Usage: uv run --script translations.py [--check]

The two folders keep licenses and languages apart. How the texts are split into files below them makes no difference. A
quest's texts are at quests.<chapter file>.<last six digits of the quest ID>. The other keys are translation keys. This
script writes the quests' language files and the changed lines of GTOCore's machine tooltips. gen_lang.py merges the
other texts with GTOCore's. --check writes nothing and fails when a language file does not match the YAML.
"""
# SPDX-License-Identifier: MIT
import json
import pathlib
import re
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from java_source import write_changed  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parents[2]
LOCALIZATION = ROOT / 'localization'
QUESTS = ROOT / 'pack/config/ftbquests/quests'
LANGUAGES = ('en_us', 'zh_cn')
TOOLTIPS = 'gtoceum_tooltips'
# Folder -> the license in the first line of its files
LICENSES = {'mit': 'MIT', 'gto': 'PolyForm-Noncommercial-1.0.0 AND CC-BY-NC-SA-4.0'}
# An unquoted text with " #" in it
CUT_TEXT = re.compile(r'''^\s*(?:- |[^\s#"'][^"']*?: )(?![\s"'|>]).* #''')


def sources():
    """(license folder, language, path) of each YAML file."""
    for path in sorted(LOCALIZATION.rglob('*.y*ml')):
        folders = path.relative_to(LOCALIZATION).parts[:-1]
        if path.suffix != '.yaml' or len(folders) < 2 or folders[0] not in LICENSES or folders[1] not in LANGUAGES:
            raise ValueError(f'{path}: texts belong in localization/<license>/<language>/, in .yaml files')
        yield *folders[:2], path


def check_source(path, source, license):
    """Finds what a YAML parser accepts without an error."""
    if not source.startswith(header := f'# SPDX-License-Identifier: {license}\n'):
        raise ValueError(f'{path}: the first line must be "{header.strip()}"')
    for number, line in enumerate(source.splitlines(), 1):
        if CUT_TEXT.match(line):
            raise ValueError(f'{path}:{number}: quote this text, because YAML ends it at " #"')


def read(path, license):
    """The nested keys of a file. The parser takes every key and text as written, so 24, 1.5 and No need no quotes."""
    from ruamel.yaml import YAML, YAMLError  # uv provides them; the unit tests run without them
    source = path.read_text(encoding='utf-8')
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
        # A key without a text leaves out a tooltip line of GTOCore.
        elif not all(both) and (any(both) or not key.startswith(TOOLTIPS + '.')):
            raise ValueError(f'{key} has no text')


def load():
    """{language: {name: template}} and {language: {key: text}} of all the files."""
    templates, texts, origins = ({language: {} for language in LANGUAGES} for _ in range(3))
    for folder, language, path in sources():
        data = read(path, LICENSES[folder])
        templates[language] |= data.pop('_templates', {})
        for key, text in flatten(data):
            if key in texts[language]:
                raise ValueError(f'{key} is in both {origins[language][key]} and {path}')
            texts[language][key], origins[language][key] = text, path
    check_texts(texts)
    return templates, texts


def core_texts(texts):
    """The texts of one language for core's own language file."""
    return {key: text for key, text in texts.items() if not key.startswith(('quests.', TOOLTIPS + '.'))}


def tooltip_changes(texts):
    """{key: (English, Chinese)} of GTOCore's tooltip lines that GTOCEuM words differently, or None for one left out."""
    english, chinese = (texts[language] for language in LANGUAGES)
    return {key: (text, chinese[key]) if text else None
            for key, text in english.items() if key.startswith(TOOLTIPS + '.')}


def check_ids(chapters):
    """An ID is ten zeros and six hex digits: line, chapter, type and a number of three digits.

    The line is a letter, because YAML tools take a key such as 1E1001 for a number. FTB Quests replaces an ID in use
    twice with a random one and says nothing. The quest then has no text.
    """
    used = set()
    for name, chapter in chapters.items():
        own = chapter['id'][:12]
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
    chapters = {path.stem: json.loads(path.read_text(encoding='utf-8'))
                for path in (QUESTS / 'chapters').glob('*.json5')}
    check_ids(chapters)
    files = {}
    for language, entries in texts.items():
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
            files[QUESTS / 'lang' / language / f'{name}.json5'] = json.dumps(data, ensure_ascii=False, indent=2) + '\n'
        if unknown := {key.split('.')[1] for key in entries if key.startswith('quests.')} - chapters.keys():
            raise ValueError(f'No chapter file for {sorted(unknown)}')
    if unknown := set((QUESTS / 'lang').rglob('*.json5')) - files.keys():
        raise ValueError(f'No chapter owns {sorted(map(str, unknown))}')
    return files


def tooltip_files(texts):
    """{path: content} of the machine tooltips' files with the changed lines. port_machines.py writes the others."""
    files = {}
    for language, entries in texts.items():
        path = LOCALIZATION / TOOLTIPS / f'{language}.json'
        data = json.loads(path.read_text(encoding='utf-8'))
        data |= {key: text for key, text in entries.items() if text and key in data}
        files[path] = json.dumps(data, ensure_ascii=False, indent=2) + '\n'
    return files


def unported_tooltips(texts):
    """The tooltip lines that the YAML adds or leaves out and the ported machines do not yet."""
    ported = json.loads((LOCALIZATION / TOOLTIPS / 'en_us.json').read_text(encoding='utf-8'))
    return [key for key, text in texts['en_us'].items()
            if key.startswith(TOOLTIPS + '.') and bool(text) != (key in ported)]


def check(texts, files):
    """Core's files also hold texts that need the GTOCore checkout. There only the texts from the YAML are compared."""
    stale = [str(path) for path, content in files.items()
             if not path.is_file() or path.read_text(encoding='utf-8') != content]
    for language, entries in texts.items():
        path = LOCALIZATION / 'gtoceum_core' / f'{language}.json'
        data = json.loads(path.read_text(encoding='utf-8'))
        stale += [f'{path}: {key}' for key, text in core_texts(entries).items() if data.get(key) != text]
    if stale:
        raise ValueError('\n'.join(['Run ./dev.ps1 port-lang. These do not match the YAML texts:', *stale]))
    if lines := unported_tooltips(texts):
        raise ValueError(f'Run ./dev.ps1 port-machines for these tooltip lines: {lines}')


def main():
    if sys.argv[1:] not in ([], ['--check']):
        sys.exit(__doc__)
    texts = load()[1]
    files = quest_files(texts) | tooltip_files(texts)
    if sys.argv[1:]:
        check(texts, files)
        print('The language files match the YAML texts.')
        return
    for path, content in files.items():
        write_changed(path, content)
    print(f'{len(files)} language files of the quests and machine tooltips')
    if lines := unported_tooltips(texts):
        print(f'Run ./dev.ps1 port-machines for these tooltip lines: {lines}')


if __name__ == '__main__':
    try:
        main()
    except (OSError, ValueError) as error:
        sys.exit(str(error))
