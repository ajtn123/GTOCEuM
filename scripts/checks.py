# SPDX-License-Identifier: MIT
"""The checks of `dev.ps1 check-tools`. They need neither a build nor the submodules."""
import json
import posixpath
import re
import sys
import unittest
from collections import Counter
from decimal import Decimal
from itertools import accumulate, count
from pathlib import PurePosixPath

from port import names, translations
from port.common import HERE as CONVERTERS
from status import MACHINES, snapshot
from workspace import CORE, ROOT, SCRIPTS, git
lazy from dev import commands

COVERAGE = 'docs/core/machine-coverage.md'
TEXT = {'.gradle', '.in', '.java', '.md', '.mjs', '.ps1', '.py', '.toml', '.yaml', '.yml'}
CHINESE = re.compile('[\u3400-\u9fff]')
VALUE = re.compile(r'%(?:(\d+)\$)?s')
SCALES = {'thousand': 3, 'million': 6, 'billion': 9, 'trillion': 12, 'quadrillion': 15,
          '亿亿': 16, '万亿': 12, '亿': 8, '万': 4}
NUMBER = re.compile(rf'(\d[\d,]*(?:\.\d+)?)(?: ?({"|".join(SCALES)}))?')
# A whole translation key in Java, not the start of one. No text has a key of GTOCore, but converted code can name one.
KEY = re.compile(r'"(gtoceum_(?:core|tooltips)\.[\w.]*\w)"(?!\s*\+)|\b(?:translatable|lang)\(\s*"(gtocore\.[\w.]+)"')
# `Component label(String id) { return Component.translatable("gtoceum_core.tree." + id); }`
KEY_METHOD = re.compile(r'\b(\w+)\(String (\w+)[^)]*\)\s*\{\s*return [\w.]+\(\s*"(gtoceum_\w+\.[\w.]*)" \+ \2\b')
# These name pages of old commits, of GTOCore or of their own tests.
QUOTING = 'scripts/tests/', 'scripts/status.py', 'scripts/port/recipe_rewrites.py'


def tracked():
    """The paths of all files that git has or would add. A path has the same case there on every computer."""
    names = git('ls-files', '-coz', '--exclude-standard').split('\0')
    return {name for name in names if name and (ROOT / name).is_file()}


def run_tests():
    suite = unittest.defaultTestLoader.discover(str(SCRIPTS / 'tests'))
    if not unittest.TextTestRunner(sys.stdout, buffer=True).run(suite).wasSuccessful():
        raise ValueError('Unit tests failed.')


# Each check yields the problems that it finds.

def bilingual():
    """(key, English, Chinese) of all texts, and of each paragraph of a quest."""
    mods = translations.load()[1]
    for folder in (translations.CORE, translations.TOOLTIPS):  # These also have GTOCore's texts.
        for language, texts in mods[translations.CORE].items():
            texts |= json.loads((translations.LOCALIZATION / folder / f'{language}.json').read_text())
    for texts in mods.values():
        english, chinese = (texts[language] for language in translations.LANGUAGES)
        for key, text in english.items():
            both = text, chinese[key]
            yield from ((key, *pair) for pair in (zip(*both) if isinstance(text, list) else [both]))


def values(text):
    """The places of the values that a text shows. A text with %2$s and %1$s shows the same as one with %s twice."""
    places = count(1)
    return {int(place) if place else next(places) for place in VALUE.findall(text.replace('%%', ''))}


def numbers(text):
    """The numbers in a text. 2.1 billion is the same as 21 亿."""
    return Counter(Decimal(number.replace(',', '')).scaleb(SCALES.get(scale, 0)).normalize()
                   for number, scale in NUMBER.findall(re.sub(r'[§&].|%\d+\$s', '', text)))


def texts(files, bilingual=bilingual):
    """Each text is in its own language, and both languages show the same values and numbers."""
    for key, english, chinese in bilingual():
        if CHINESE.search(english):
            yield f'{key}: the English text has Chinese in it'
        if values(english) != values(chinese):
            yield f'{key}: the languages show different values'
        # Another count means that one language has a number in words.
        ours, theirs = numbers(english), numbers(chinese)
        if ours != theirs and ours.total() == theirs.total():
            different = (', '.join(f'{number:f}' for number in one - other)
                         for one, other in ((ours, theirs), (theirs, ours)))
            yield '{}: English has {}, Chinese {}'.format(key, *different)
        for text in (english, chinese):
            if '%' in re.sub(r'%%|%(?:\d+\$)?s', '', text) and ('%%' in text or VALUE.search(text)):
                yield f'{key}: the game shows this template as it is. Write %% for a percent sign beside a value.'


def keys(files):
    """The names and translation keys in core's code have texts."""
    known = {key for folder in (translations.CORE, translations.TOOLTIPS)
             for key in json.loads((translations.LOCALIZATION / folder / 'en_us.json').read_text())}
    yield from (f'No name for {key}. Run dev.ps1 port-names, or write one in localization/mit/.'
                for key in sorted(names.registered() - known))
    groups = {group for key in known for group in accumulate(key.split('.'), '{}.{}'.format)}
    for name in files:
        if name.startswith('core/src/main/java/') and name.endswith('.java'):
            source = re.sub(r'translatableWithFallback\(\s*"[^"]*"', '', (ROOT / name).read_text())
            used = {ours or theirs for ours, theirs in KEY.findall(source)}
            for method, _, prefix in KEY_METHOD.findall(source):
                used |= {prefix + key for key in re.findall(rf'(?<![\w.]){method}\("([\w.]+)"\s*[,)]', source)}
            yield from (f'{name}: no text for {key}' for key in sorted(used - known - groups)
                        if f'material.{key}' not in known)


def research(files):
    """Every research node is there once and has a name in both languages."""
    nodes = Counter(snapshot()['nodes'])
    if not nodes:
        yield 'No research nodes in ResearchBranches.java'
    yield from (f'The research node {node} is there {count} times' for node, count in nodes.items() if count > 1)
    for language in translations.LANGUAGES:
        path = f'localization/gtoceum_core/{language}.json'
        names = json.loads((ROOT / path).read_text())
        yield from (f'{path}: no name for the research node {node}' for node in nodes
                    if f'gtoceum_core.research.{node}' not in names)


def converter_outputs(files):
    """The files that the converters have recorded are still there."""
    for record in (CONVERTERS / 'outputs').glob('*.txt'):
        yield from (f'{record.name}: core/{name} is missing' for name in record.read_text().splitlines()
                    if not (CORE / name).is_file())


def json5(files):
    for name in files:
        if name.endswith('.json5'):
            try:
                json.loads((ROOT / name).read_text())
            except ValueError as error:
                yield f'{name}: write it as normal JSON. {error}'


def java_licenses(files):
    for name in files:
        if name.startswith('core/src/') and name.endswith('.java'):
            header = (ROOT / name).read_text()[:1500]
            if 'SPDX-License-Identifier:' not in header:
                yield f'{name}: no SPDX header'
            if 'Ported from GTOCore' in header and 'Required Notice:' not in header:
                yield f"{name}: no notice of GTOCore's license"


def anchors(text):
    """The anchors that GitHub gives to the headings of a page."""
    found = Counter()
    for heading in re.findall(r'(?m)^#{1,6} +(.+?)[ #]*$', re.sub(r'(?ms)^```.*?^```', '', text)):
        heading = re.sub(r'!?\[([^\]]*)\]\([^)]*\)', r'\1', heading)
        anchor = re.sub(r'[^\w\- ]', '', heading.lower()).replace(' ', '-')
        yield f'{anchor}-{found[anchor]}' if found[anchor] else anchor
        found[anchor] += 1


def links(files):
    """Relative links lead to a file or folder, and their anchors to a heading."""
    folders = {str(parent) for name in files for parent in PurePosixPath(name).parents}
    submodules = re.findall(r'path = (\S+)', (ROOT / '.gitmodules').read_text())
    for name in files:
        if not name.endswith('.md'):
            continue
        text = re.sub(r'(?ms)^```.*?^```|`[^`\n]*`', '', (ROOT / name).read_text())
        for link in re.findall(r'\]\((?!\w+:)<?([^)\s>]+)', text):
            path, _, anchor = link.partition('#')
            target = posixpath.normpath(posixpath.join(posixpath.dirname(name), path)) if path else name
            if module := next((path for path in submodules if target.startswith(f'{path}/')), None):
                if (ROOT / module / '.git').exists() and not (ROOT / target).exists():
                    yield f'{name}: {link} does not exist in {module}'
            elif target not in files and target not in folders and target not in submodules:
                yield f'{name}: {link} does not exist'
            elif anchor and target.endswith('.md') and anchor not in anchors((ROOT / target).read_text()):
                yield f'{name}: no heading for {link}'


def mentions(files):
    """The pages in docs/ and the commands that any text names exist."""
    known = commands().names
    for name in files:
        if PurePosixPath(name).suffix in TEXT and not name.startswith(QUOTING):
            text = (ROOT / name).read_text()
            for page in re.findall(r'(?<![\w./-])docs/[\w./-]+\.md\b', text):
                if page not in files:
                    yield f'{name}: {page} does not exist'
            for command in re.findall(r'dev\.ps1 ([a-z]+(?:-[a-z]+)+)', text):
                if command not in known:
                    yield f'{name}: dev.ps1 has no command {command}'


def machine_decisions(files):
    """Every machine and builder call that the converter leaves out has exactly one decision."""
    def section(path, title):
        return re.search(rf'(?ms)^## {title}\b.*?\n(.*?)(?=^## |\Z)', (ROOT / path).read_text())[1]

    machine, call = '`([A-Z][A-Z0-9_]+)`', '`([a-z][a-zA-Z]+)`'
    for title, left_out, decided in [
            ('Machine decisions', re.findall(machine, section(MACHINES, 'Machines')), machine),
            ('Builder calls', set(re.findall(r': \.([a-zA-Z]+)\(', section(MACHINES, 'Builder calls'))), call)]:
        decisions = Counter(re.findall(decided, section(COVERAGE, title)))
        for name in sorted(Counter(left_out) ^ decisions):
            yield f'{COVERAGE}: {name} has {decisions[name]} decisions. The converter leaves out {len(left_out)} names.'


def check_tools():
    run_tests()
    translations.check()
    files = tracked()
    problems = [problem for check in (texts, keys, research, converter_outputs, json5, java_licenses, links, mentions,
                                      machine_decisions) for problem in check(files)]
    if problems:
        raise ValueError('\n'.join(problems))
    print('Checked the texts, licenses, links, converter reports and JSON5 files.')
