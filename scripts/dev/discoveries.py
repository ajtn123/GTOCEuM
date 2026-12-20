# SPDX-License-Identifier: MIT
"""Check for discovery samples that require their own unlock in survival."""
import argparse
from functools import cache

from balance import locked_graph
from progression import resolve
from survival import build, solve


def audit(graph):
    witnesses = {}
    known, _ = resolve(graph, 2**63 - 1, external=False, witnesses=witnesses)

    @cache
    def dependencies(key):
        result = {key} if key.startswith('research/') else set()
        for ingredient in witnesses.get(known[key], ()):
            result.update(dependencies(ingredient))
        return result

    # A witness independent of this technology proves one route. When the
    # first witness uses it, search the full graph again with the unlock cut.
    candidates = [node for node in graph['research']
                  if 'research/' + node in dependencies('discovery/' + node)]
    print(len(graph['research']), 'discoveries, alternate-route checks', sorted(candidates))
    blocked = []
    for node in sorted(candidates):
        reachable, _ = solve(locked_graph(graph, node))
        if 'discovery/' + node not in reachable:
            blocked.append(node)
            print(node, graph['research'][node]['samples'][:3])
    return blocked


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--stellaris-dev', action='store_true')
    args = parser.parse_args()
    if audit(build(args.stellaris_dev)):
        raise SystemExit('Found discoveries unavailable before unlock')
    print('All discoveries reachable before unlock')
