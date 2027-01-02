# SPDX-License-Identifier: MIT
"""Counts what is ported and what the converters are missing, from their committed reports."""
import json
import re
from collections import Counter
from pathlib import PurePosixPath

from workspace import ROOT, git

MACHINES = 'docs/generated/left-out-machines.md'
RECIPES = 'docs/generated/left-out-recipes.md'
LEFT_OUT = {'missing_machine_features': MACHINES, 'missing_recipes': RECIPES}
MODELS = 'scripts/port/outputs/machine_models.txt'
RESEARCH = 'core/src/main/java/dev/gtoceum/core/api/research/ResearchBranches.java'
TESTS = 'core/src/gameTest/resources/data/gtoceum_core/test_instance'
# Where commits before December 25, 2026 have them
MOVED = {MACHINES: 'docs/core-port-machines.md', RECIPES: 'docs/core-port-recipes.md',
         MODELS: 'scripts/core-port/outputs/copy_machine_models.txt'}


def missing(report):
    """{title: count} of what a converter's report calls missing or not reviewed."""
    sections = re.findall(r'(?ms)^## (?:Missing|Not reviewed)\n(.*?)(?=^## |\Z)', report)
    return {title: int(count) for section in sections
            for title, count in re.findall(r'(?m)^### (.+) \((\d+)\)$', section)}


def snapshot(revision=None):
    """The counts in a commit, or in the working tree."""
    if revision:
        paths = set(git('ls-tree', '-r', '--name-only', revision).splitlines())
        tests = sum(path.startswith(TESTS + '/') for path in paths)
    else:
        tests = len(list((ROOT / TESTS).glob('*.json')))

    def read(path):
        if not revision:
            return (ROOT / path).read_text()
        return git('show', f'{revision}:{path if path in paths else MOVED[path]}')

    names = sorted(PurePosixPath(line).stem for line in read(MODELS).splitlines() if '/blockstates/' in line)
    nodes = sorted(re.findall(r'ResearchNode\.register\("(\w+)"', read(RESEARCH)))
    result = dict(counts=dict(machines=len(names), nodes=len(nodes), tests=tests), machines=names, nodes=nodes)
    for kind, path in LEFT_OUT.items():
        # Before January 2, 2027 the reports listed all that did not compile, needed or not.
        if 'left_out.py' in (report := read(path)):
            result[kind] = missing(report)
            result['counts'][kind] = sum(result[kind].values())
    return result


def compare(current, before):
    result = dict(delta={name: count - before['counts'][name] for name, count in current['counts'].items()
                         if name in before['counts']})
    for kind in ('nodes', 'machines'):
        now, then = set(current[kind]), set(before[kind])
        result[kind] = dict(added=sorted(now - then), removed=sorted(then - now))
    for kind in LEFT_OUT:
        if kind in before:
            now = Counter(current[kind])
            now.subtract(before[kind])
            result[kind] = {title: change for title, change in sorted(now.items()) if change}
    return result


def display(data, as_json):
    if as_json:
        print(json.dumps(data, indent=2, ensure_ascii=False))
        return
    for name, count in data['counts'].items():
        change = f" ({data['delta'][name]:+})" if name in data.get('delta', ()) else ''
        print(f'{name:24} {count:5}{change}')
    for kind in LEFT_OUT:
        if found := data.get(kind):
            print(kind.replace('_', ' ') + (' (change)' if 'delta' in data else ''))
            for title, count in sorted(found.items(), key=lambda pair: -abs(pair[1])):
                print(f'  {count:4}  {title}')


def status(as_json=False):
    display(snapshot(), as_json)


def port_diff(base='HEAD', as_json=False):
    commit = git('rev-parse', '--verify', '--end-of-options', base + '^{commit}').strip()
    if not as_json:
        print('Working tree vs', commit[:10])
    current = snapshot()
    display({'base': commit, 'counts': current['counts'], **compare(current, snapshot(commit))}, as_json)
