# SPDX-License-Identifier: MIT
"""Stress the flight gates with an optimistic upper bound on ritual drops."""
import argparse
import json

from progression import ROOT
from survival import build, solve

DATA = ROOT / 'core/src/main/resources'
RITUAL = 'arsmeteorites:ritual_conjure_meteorites'


def audit(graph, dev):
    grounded = {k: v for k, v in graph['sources'].items() if not k.startswith('fly/')}
    baseline, _ = solve(dict(graph, sources=grounded))
    if RITUAL not in baseline:
        raise ValueError('Check the tablet route before interpreting the negative control')
    sources = grounded.copy()
    roots = [DATA]
    if dev:
        roots.append(DATA / 'space/mars')
    for root in roots:
        for path in sorted(root.glob('data/gtoceum_core/meteorite_recipes/*.json')):
            recipe = json.loads(path.read_text(encoding='utf8'))
            # The catalyst increases radius. The base sphere only needs the selector.
            needs = [RITUAL, 'ars_nouveau:ritual_brazier', 'ars_nouveau:source_jar']
            if recipe['input'] != 'minecraft:air':
                needs.append(recipe['input'])
            # Grant the block itself, even for rare or silk-only results. This screens
            # for bypasses without adding these optimistic drops to the survival ledger.
            sources['meteorite/' + path.stem] = dict(inputs=[[key] for key in needs],
                                                     outputs=sorted(set(recipe['meteorites'])))
    after, completed = solve(dict(graph, sources=sources))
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


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--stellaris-dev', action='store_true')
    args = parser.parse_args()
    audit(build(args.stellaris_dev), args.stellaris_dev)
