# SPDX-License-Identifier: MIT
"""Trace the first available production route with explicit host, voltage and research constraints."""
import argparse
from collections import defaultdict, deque
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CORE = 'gtoceum_core:'
TIERS = 'ULV LV MV HV EV IV LuV ZPM UV UHV UEV UIV UXV OpV MAX'.split()
CARRIERS = ['gtceu:data_stick', 'gtceu:data_orb', 'gtceu:data_module'] + [
    CORE + item for item in ('neural_matrix', 'atomic_archives', 'obsidian_matrix',
                            'closed_timelike_curve_guidance_unit', 'microcosm')]


def load(dev=False):
    profile = hashlib.sha256((ROOT / 'pack/index.toml').read_bytes()).hexdigest()
    if dev:
        profile += '-stellaris-dev'
    path = ROOT / 'local/pack-runs' / profile / 'gameTestServer/supply-graph.json'
    if not path.exists():
        raise SystemExit('Run dev.ps1 verify-pack for the selected profile first.')
    graph = json.loads(path.read_text(encoding='utf-8'))
    if not graph.get('research') or not all('startupEU' in req for req in graph['requirements'].values()):
        raise SystemExit('The staged report predates the host audit. Rerun dev.ps1 verify-pack.')
    return graph


def constraints(graph, edge, voltage):
    yield from edge['inputs']
    req = graph['requirements'].get(edge['path'])
    if not req:
        return
    if req['voltage'] > voltage:
        yield []
        return
    def accepts(tier):
        if tier >= 0 and 8 * 4 ** tier < req['voltage']:
            return False
        if req['machine'] == 'gtceu:fusion_reactor':
            # Sixteen energy ports on a complete ring, from FusionReactorMachine.calculateEnergyStorageFactor.
            return tier >= 6 and 160_000_000 << (tier - 6) >= req['startupEU']
        return True

    yield [host for host, tier in graph['hosts'].get(req['machine'], {}).items() if accepts(tier)]
    if req['machine'] == CORE + 'neutron_irradiation':
        yield [CORE + 'neutron_irradiation_chamber']
    for condition in req['conditions']:
        if not condition.startswith('research/'):
            continue
        yield [condition]
        if edge['path'].startswith(('assembly_line/', 'suprachronal_assembly_line/')):
            yield [CORE + 'data_export_machine', CORE + 'data_center']
            yield [CARRIERS[graph['research'][condition.split('/')[1]]['tier']]]


def resolve(graph, voltage, seeds=(), external=True, research=True):
    """Each input group needs one witness. Only completed edges release new witnesses."""
    waiting = defaultdict(list)
    remaining = {}
    produced = {}
    known = {key: 'environment' for key in graph['environment']}
    known.update(dict.fromkeys(seeds, 'scenario'))

    def add(path, groups, outputs):
        if path in remaining:
            raise ValueError(f'Duplicate path {path}')
        remaining[path] = set()
        produced[path] = outputs
        for index, choices in enumerate(groups):
            remaining[path].add(index)
            for key in choices:
                waiting[key].append((path, index))
                if external and not key.startswith((CORE, 'fluid/' + CORE, 'research/')):
                    known.setdefault(key, 'external assumption')

    if research:
        for node, gate in graph['research'].items():
            # Points and computation are separate assumptions. Check discovery alternatives for
            # the first computation bootstrap, which cannot require a completed data center.
            groups = [['research/' + parent] for parent in gate['parents']]
            if gate['work']:
                groups.append([CORE + 'data_center'] + (gate['samples'] if not gate['scannedWork'] else []))
            add('unlock/' + node, groups, ['research/' + node])
    for edge in graph['recipes']:
        add(edge['path'], constraints(graph, edge, voltage), edge['outputs'])

    ready = deque(known)
    completed = set()

    def finish(path):
        completed.add(path)
        for key in produced[path]:
            if key not in known:
                known[key] = path
                ready.append(key)

    for path, pending in remaining.items():
        if not pending:
            finish(path)
    while ready:
        for path, index in waiting.pop(ready.popleft(), ()):
            if index not in remaining[path]:
                continue
            remaining[path].remove(index)
            if not remaining[path]:
                finish(path)
    return known, completed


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
        known, _ = resolve(graph, 8 * 4 ** TIERS.index(tier))
        missing = [target for target in targets if CORE + target not in known]
        if missing:
            raise ValueError(f'No route at {tier} recipe voltage for {missing}')
        print(tier, ' '.join(targets))
    magic = [CORE + 'unstable_gaia_soul', 'fluid/' + CORE + 'the_water_from_the_well_of_wisdom',
             CORE + 'laureril_ingot']
    known, completed = resolve(graph, 2 ** 63 - 1, magic)
    assemblies = [edge['path'] for edge in graph['recipes']
                  if edge['path'].startswith(('assembly_line/', 'suprachronal_assembly_line/'))]
    blocked = sorted(set(assemblies) - completed)
    if blocked:
        raise ValueError(f'{len(blocked)} blocked assembly recipes with magic inputs, including {blocked[:5]}')
    for item in ['uhv_fusion_reactor', 'uev_fusion_reactor', 'stellar_forge', 'eye_of_harmony', 'max_electric_motor']:
        if CORE + item not in known:
            raise ValueError(f'Missing late-game output {item}')
    print(f'Diagnostic only. With three magic inputs, all {len(assemblies)} assemblies have a route.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--stellaris-dev', action='store_true')
    parser.add_argument('--check', action='store_true', help='Check the milestone and magic-isolation scenarios.')
    parser.add_argument('--tier', choices=TIERS, help='Optional nominal voltage ceiling. Multiblocks may exceed MAX.')
    parser.add_argument('--gaia', action='store_true', help='Diagnostic only. Supply one deferred magic input.')
    parser.add_argument('--magic', action='store_true', help='Diagnostic only. Supply Gaia, wisdom water and Laureril.')
    parser.add_argument('targets', nargs='*')
    args = parser.parse_args()
    graph = load(args.stellaris_dev)
    seeds = [CORE + 'unstable_gaia_soul'] if args.gaia or args.magic else []
    if args.magic:
        seeds += ['fluid/' + CORE + 'the_water_from_the_well_of_wisdom', CORE + 'laureril_ingot']
    voltage = 8 * 4 ** TIERS.index(args.tier) if args.tier else 2 ** 63 - 1
    known, completed = resolve(graph, voltage, seeds)
    ceiling = args.tier or 'No'
    print(f'{ceiling} voltage cap, {len(seeds)} diagnostic grants. Assumes external ingredients and machines, '
          'research points, adequate installed power and valid environments.')
    blocked = [edge for edge in graph['recipes'] if edge['path'] not in completed and
               edge['path'].startswith(('assembly_line/', 'suprachronal_assembly_line/'))]
    print(f'{len(blocked)} blocked assemblies. {sum(k.startswith("research/") for k in known)} reachable research nodes.')
    if args.check:
        check_milestones(graph)
    for name in args.targets:
        key = name if ':' in name or name.startswith('research/') else (
            'fluid/' + CORE + name[6:] if name.startswith('fluid/') else CORE + name)
        print(name, known.get(key, 'unresolved'))
        for edge in graph['recipes']:
            if key not in edge['outputs'] or key in known and known[key] != edge['path']:
                continue
            req = graph['requirements'].get(edge['path'])
            if req:
                print(' ', edge['path'], req['machine'], f"{req['voltage']} V x {req['amperage']} A x {req['duration']} ticks")
                hosts = graph['hosts'].get(req['machine'], {})
                if req['startupEU']:
                    print('   startup', req['startupEU'], 'EU')
                print('   installed hosts', ', '.join(hosts))
                for entry in req['inputs']:
                    if not entry['choices']:
                        print('   empty ingredient')
                        continue
                    choice = next((k for k in entry['choices'] if k in known), entry['choices'][0])
                    unit = 'mB' if choice.startswith('fluid/') else 'items'
                    print('  ', entry['quantity'], unit, choice,
                          '(reusable)' if not entry['chance'] else '')
            missing = {tuple(choices) for choices in constraints(graph, edge, voltage)
                       if not any(k in known for k in choices)}
            for choices in sorted(missing):
                print('   missing', ' | '.join(choices) or 'voltage or host')


if __name__ == '__main__':
    main()
