# SPDX-License-Identifier: MIT
"""Traces core's first routes under limits of voltage, hosts and research. Other mods' ingredients are given.

It also assumes research points, enough installed power and valid environments.
"""
import json
from collections import Counter

from audit.graph import CORE, UNLIMITED, bill, constraints, load, resolve, tier_voltage, without_machines

GAIA = [CORE + 'unstable_gaia_soul']
MAGIC = GAIA + ['fluid/' + CORE + 'the_water_from_the_well_of_wisdom', CORE + 'laureril_ingot']


def item_id(name):
    if ':' in name or name.startswith('research/'):
        return name
    return 'fluid/' + CORE + name.removeprefix('fluid/') if name.startswith('fluid/') else CORE + name


def assembly_jobs(graph):
    return {edge['path'] for edge in graph['recipes']
            if edge['path'].startswith(('assembly_line/', 'suprachronal_assembly_line/'))}


def check_milestones(graph):
    # These are nominal recipe voltage limits. A pair of LV inputs can supply a 120 EU/t blast furnace.
    stages = {
        'ULV': ['primitive_blast_furnace_hatch', 'brick_kiln', 'ulv_electric_motor', 'ulv_electric_pump',
                'ulv_robot_arm', 'ulv_electric_piston', 'ulv_conveyor_module', 'ulv_fluid_regulator'],
        'MV': ['precision_steam_mechanism'],
        'HV': ['planet_data_chip', 'planet_scan_satellite', 'rocket_drive_1', 'data_export_machine'],
        'LuV': ['data_center'],
    }
    for tier, targets in stages.items():
        stage = without_machines(graph, {'gtceu:alloy_blast_smelter'}) if tier == 'MV' else graph
        known, _ = resolve(stage, tier_voltage(tier))
        missing = [target for target in targets if CORE + target not in known]
        if missing:
            raise ValueError(f'No route at {tier} recipe voltage for {missing}')
        costs = bill(stage, known, {CORE + item: 1 for item in targets})
        if tier == 'MV' and not any('electric_blast_furnace/blast_dark_steel' in p for p in costs['batches']):
            raise ValueError('Recheck the early Dark Steel route without an alloy blast smelter')
        if costs['unverified']:
            raise ValueError(f"Missing {tier} quantities: {costs['unverified']}")
        print(tier, ' '.join(targets), costs['baseEU'], 'base EU', costs['baseTicks'], 'machine ticks')
    known, completed = resolve(graph, UNLIMITED, MAGIC)
    assemblies = assembly_jobs(graph)
    blocked = sorted(assemblies - completed)
    if blocked:
        raise ValueError(f'{len(blocked)} blocked assembly recipes with magic inputs, including {blocked[:5]}')
    for item in ['uhv_fusion_reactor', 'uev_fusion_reactor', 'stellar_forge', 'eye_of_harmony', 'max_electric_motor']:
        if CORE + item not in known:
            raise ValueError(f'Missing late-game output {item}')
        estimate = bill(graph, known, {CORE + item: 1}, expected=True)
        print(item, estimate['baseEU'], 'nominal EU,', len(estimate['stochastic']), 'random outputs,',
              len(estimate['unverified']), 'unmetered outputs (magic scenario)')
    print(f'Diagnostic only. With three magic inputs, all {len(assemblies)} assemblies have a route.')


def show_route(graph, known, key, voltage):
    """Prints the job that makes a product first, or every job that could make a blocked one."""
    for edge in graph['recipes']:
        path = edge['path']
        if key not in edge['outputs'] or key in known and known[key] != path:
            continue
        if req := graph['requirements'].get(path):
            print(' ', path, req['machine'], f"{req['voltage']} V x {req['amperage']} A x {req['duration']} ticks")
            if req['startupEU']:
                print('   startup', req['startupEU'], 'EU')
            print('   registered hosts', ', '.join(graph['hosts'].get(req['machine'], {})))
            for entry in req['inputs']:
                if not entry['choices']:
                    print('   empty ingredient')
                    continue
                choice = next((item for item in entry['choices'] if item in known), entry['choices'][0])
                unit = 'mB' if choice.startswith('fluid/') else 'items'
                print('  ', entry['quantity'], unit, choice, '' if entry['chance'] else '(reusable)')
        missing = {tuple(choices) for choices in constraints(graph, edge, voltage)
                   if known.keys().isdisjoint(choices)}
        for choices in sorted(missing):
            print('   missing', ' | '.join(choices) or 'voltage or host')


def audit_progression(targets=(), tier=None, count=None, expected=False, excluded=(), gaia=False, magic=False,
                      check=False):
    graph = load()
    if excluded:
        unknown = set(excluded) - {req['machine'] for req in graph['requirements'].values()}
        if unknown:
            raise ValueError(f'Unrecognized machine types: {sorted(unknown)}')
        graph = without_machines(graph, set(excluded))
    seeds = MAGIC if magic else GAIA if gaia else []
    voltage = tier_voltage(tier)
    known, completed = resolve(graph, voltage, seeds)
    if expected and count is None or count and not targets:
        raise ValueError('--expected needs --bill and --bill needs targets.')
    if count:
        result = bill(graph, known, Counter({item_id(name): count for name in targets}), expected=expected)
        result['excludedMachines'] = excluded
        result['voltageTier'] = tier
        result['diagnosticGrants'] = seeds
        result['assumptions'] = ('First route, external supplies, installed infrastructure and research. '
                                 'No incidental byproduct credit, overclocking or returned containers. '
                                 'Unmetered controllers stop expansion. ' +
                                 ('Random output uses mean yield per batch, with no guarantee.' if expected
                                  else 'Only guaranteed yields are counted.'))
        print(json.dumps(result, indent=2, sort_keys=True))
        return
    print(f'{tier or "No"} voltage cap, {len(seeds)} diagnostic grants.')
    print(f'{len(assembly_jobs(graph) - completed)} blocked assemblies. '
          f'{sum(key.startswith("research/") for key in known)} reachable research nodes.')
    if check:
        check_milestones(graph)
    for name in targets:
        key = item_id(name)
        print(name, known.get(key, 'unresolved'))
        show_route(graph, known, key, voltage)
