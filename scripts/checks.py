# SPDX-License-Identifier: MIT
"""The checks of `dev.ps1 check-tools`. They need neither a build nor the submodules."""
import json
import posixpath
import re
import sys
import unittest
from collections import Counter
from pathlib import PurePosixPath

from port import translations
from port.common import HERE as CONVERTERS
from status import MACHINES, snapshot
from workspace import CORE, ROOT, SCRIPTS, git
lazy from dev import commands

COVERAGE = 'docs/core/machine-coverage.md'
TEXT = {'.gradle', '.in', '.java', '.md', '.mjs', '.ps1', '.py', '.toml', '.yaml', '.yml'}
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
    problems = [problem for check in (research, converter_outputs, json5, java_licenses, links, mentions,
                                      machine_decisions) for problem in check(files)]
    if problems:
        raise ValueError('\n'.join(problems))
    print('Checked the texts, licenses, links, converter reports and JSON5 files.')
