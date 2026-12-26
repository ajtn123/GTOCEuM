# SPDX-License-Identifier: MIT
"""Traces the ingredients that the GameTest's own supply check could not reach."""
from collections import defaultdict

from audit.graph import CORE, exported


def short(key):
    return key.replace(CORE, '')


def source_sets(routes, external):
    """Find one set of unproduced inputs sufficient for each reachable target. No cycles seed themselves."""
    known = {key: frozenset([key]) for key in external}
    changed = True
    while changed:
        changed = False
        for output, producers in routes.items():
            for _, groups in producers:
                needed = set()
                for choices in groups:
                    candidates = [known[key] for key in choices if key in known]
                    if not candidates:
                        break
                    needed.update(min(candidates, key=lambda keys: len(keys - needed)))
                else:
                    if output not in known or len(needed) < len(known[output]):
                        known[output] = frozenset(needed)
                        changed = True
    return known


def audit_supply(targets=(), baseline=False, sources=False):
    """Follow blocked targets, before granting external inputs (baseline) or down to a set of such inputs (sources)."""
    routes = defaultdict(list)
    inputs, outputs = set(), set()
    for recipe in exported('supply-unresolved' if baseline or sources else 'supply-blockers'):
        groups = tuple(sorted(tuple(sorted(map(short, choices))) for choices in recipe['inputs']))
        inputs.update(key for choices in groups for key in choices)
        for key in map(short, recipe['outputs']):
            outputs.add(key)
            # Recycling a resource cannot provide the first unit of that resource.
            if (key,) not in groups:
                routes[key].append((recipe['path'], groups))
    external = inputs - outputs
    known = source_sets(routes, external) if sources else {}
    for target in targets or ('cosmic_mainframe', 'timepiece', 'hyperdimensional_drone'):
        print(target)
        if target in known:
            print('  External inputs on one route:', ', '.join(sorted(known[target])))
            continue
        if sources and target in outputs:
            print('  Still blocked after granting all external inputs.')
            continue
        jobs = sorted(routes[target], key=lambda job: (job[0].startswith('gtceu:'), len(job[1]), job[0]))
        for name, groups in jobs[:8]:
            print(' ', name, 'requires', ' + '.join(' or '.join(choices) for choices in groups))
        if target in external:
            print('  No producer found in the audited recipes.')
        elif target in outputs and not jobs:
            print('  Only self-dependent routes found.')
        elif not jobs:
            print('  No unresolved route in this report. Check the ID and the baseline audit.')
