# SPDX-License-Identifier: MIT
"""Remove one prerequisite at a time from the full survival graph and trace surviving routes."""
import argparse
from collections import defaultdict
from fractions import Fraction
import json

from progression import CORE, ROOT, quantities
from survival import GT, build, coverage, solve


def research_gates(graph, path):
    return {c.removeprefix('research/') for c in graph['requirements'].get(path, {}).get('conditions', ())
            if c.startswith('research/')}


def alternatives(graph, completed):
    producers = defaultdict(dict)
    for edge in graph['recipes']:
        path = edge['path']
        if path in completed:
            gates = research_gates(graph, path)
            for product in edge['outputs']:
                producers[product][path] = gates
    for key, event in graph['sources'].items():
        path = 'source/' + key
        if path in completed:
            for product in event['outputs']:
                producers[product][path] = set()
    candidates = defaultdict(set)
    for product, paths in producers.items():
        for node in set.union(*paths.values()) - set.intersection(*paths.values()):
            candidates[node].add(product)
    return candidates


def audit_research(graph, completed):
    tested = {}
    for node, products in sorted(alternatives(graph, completed).items()):
        known, _ = solve(locked_graph(graph, node))
        if 'research/' + node in known:
            raise ValueError(f'Invalid research cut for {node}')
        tested[node] = {k: known.get(k) for k in sorted(products)}
        print(node, len(products), 'tested,', sum(bool(p) for p in tested[node].values()), 'alternatives')
    return tested


CUTS = {
    'ancient': ('ancient',),
    'presses': ('archaeology',),
    'steam': ('steam',),
    'first_grid': ('turbine',),
    'orbit': ('earth_orbit',),
    'moon': ('fly/stellaris:moon',),
    'landings': ('fly/',),
    'lift': ('elevator/',),
    'gaia': ('gaia_guardian', 'gaia_guardian_ii'),
}
WATCH = ['source/power', 'ae2:logic_processor_press', 'ae2:item_storage_cell_1k', 'ae2:controller',
         'ae2:quantum_entangled_singularity', 'visit/stellaris:moon', 'elevator/1',
         'botania:life_essence', 'botania:creative_pool', 'botania:corporea_spark_creative',
         GT + 'luv_electric_motor', GT + 'uhv_electric_motor',
         *[CORE + k for k in ('satellite_control_center', 'moon_data_chip', 'space_elevator',
                             'nanotube_spool', 'dyson_sphere_launch_silo', 'eye_of_harmony', 'max_electric_motor')]]


def cuts(graph, base):
    result = {}
    for name, prefixes in CUTS.items():
        sources = {k: v for k, v in graph['sources'].items()
                   if not any(k.startswith(p) if p.endswith('/') else k == p for p in prefixes)}
        if len(sources) == len(graph['sources']):
            raise ValueError(f'No matching activity for {name}')
        known, done = solve(dict(graph, sources=sources))
        result[name] = dict(outputs={k: known.get(k) for k in WATCH if k in base},
                            research=sum(k.startswith('research/') for k in known),
                            destinations=[k for k in graph['destinations'] if 'visit/' + k in known],
                            completed=len(done))
        print(name, 'remaining research nodes', result[name]['research'])
    return result


def recipe_checks(graph):
    report = {}
    for label, removed in [('moonSurvey', {'satellite_launch/survey_moon'}),
                           ('noDirectSingularity', {'activity/condense_singularity'}),
                           ('noCondenser', {'activity/condense_singularity', 'activity/condense_matter_ball'})]:
        modified = without(graph, removed)
        known, completed = solve(modified)
        report[label] = dict(coverage=coverage(graph, known, completed),
                             outputs={key: known.get(key) for key in WATCH},
                             matter=known.get('ae2:matter_ball'), singularity=known.get('ae2:singularity'))
    ev, _ = solve(without(graph, {'activity/condense_singularity'}), 'EV')
    report['evSingularity'] = ev.get('ae2:singularity')
    report['creativeAtLV'] = sorted(p for p in solve(graph, 'LV')[1] if p.startswith('botania:creative/'))
    return report


def proposed_removals(graph):
    # A multi-wire can be split back into singles. Keep packers, splitters and fine wire.
    wires = {key.removesuffix('_superconductor_base') + '_' + size + '_wire'
             for key in graph['items'] if key.endswith('_superconductor_base')
             for size in ('single', 'double', 'quadruple', 'octal', 'hex')}
    native = {edge['path'] for edge in graph['recipes'] if wires.intersection(edge['outputs'])
              and edge['path'].startswith(('gtceu:extruder/', 'gtceu:wiremill/', 'gtceu:shaped/'))}
    space = {'assembler/planetary_gas_collector', 'assembler_module/space_3d_printer',
             'assembler/space_station_energy_conversion_module'}
    creative = {edge['path'] for edge in graph['recipes'] if edge['path'].startswith('botania:creative/')}
    return dict(wires=native, space=space, creative=creative)


def without(graph, excluded):
    return dict(graph, recipes=[e for e in graph['recipes'] if e['path'] not in excluded])


# These upstream predicates disappeared when the corresponding machinery was replaced.
SPACE_GATES = {
    'assembly_line/rocket_drive_7': 'super_rocket_tech',
    'assembly_line/space_elevator': 'space_elevator',
    'assembler/assembler_module': 'space_elevator',
    'assembler/resource_collection_module': 'space_elevator',
    'assembler_module/space_probe_surface_reception': 'space_probe_surface_reception',
}


def add_gates(graph, gates):
    requirements = graph['requirements'].copy()
    for path, node in gates.items():
        if node not in graph['research']:
            raise ValueError(f'Unknown research node {node}')
        req = requirements[path]
        requirements[path] = dict(req, conditions=[*req['conditions'], 'research/' + node])
    return dict(graph, requirements=requirements)


def locked_graph(graph, node):
    locked = dict(graph['research'])
    locked[node] = dict(locked[node], parents=[node])
    return dict(graph, research=locked)


def space_checks(graph):
    result = {}
    for node in sorted(set(SPACE_GATES.values())):
        known, done = solve(locked_graph(graph, node))
        result[node] = dict(available=[p for p, n in SPACE_GATES.items() if n == node and p in done],
                            elevator='elevator/1' in known, drive7=CORE + 'rocket_drive_7' in known)
    return result


def trial(graph, known, completed):
    options = proposed_removals(graph)
    options['combined'] = set.union(*options.values())
    options['upstreamGates'] = set()
    options['combinedWithGates'] = options['combined']
    report = {}
    for name, removed in options.items():
        changed = without(graph, removed)
        if name in ('upstreamGates', 'combinedWithGates'):
            changed = add_gates(changed, SPACE_GATES)
        now, done = solve(changed)
        report[name] = dict(excluded=sorted(removed), lostKeys=sorted(known.keys() - now.keys()),
                            lostJobs=sorted(completed - done - removed), coverage=coverage(graph, now, done))
    return report


def exchanges(graph, completed):
    # Only deterministic pairs with one consumed item/fluid in each direction.
    # Do not infer positive gains from optional byproducts or missing stack data.
    rates = {}
    for edge in graph['recipes']:
        path = edge['path']
        if path not in completed or len(edge['outputs']) != 1:
            continue
        output = edge['outputs'][0]
        amounts, inputs = quantities(graph, edge, expected=False)
        consumed = [entry for entry in inputs if entry['chance'] != 0]
        if len(consumed) != 1 or not amounts[output] or consumed[0]['quantity'] <= 0:
            continue
        for key in consumed[0]['choices']:
            if key == output:
                continue
            ratio = Fraction(amounts[output], consumed[0]['quantity'])
            if (key, output) not in rates or ratio > rates[key, output][0]:
                rates[key, output] = ratio, path
    pairs = []
    for (a, b), (rate, first) in sorted(rates.items()):
        if a < b and (b, a) in rates:
            back, second = rates[b, a]
            if rate * back > 1:
                pairs.append(dict(start=a, via=b, first=first, second=second, ratio=str(rate * back)))
    return pairs


def audit(graph):
    base, completed = solve(graph)
    research = audit_research(graph, completed)
    trials = trial(graph, base, completed)
    candidate = add_gates(without(graph, set(trials['combined']['excluded'])), SPACE_GATES)
    surviving = {}
    for node, choices in research.items():
        if any(choices.values()):
            known, _ = solve(locked_graph(candidate, node))
            surviving[node] = {key: known[key] for key in choices if key in known}
    return dict(baseline=coverage(graph, base, completed), controls=cuts(graph, base),
                recipes=recipe_checks(graph),
                research=research, space=space_checks(graph), surviving=surviving,
                trials=trials, gains=exchanges(graph, completed))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--stellaris-dev', action='store_true')
    parser.add_argument('--replay', action='store_true', help='Replay with the proposed exclusions and research gates')
    args = parser.parse_args()
    dev = args.stellaris_dev
    graph = build(dev)
    report = audit(graph)
    output = ROOT / 'local/dev' / ('balance-dev.json' if dev else 'balance.json')
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(report, indent=2) + '\n', encoding='utf8')
    print(output)
    print('Positive two-recipe exchanges:', len(report['gains']))
    for name, trial_report in report['trials'].items():
        print(name, len(trial_report['excluded']), 'excluded,', len(trial_report['lostJobs']),
              'additional unreachable recipes')
    if args.replay:
        from factory import simulate
        changed = without(graph, set(report['trials']['combined']['excluded']))
        rows = simulate(add_gates(changed, SPACE_GATES))
        print('Trial replay passed', len(rows), 'checkpoints')
