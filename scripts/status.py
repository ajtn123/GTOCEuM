# SPDX-License-Identifier: MIT
"""Counts what is ported and what the converters leave out, from their committed reports."""
import json
import re
from collections import Counter
from pathlib import PurePosixPath

from workspace import ROOT, git

MACHINES = 'docs/generated/left-out-machines.md'
RECIPES = 'docs/generated/left-out-recipes.md'
MODELS = 'scripts/port/outputs/machine_models.txt'
RESEARCH = 'core/src/main/java/dev/gtoceum/core/api/research/ResearchBranches.java'
TESTS = 'core/src/gameTest/resources/data/gtoceum_core/test_instance'
# Where commits before December 25, 2026 have them.
MOVED = {MACHINES: 'docs/core-port-machines.md', RECIPES: 'docs/core-port-recipes.md',
         MODELS: 'scripts/core-port/outputs/copy_machine_models.txt'}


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

    machines = read(MACHINES).split('## Builder calls')[0]
    recipes = read(RECIPES)
    machine_causes = {cause: int(count) for cause, count in re.findall(r'^- (.+?) \((\d+)\): ', machines, re.M)}
    recipe_causes = Counter()
    for cause, entries in re.findall(r'^## (.+?)\n([\s\S]*?)(?=^## |\Z)', recipes, re.M):
        recipe_causes[cause] += entries.count('`recipe ')
    names = sorted(PurePosixPath(line).stem for line in read(MODELS).splitlines() if '/blockstates/' in line)
    nodes = sorted(re.findall(r'ResearchNode\.register\("(\w+)"', read(RESEARCH)))
    counts = dict(machines=len(names), nodes=len(nodes), tests=tests,
                  omitted_machines=int(re.search(r'## Machines \((\d+)\)', machines)[1]),
                  omitted_recipes=int(re.search(r'^(\d+) recipes and ', recipes, re.M)[1]))
    if (sum(machine_causes.values()), recipe_causes.total()) != (counts['omitted_machines'], counts['omitted_recipes']):
        raise ValueError(f'The totals in {MACHINES} and {RECIPES} differ from their entries.')
    return dict(counts=counts, machines=names, nodes=nodes, machine_blockers=machine_causes,
                recipe_blockers=dict(recipe_causes.most_common()))


def compare(current, before):
    result = dict(delta={name: count - before['counts'][name] for name, count in current['counts'].items()})
    for kind in ('nodes', 'machines'):
        now, then = set(current[kind]), set(before[kind])
        result[kind] = dict(added=sorted(now - then), removed=sorted(then - now))
    for kind in ('recipe_blockers', 'machine_blockers'):
        now, then = Counter(current[kind]), Counter(before[kind])
        now.subtract(then)
        result[kind] = {cause: change for cause, change in sorted(now.items()) if change}
    return result


def display(data, as_json):
    if as_json:
        print(json.dumps(data, indent=2, ensure_ascii=False))
        return
    for name, count in data['counts'].items():
        change = f" ({data['delta'][name]:+})" if 'delta' in data else ''
        print(f'{name:24} {count:5}{change}')
    for kind in ('machine_blockers', 'recipe_blockers'):
        ranked = sorted(data[kind].items(), key=lambda pair: (pair[0].startswith('mod '), -abs(pair[1])))
        if ranked:
            print(kind.replace('_', ' ') + (' (change)' if 'delta' in data else ''))
        for cause, count in ranked[:4]:
            print(f'  {count:4}  {cause[:90]}')


def status(as_json=False):
    display(snapshot(), as_json)


def port_diff(base='HEAD', as_json=False):
    commit = git('rev-parse', '--verify', '--end-of-options', base + '^{commit}').strip()
    if not as_json:
        print('Working tree vs', commit[:10])
    current = snapshot()
    display({'base': commit, 'counts': current['counts'], **compare(current, snapshot(commit))}, as_json)
