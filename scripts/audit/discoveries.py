# SPDX-License-Identifier: MIT
"""Checks for discovery samples that require their own unlock in survival."""
from functools import cache

from audit.activities import build
from audit.graph import UNLIMITED, resolve, without_research
from audit.survival import solve


def blocked_discoveries(graph):
    witnesses = {}
    known, _ = resolve(graph, UNLIMITED, external=False, witnesses=witnesses)

    @cache
    def dependencies(key):
        result = {key} if key.startswith('research/') else set()
        for ingredient in witnesses.get(known[key], ()):
            result.update(dependencies(ingredient))
        return result

    # A witness independent of this technology proves one route. When the
    # first witness uses it, search the full graph again with the unlock cut.
    candidates = [node for node in graph['research'] if 'research/' + node in dependencies('discovery/' + node)]
    print(len(graph['research']), 'discoveries, alternate-route checks', sorted(candidates))
    blocked = []
    for node in sorted(candidates):
        reachable, _ = solve(without_research(graph, node))
        if 'discovery/' + node not in reachable:
            blocked.append(node)
            print(node, graph['research'][node]['samples'][:3])
    return blocked


def audit_discoveries():
    if blocked_discoveries(build()):
        raise ValueError('Found discoveries unavailable before unlock')
    print('All discoveries reachable before unlock')
