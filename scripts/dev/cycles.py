# SPDX-License-Identifier: MIT
"""Find profitable deterministic material loops in the loaded survival graph."""
from collections import Counter, defaultdict
from fractions import Fraction

from progression import quantities


def material_gains(graph, completed):
    """Find one- or two-job mixes that restore all inputs and leave a surplus."""
    producers = defaultdict(list)
    jobs = {}
    gains = []
    for edge in graph['recipes']:
        path = edge['path']
        if path not in completed:
            continue
        net, inputs = quantities(graph, edge, False)
        costs = [e for e in inputs if e['chance']]
        if not costs or any(len(e['choices']) != 1 or e['quantity'] <= 0 for e in costs):
            continue
        for entry in costs:
            net[entry['choices'][0]] -= entry['quantity']
        if not +net:
            continue
        if not -net:
            gains.append(dict(jobs={path: 1}, surplus=+net))
            continue
        jobs[path] = net
        for key in +net:
            producers[key].append(path)

    for first, a in jobs.items():
        # Every deficit must be covered by the partner. Start with the rarest.
        key = min(-a, key=lambda k: len(producers[k]))
        for second in producers[key]:
            if first >= second:
                continue
            b = jobs[second]
            if any(b[k] <= 0 for k in -a) or any(a[k] <= 0 for k in -b):
                continue
            # Minimal second/first ratio that replaces everything the first job
            # consumes. Increasing it can only worsen a deficit of the second.
            ratio = max(Fraction(cost, b[k]) for k, cost in (-a).items())
            x, y = ratio.denominator, ratio.numerator
            net = Counter({k: x * a[k] + y * b[k] for k in a.keys() | b.keys()})
            if +net and not -net:
                gains.append(dict(jobs={first: x, second: y}, surplus=+net))
    return sorted(gains, key=lambda g: tuple(g['jobs']))


def cycles(graph, completed=None, limit=8):
    # Keep the best deterministic yield for each directed exchange. A weaker
    # parallel recipe cannot reveal a gain the stronger edge would miss.
    rates = defaultdict(dict)
    for edge in graph['recipes']:
        path = edge['path']
        if completed is not None and path not in completed:
            continue
        outputs, inputs = quantities(graph, edge, False)
        consumed = Counter()
        for entry in inputs:
            if not entry['chance']:
                continue
            if len(entry['choices']) != 1 or entry['quantity'] <= 0:
                break
            consumed[entry['choices'][0]] += entry['quantity']
        else:
            if len(consumed) != 1:
                continue
            (source, cost), = consumed.items()
            for dest, amount in outputs.items():
                if amount > 0:
                    rates[source][dest] = max(rates[source].get(dest, (0, '')), (Fraction(amount, cost), path))

    found = []
    for start in sorted(rates):
        # Only the lexicographically smallest node starts each simple cycle.
        def walk(node, seen, path, ratio):
            for dest, (factor, recipe) in rates.get(node, {}).items():
                if dest < start:
                    continue
                step = (node, dest, recipe)
                if dest == start:
                    if ratio * factor > 1:
                        found.append((path + (step,), ratio * factor))
                elif dest not in seen and len(path) + 1 < limit:
                    walk(dest, seen | {dest}, path + (step,), ratio * factor)

        walk(start, {start}, (), Fraction(1))
    return sorted(found)


if __name__ == '__main__':
    import argparse
    from survival import build, solve

    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--stellaris-dev', action='store_true')
    args = parser.parse_args()
    graph = build(args.stellaris_dev)
    result = cycles(graph, solve(graph)[1])
    print(f'{len(result)} profitable deterministic cycles')
    for path, ratio in result:
        print(ratio, ' | '.join(f'{a} -> {b} [{r}]' for a, b, r in path))
