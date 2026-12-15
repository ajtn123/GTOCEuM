# SPDX-License-Identifier: MIT
"""Trace unresolved ingredients in a staged survival supply audit."""
import argparse
import hashlib
import json
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def short(key):
    return key.replace('gtoceum_core:', '')


def source_sets(routes, external):
    """Find one set of unproduced inputs sufficient for each reachable target. No cycles seed themselves."""
    known = {key: frozenset([key]) for key in external}
    changed = True
    while changed:
        changed = False
        for output, producers in routes.items():
            for _, groups in producers:
                needed = set()
                for group in groups:
                    candidates = [known[key] for key in group if key in known]
                    if not candidates:
                        break
                    needed.update(min(candidates, key=lambda keys: len(keys - needed)))
                else:
                    if output not in known or len(needed) < len(known[output]):
                        known[output] = frozenset(needed)
                        changed = True
    return known


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('targets', nargs='*', default=['cosmic_mainframe', 'timepiece', 'hyperdimensional_drone'])
    parser.add_argument('--stellaris-dev', action='store_true')
    parser.add_argument('--baseline', action='store_true', help='Trace dependencies before granting external sources')
    parser.add_argument('--sources', action='store_true', help='Show one sufficient set of external inputs per baseline target')
    args = parser.parse_args()
    profile = hashlib.sha256((ROOT / 'pack/index.toml').read_bytes()).hexdigest()
    if args.stellaris_dev:
        profile += '-stellaris-dev'
    report = 'supply-unresolved.json' if args.baseline or args.sources else 'supply-blockers.json'
    path = ROOT / 'local/pack-runs' / profile / 'gameTestServer' / report
    if not path.exists():
        parser.error('Run dev.ps1 verify-pack --reuse for this profile first.')
    routes = defaultdict(list)
    inputs = set()
    outputs = set()
    for recipe in json.loads(path.read_text(encoding='utf-8')):
        groups = tuple(sorted(tuple(sorted(map(short, group))) for group in recipe['inputs']))
        inputs.update(key for group in groups for key in group)
        for output in recipe['outputs']:
            key = short(output)
            outputs.add(key)
            # Recycling a resource cannot provide the first unit of that resource.
            if any(group == (key,) for group in groups):
                continue
            routes[key].append((recipe['path'], groups))
    external = inputs - outputs
    sources = source_sets(routes, external) if args.sources else {}
    for target in args.targets:
        print(target)
        if args.sources and target in sources:
            print('  External inputs on one route:', ', '.join(sorted(sources[target])))
            continue
        if args.sources and target in outputs:
            print('  Still blocked after granting all external inputs.')
            continue
        for name, groups in sorted(routes[target], key=lambda pair: (pair[0].startswith('gtceu:'), len(pair[1]), pair[0]))[:8]:
            print(' ', name, 'requires', ' + '.join(' or '.join(options) for options in groups))
        if target in external:
            print('  No producer found in the audited recipes.')
        elif target in outputs and not routes[target]:
            print('  Only self-dependent routes found.')
        elif not routes[target]:
            print('  No unresolved route in this report. Check the ID and the baseline audit.')


if __name__ == '__main__':
    main()
