# SPDX-License-Identifier: MIT
"""Checks that meteorite rituals don't bypass flights, with an optimistic upper bound on their drops."""
import json

from audit.activities import build
from audit.graph import without_sources
from audit.survival import solve
from workspace import CORE

PALETTES = CORE / 'src/main/resources/data/gtoceum_core/meteorite_recipes'
RITUAL = 'arsmeteorites:ritual_conjure_meteorites'


def grounded_changes(graph):
    """What the rituals make reachable without a flight."""
    grounded = without_sources(graph, 'fly/')
    baseline, _ = solve(grounded)
    if RITUAL not in baseline:
        raise ValueError('Check the tablet route before interpreting the negative control')
    sources = grounded['sources'].copy()
    for path in sorted(PALETTES.glob('*.json')):
        recipe = json.loads(path.read_text())
        # The catalyst increases radius. The base sphere only needs the selector.
        needs = [RITUAL, 'ars_nouveau:ritual_brazier', 'ars_nouveau:source_jar']
        if recipe['input'] != 'minecraft:air':
            needs.append(recipe['input'])
        # Grant the block itself, even for rare or silk-only results. This screens
        # for bypasses without adding these optimistic drops to the survival ledger.
        sources['meteorite/' + path.stem] = dict(inputs=[[key] for key in needs],
                                                 outputs=sorted(set(recipe['meteorites'])))
    after, completed = solve(dict(grounded, sources=sources))
    changes = sorted(after.keys() - baseline.keys())
    bypass = [k for k in changes if k.startswith(('visit/', 'research/', 'power/', 'elevator/'))]
    if bypass:
        raise ValueError(f'Grounded ritual drops bypass progression: {bypass}')
    print('Grounded palettes', sum(p.startswith('source/meteorite/') for p in completed))
    print('Additional reachable keys', len(changes))
    for prefix in ('visit/', 'research/', 'power/', 'elevator/', 'gtceu:moon_stone_', 'stellaris:moon_'):
        keys = [k for k in changes if k.startswith(prefix)]
        print(prefix, len(keys), keys[:5])
    return changes


def audit_meteorites():
    grounded_changes(build())
