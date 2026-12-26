# SPDX-License-Identifier: MIT
"""Checks that meteorite rituals don't bypass flights, with an optimistic upper bound on their drops."""
import json

from audit.activities import build
from audit.graph import without_sources
from audit.survival import solve
from workspace import CORE

PALETTES = CORE / 'src/main/resources/data/gtoceum_core/meteorite_recipes'
RITUAL = 'arsmeteorites:ritual_conjure_meteorites'


def requirements(recipe):
    """The record is reusable. The survival graph omits item components, so include its specific world."""
    needs = [RITUAL, 'ars_nouveau:ritual_brazier', 'ars_nouveau:source_jar']
    if recipe['input'] != 'minecraft:air':
        needs.append(recipe['input'])
    if survey := recipe.get('survey'):
        needs.extend(['ars_nouveau:arcane_pedestal', 'gtoceum_core:dimension_data', 'visit/' + survey])
    return [[key] for key in needs]


def grounded_changes(graph):
    """What the rituals make reachable without a flight."""
    grounded = without_sources(graph, 'fly/')
    baseline, _ = solve(grounded)
    if RITUAL not in baseline:
        raise ValueError('Check the tablet route before interpreting the negative control')
    sources = grounded['sources'].copy()
    surveyed = set()
    planetary_ores = set()
    for path in sorted(PALETTES.glob('*.json')):
        recipe = json.loads(path.read_text())
        if recipe.get('survey'):
            surveyed.add('source/meteorite/' + path.stem)
            planetary_ores.update(block for block in recipe['meteorites'] if block.endswith('_ore'))
        # Grant the block itself, even for rare or silk-only results. This screens
        # for bypasses without adding these optimistic drops to the survival ledger.
        sources['meteorite/' + path.stem] = dict(inputs=requirements(recipe),
                                                 outputs=sorted(set(recipe['meteorites'])))
    after, completed = solve(dict(grounded, sources=sources))
    if issued := surveyed.intersection(completed):
        raise ValueError(f'Surveyed meteorites available without a flight: {sorted(issued)}')
    changes = sorted(after.keys() - baseline.keys())
    bypass = [k for k in changes if k.startswith(('visit/', 'research/', 'power/', 'elevator/')) or k in planetary_ores]
    if bypass:
        raise ValueError(f'Grounded ritual drops bypass progression: {bypass}')
    print('Grounded palettes', sum(p.startswith('source/meteorite/') for p in completed))
    print('Surveyed palettes blocked', len(surveyed), 'covering', len(planetary_ores), 'planetary ore blocks')
    print('Additional reachable keys', len(changes), changes[:5])
    return changes


def audit_meteorites():
    grounded_changes(build())
