# SPDX-License-Identifier: MIT
"""Removes one prerequisite at a time from the full survival graph and traces the routes that are left."""
import json
from collections import Counter, defaultdict
from fractions import Fraction

from audit.activities import build
from audit.cycles import cycles, material_gains
from audit.factory import simulate
from audit.graph import CORE, GT, quantities, without_recipes, without_research, without_sources
from audit.meteorites import grounded_changes
from audit.survival import coverage, solve
from workspace import LOGS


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


def research_checks(graph, completed):
    tested = {}
    for node, products in sorted(alternatives(graph, completed).items()):
        known, _ = solve(without_research(graph, node))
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
    for name, activities in CUTS.items():
        rest = without_sources(graph, *activities)
        if len(rest['sources']) == len(graph['sources']):
            raise ValueError(f'No matching activity for {name}')
        known, done = solve(rest)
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
        known, completed = solve(without_recipes(graph, removed))
        report[label] = dict(coverage=coverage(graph, known, completed),
                             outputs={key: known.get(key) for key in WATCH},
                             matter=known.get('ae2:matter_ball'), singularity=known.get('ae2:singularity'))
    ev, _ = solve(without_recipes(graph, {'activity/condense_singularity'}), 'EV')
    report['evSingularity'] = ev.get('ae2:singularity')
    report['creativeAtLV'] = sorted(p for p in solve(graph, 'LV')[1] if p.startswith('botania:creative/'))
    return report


# Replacement machines must keep their upstream research requirements.
SPACE_GATES = {
    'rocket_assembler/planetary_gas_collector': 'laser_space_engineering',
    'rocket_assembler/space_3d_printer': 'laser_space_engineering',
    'rocket_assembler/space_station_energy_conversion_module': 'laser_space_engineering',
    'assembly_line/rocket_drive_7': 'super_rocket_tech',
    'assembly_line/space_elevator': 'space_elevator',
    'assembler/assembler_module': 'space_elevator',
    'assembler/resource_collection_module': 'space_elevator',
    'assembler_module/space_probe_surface_reception': 'space_probe_surface_reception',
}


def space_checks(graph):
    result = {}
    for node in sorted(set(SPACE_GATES.values())):
        known, done = solve(without_research(graph, node))
        result[node] = dict(available=[p for p, n in SPACE_GATES.items() if n == node and p in done],
                            elevator='elevator/1' in known, drive7=CORE + 'rocket_drive_7' in known)
    return result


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


def check_snow(graph):
    for path in ('gtceu:extractor/snow_block_extraction', 'gtceu:compressor/ice_from_snow'):
        inputs = graph['requirements'][path]['inputs']
        if [(i['choices'], i['quantity']) for i in inputs if i['chance']] != [(['minecraft:snow_block'], 1)]:
            raise ValueError(f'{path} must consume one full snow block')


def balance(graph):
    check_snow(graph)
    base, completed = solve(graph)
    research = research_checks(graph, completed)
    space = space_checks(graph)
    for node, result in space.items():
        if result['available']:
            raise ValueError(f"Recipes available without {node}: {result['available']}")
    loops = [dict(steps=path, ratio=str(ratio)) for path, ratio in cycles(graph, completed)]
    return dict(baseline=coverage(graph, base, completed), controls=cuts(graph, base),
                loops=loops, materialGains=material_gains(graph, completed),
                groundedMeteoriteChanges=grounded_changes(graph),
                recipes=recipe_checks(graph), research=research, space=space, gains=exchanges(graph, completed))


def check_loops(previous, report):
    """Compare complete paths, batch ratios and surpluses, independent of report order."""
    def rows(data, key):
        if not isinstance(data, dict) or not isinstance(data.get(key), list):
            raise ValueError(f'Expected a balance report with a list of {key}')
        # JSON also normalizes the tuples from cycles() to lists in an archived report.
        return Counter(json.dumps(row, sort_keys=True) for row in data[key])

    changes = []
    for key in ('loops', 'materialGains', 'gains'):
        before, after = rows(previous, key), rows(report, key)
        for action, delta in [('added', after - before), ('removed', before - after)]:
            if delta:
                changes.append(f'{key}: {delta.total()} {action}, first {min(delta)}')
    if changes:
        raise ValueError('Material gain searches changed\n' + '\n'.join(changes))


def audit_balance(replay=False, compare_loops=None, output=None):
    output = output or LOGS / 'balance.json'
    if compare_loops is not None:
        if output.exists() and output.samefile(compare_loops):
            raise ValueError('Use a different --output to preserve the earlier balance report')
        previous = json.loads(compare_loops.read_bytes())
    graph = build()
    report = balance(graph)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(report, indent=2) + '\n')
    print(output)
    print('Positive two-recipe exchanges:', len(report['gains']))
    print('Positive cycles:', len(report['loops']), 'material gain candidates:', len(report['materialGains']))
    if compare_loops is not None:
        check_loops(previous, report)
        print('Material gain searches matched', compare_loops)
    if replay:
        print('Factory replay passed', len(simulate(graph)), 'checkpoints')
